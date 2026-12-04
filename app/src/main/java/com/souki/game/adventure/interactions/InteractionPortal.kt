package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.box2d.CircleShape
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.VisualComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IQuestListener
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.IMapRendable
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.quests.QuestTask
import com.souki.game.adventure.screens.GenericUI

// A portal: it teleports the hero to another map, once it has been activated. Three kinds of lock exist
// in the data — a quest that must be completed (activatedByQuestId), an item that must be spent or
// carried (activatedByItem), and nothing at all (a plain door). Whether you can walk into it or have to
// tap it depends on the template's isClickable.
//
// The accessors keep their Java names (isDefaultStart / getTargetMapId / isActivated / setActivated /
// getQuestId / setQuestId): GameMap calls all of them, and a property of the same JVM name would clash.
class InteractionPortal(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap), IQuestListener {

    protected var mTargetMapId: String? = null
    protected var mIsDefaultStart: Boolean = false
    // private + the isActivated()/setActivated() names kept: GameMap drives the portal through those
    // accessors (it was a package-private *field* in the Java, but no caller outside reads it directly).
    private var mIsActivated: Boolean = false
    protected var mActivatedByQuestId: String? = null
    protected var mQuestId: String? = null
    protected var mActivatedByItem: String? = null

    protected var mWidth: Int = -1
    protected var mHeight: Int = -1

    protected var mCollisionObstacle: Boolean = false

    private var mMarkShape: RectangleShape? = null
    private var mInteractionTextureRegion: TextureRegion? = null
    private var mInteractionEmptyTextureRegion: TextureRegion? = null
    private var mIsInteractionShown: Boolean = false

    init {
        type = IInteraction.Type.PORTAL

        if (properties.containsKey("activateQuestId")) {
            mQuestId = properties["activateQuestId"] as String?
        }
        if (properties.containsKey("targetMapId")) {
            mTargetMapId = properties["targetMapId"] as String?
        }
        if (properties.containsKey("isDefaultStart")) {
            mIsDefaultStart = java.lang.Boolean.parseBoolean(properties["isDefaultStart"] as String)
        }
        if (properties.containsKey("activatedByQuestId")) {
            mActivatedByQuestId = properties["activatedByQuestId"] as String?
        }
        if (properties.containsKey("activatedByItem")) {
            mActivatedByItem = properties["activatedByItem"] as String?
        }
        if (properties.containsKey("width")) {
            mWidth = (properties["width"] as Float).toInt()
        }
        if (properties.containsKey("height")) {
            mHeight = (properties["height"] as Float).toInt()
        }
        // forceObstacleCollision is a real JSON boolean, hence the cast to Boolean rather than a
        // parseBoolean of a String as its neighbours do.
        if (properties.containsKey("forceObstacleCollision")) {
            mCollisionObstacle = properties["forceObstacleCollision"] as Boolean
        }
        initialize(x, y, aMapping)
        if (isClickable) {
            mInteractionTextureRegion = GenericUI.getInstance().getTextureAtlas().findRegion("Interaction")
            mInteractionEmptyTextureRegion =
                GenericUI.getInstance().getTextureAtlas().findRegion("InteractionEmpty")
            val markShape = RectangleShape()
            mMarkShape = markShape
            updateInteractionMarkShape()
            // An invisible portal still has to be drawn, so it registers its mark as a rendable of its own.
            // The shape it was just built from goes into the stand-in, which is what lets MarkRendable
            // report a non-null shapeRendering.
            if (!isRendable()) {
                add(VisualComponent(mInteractionTextureRegion, MarkRendable(markShape)))
            }
        }

        // A portal you walk through is not an obstacle, and never carries an effect zone.
        if (!mCollisionObstacle) {
            remove(CollisionObstacleComponent::class.java)
        }
        remove(CollisionEffectComponent::class.java)
        if (mActivatedByQuestId != null) {
            // An unknown quest id (the Java's !! NPE) simply has nothing completed to check, so the
            // portal keeps waiting for it and listens, like for a quest still in progress.
            val quest = QuestManager.getQuestFromId(mActivatedByQuestId)
            if (quest?.isCompleted() == true) {
                mActivatedByQuestId = null
            } else {
                EventDispatcher.addQuestListener(this)
            }
        }
    }

    // The depth-sorting stand-in for an invisible portal: it reports the mark's shape and its position in
    // the depth order, and draws the mark itself. Extracted from the anonymous class of the Java; the
    // rended flag was its own field there and is its own property here, and the constructor takes the
    // mark shape the portal has just built rather than reading its still-nullable field back.
    private inner class MarkRendable(private val markShape: RectangleShape) : IMapRendable {

        override var isRended: Boolean = false

        override fun isRendable(): Boolean = true

        override fun render(batch: Batch?) {
            renderMark(batch)
        }

        override val shapeRendering: Shape<*> get() = markShape

        override val zIndex: Int get() = 2
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        super.restoreFromPersistence(aGameSession)
        val state = aGameSession.get<SessionValue.StringValue>(map.mapName, id, KEY_STATE)?.value
        if (state != null) {
            currentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        super.saveInPersistence(aGameSession)
        // `?.` not `!!`: the Java dereferenced `currentState.name` but a portal is not required to
        // have a `startState`, and unload must not crash on one that has none.
        aGameSession.put(map.mapName, id, KEY_STATE, SessionValue.StringValue(currentState?.name))

        return aGameSession
    }

    override fun updateInteraction(dt: Float) {
        super.updateInteraction(dt)
        if (isClickable) {
            updateInteractionMarkShape()
        }
    }

    fun updateInteractionMarkShape() {
        val markShape = mMarkShape ?: return
        val interactionRegion = mInteractionTextureRegion ?: return

        val interactionShape = shapeInteraction
        var widthFrame = interactionShape.getWidth() / MyGame.SCALE_FACTOR
        var heightFrame = interactionShape.getHeight() / MyGame.SCALE_FACTOR
        if (mWidth > 0) {
            widthFrame = mWidth.toFloat()
        }
        if (mHeight > 0) {
            heightFrame = mHeight.toFloat()
        }

        // toFloat(): regionWidth/regionHeight are ints, which Java widened silently.
        val width = interactionRegion.regionWidth.toFloat()
        val height = interactionRegion.regionHeight.toFloat()

        //Allow for Offset
        val originX = (widthFrame - width) / 2 * MyGame.SCALE_FACTOR //transform.originOffset.x;
        val originY = heightFrame * MyGame.SCALE_FACTOR //transform.originOffset.y;

        markShape.getShape().set(0f, 0f, width, height)
        markShape.setX(interactionShape.getX() + originX)
        markShape.setY(interactionShape.getY() + originY)
    }

    override fun setPosition(x: Float, y: Float) {
        super.setPosition(x, y)
        updateInteractionMarkShape()
    }

    override fun setPosition(pos: Vector2) {
        super.setPosition(pos)
        updateInteractionMarkShape()
    }

    override fun startToInteract() {
        super.startToInteract()
        // startToInteract re-adds the components the base class builds, so they are taken away again here.
        if (!mCollisionObstacle) {
            remove(CollisionObstacleComponent::class.java)
        }
        remove(CollisionEffectComponent::class.java)
    }

    // A portal drawn with no sprite still has an area to stand in, and — unlike the chest — the Java put
    // x from the position's y and y from its x here. Kept as-is; the mark shape is what the player sees.
    override fun createShapeInteraction(): Shape<*> {
        if (isRendable()) {
            return super.createShapeInteraction()
        }
        val interactionShape = CircleShape()
        interactionShape.setY(getPosition().x)
        interactionShape.setX(getPosition().y)
        val radius = /*isClickable ? 1F :*/ 0.5f
        interactionShape.setRadius(radius)
        return interactionShape
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        !mCollisionObstacle && mActivatedByQuestId == null && mIsActivated &&
            InteractionState.STATE_ACTIVATED == currentState!!.name &&
            aEntity.mInteraction.type == IInteraction.Type.HERO

    protected fun teleport() {
        if (mIsActivated && mTargetMapId != null &&
            InteractionState.STATE_ACTIVATED == currentState!!.name
        ) {
            EventDispatcher.onNewMapRequested(mTargetMapId, null)
        }
    }

    /*************************************** PHYSICAL COLLISION ************************************/
    override fun createShapeCollision(): Shape<*> {
        val shapeCollision = CircleShape()
        shapeCollision.setY(0f)
        shapeCollision.setX(0f)
        shapeCollision.setRadius(0.5f)
        return shapeCollision
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret && mActivatedByItem == null && InteractionState.STATE_ACTIVATED == currentState!!.name) {
            teleport()
        }
        return ret
    }

    /************************ RENDERING *********************************/
    override fun render(batch: Batch?) {
        super.render(batch)
        renderMark(batch)
    }

    // The exclamation mark over a portal you can use, or the item silhouette over one that still wants
    // that item.
    fun renderMark(batch: Batch?) {
        if (!mIsInteractionShown) return

        // The Java computed these two and never used them; kept for fidelity, silenced for the reader.
        @Suppress("UNUSED_VARIABLE")
        val widthFrame = shapeInteraction.getWidth() / MyGame.SCALE_FACTOR
        @Suppress("UNUSED_VARIABLE")
        val heightFrame = shapeInteraction.getHeight() / MyGame.SCALE_FACTOR

        // The regions, the mark and the batch all existed unguarded in the Java — the first two are set
        // in the constructor whenever the portal is clickable, which is the only way a mark is ever
        // shown, and the renderer always hands over its batch; each `?: return` marks that boundary.
        val spriteBatch = batch ?: return
        val markShape = mMarkShape ?: return
        val interactionRegion: TextureRegion =
            if (mActivatedByItem != null) mInteractionEmptyTextureRegion ?: return
            else mInteractionTextureRegion ?: return
        val width = interactionRegion.regionWidth.toFloat()
        val height = interactionRegion.regionHeight.toFloat()

        spriteBatch.draw(
            interactionRegion,
            markShape.getX(), markShape.getY(),
            0f, 0f,
            width, height,
            MyGame.SCALE_FACTOR, MyGame.SCALE_FACTOR,
            0f
        )
        val activatedByItem = mActivatedByItem
        if (activatedByItem != null) {
            val item = ItemFactory
                .getInventoryItem(Item.ItemTypeID.valueOf(activatedByItem))
            // An item whose texture has not been loaded simply has no silhouette to draw (the Java's
            // textureRegion!! was an NPE for that).
            val itemRegion = item.textureRegion ?: return
            spriteBatch.draw(
                itemRegion,
                markShape.getX() + (width - itemRegion.regionWidth) / 2 * MyGame.SCALE_FACTOR,
                markShape.getY() + (height - itemRegion.regionHeight) / 2 * MyGame.SCALE_FACTOR,
                0f, 0f,
                itemRegion.regionWidth.toFloat(), itemRegion.regionHeight.toFloat(),
                MyGame.SCALE_FACTOR, MyGame.SCALE_FACTOR,
                0f
            )
        }
    }

    override fun onTouchInteraction() {
        if (mActivatedByItem == null && InteractionState.STATE_ACTIVATED == currentState!!.name) {
            teleport()
        }
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        def.isClickable && mIsActivated && mIsInteractionShown &&
            // The mark exists whenever the portal is clickable — which gates this whole && chain; the
            // ?. lets the compiler see it where the Java dereferenced the field blind.
            (mMarkShape?.getBounds()?.contains(x, y) == true || shapeInteraction.getBounds().contains(x, y))

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (!def.isClickable) {
            teleport()
        } else {
            mIsInteractionShown = true
            val activatedByItem = mActivatedByItem
            if (activatedByItem != null) {
                // No player, no inventory, no item to hand over: the Java's getPlayer()!! was an NPE
                // for the first two, a skipped unlock for the third is what the ?. chain says.
                val items = map.getPlayer()?.getItemsInventoryById(activatedByItem)
                if (items != null && items.size > 0) {
                    mActivatedByItem = null
                    //  map.getPlayer().removeItem(items.first());
                    // TO DO store activation in persitence before removing item
                }
            }
        }
    }

    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (mActivatedByQuestId == null && InteractionState.STATE_ACTIVATED == currentState!!.name) {
            mIsActivated = true
        }
        mIsInteractionShown = false
    }

    fun isActivated(): Boolean = mIsActivated

    fun setActivated(isActivated: Boolean) {
        mIsActivated = isActivated
    }

    fun getTargetMapId(): String? = mTargetMapId

    fun isDefaultStart(): Boolean = mIsDefaultStart

    /************************ QUEST *********************************/
    override fun onQuestActivated(aQuest: Quest?) {}

    // The quest it was waiting for is done: the portal unlocks itself, and stops listening.
    override fun onQuestCompleted(aQuest: Quest?) {
        val activatedByQuestId = mActivatedByQuestId
        // `==` on the two nullables where the Java wrote aQuest!!.id!!.compareTo(…) == 0: a callback
        // without a quest or without an id simply is not the one this portal waits for.
        if (activatedByQuestId != null && aQuest?.id == activatedByQuestId) {
            mActivatedByQuestId = null
        }
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {}

    fun getQuestId(): String? = mQuestId

    fun setQuestId(aQuestId: String?) {
        mQuestId = aQuestId
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        if (!res && aAction != null && InteractionActionType.ActionType.REMOVED == aAction.type) {
            map.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        return res
    }

    companion object {
        private const val KEY_STATE = "state"
    }
}
