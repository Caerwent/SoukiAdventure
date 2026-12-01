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
    aMap: GameMap?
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
        mType = IInteraction.Type.PORTAL

        if (mProperties.containsKey("activateQuestId")) {
            mQuestId = mProperties["activateQuestId"] as String?
        }
        if (mProperties.containsKey("targetMapId")) {
            mTargetMapId = mProperties["targetMapId"] as String?
        }
        if (mProperties.containsKey("isDefaultStart")) {
            mIsDefaultStart = java.lang.Boolean.parseBoolean(mProperties["isDefaultStart"] as String)
        }
        if (mProperties.containsKey("activatedByQuestId")) {
            mActivatedByQuestId = mProperties["activatedByQuestId"] as String?
        }
        if (mProperties.containsKey("activatedByItem")) {
            mActivatedByItem = mProperties["activatedByItem"] as String?
        }
        if (mProperties.containsKey("width")) {
            mWidth = (mProperties["width"] as Float).toInt()
        }
        if (mProperties.containsKey("height")) {
            mHeight = (mProperties["height"] as Float).toInt()
        }
        // forceObstacleCollision is a real JSON boolean, hence the cast to Boolean rather than a
        // parseBoolean of a String as its neighbours do.
        if (mProperties.containsKey("forceObstacleCollision")) {
            mCollisionObstacle = mProperties["forceObstacleCollision"] as Boolean
        }
        initialize(x, y, aMapping)
        if (isClickable()) {
            mInteractionTextureRegion = GenericUI.getInstance().getTextureAtlas().findRegion("Interaction")
            mInteractionEmptyTextureRegion =
                GenericUI.getInstance().getTextureAtlas().findRegion("InteractionEmpty")
            mMarkShape = RectangleShape()
            updateInteractionMarkShape()
            // An invisible portal still has to be drawn, so it registers its mark as a rendable of its own.
            if (!isRendable()) {
                add(VisualComponent(mInteractionTextureRegion, MarkRendable()))
            }
        }

        // A portal you walk through is not an obstacle, and never carries an effect zone.
        if (!mCollisionObstacle) {
            remove(CollisionObstacleComponent::class.java)
        }
        remove(CollisionEffectComponent::class.java)
        if (mActivatedByQuestId != null) {
            val quest = QuestManager.getInstance().getQuestFromId(mActivatedByQuestId)!!
            if (quest.isCompleted()) {
                mActivatedByQuestId = null
            } else {
                EventDispatcher.getInstance().addQuestListener(this)
            }
        }
    }

    // The depth-sorting stand-in for an invisible portal: it reports the mark's shape and its position in
    // the depth order, and draws the mark itself. Extracted from the anonymous class of the Java; the
    // `mIsRended` flag was its own field there and is its own property here.
    private inner class MarkRendable : IMapRendable {

        private var mIsRended: Boolean = false

        override fun isRendable(): Boolean = true

        override fun isRended(): Boolean = mIsRended

        override fun setRended(aRended: Boolean) {
            mIsRended = aRended
        }

        override fun render(batch: Batch?) {
            renderMark(batch)
        }

        override fun getShapeRendering(): Shape<*>? = mMarkShape

        override fun getZIndex(): Int = 2
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        super.restoreFromPersistence(aGameSession)
        val state = aGameSession.get<SessionValue.StringValue>(mMap?.mapName, mId, KEY_STATE)?.value
        if (state != null) {
            mCurrentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        super.saveInPersistence(aGameSession)
        // `?.` not `!!`: the Java dereferenced `mCurrentState.name` but a portal is not required to
        // have a `startState`, and unload must not crash on one that has none.
        aGameSession.put(mMap!!.mapName, mId!!, KEY_STATE, SessionValue.StringValue(mCurrentState?.name))

        return aGameSession
    }

    override fun updateInteraction(dt: Float) {
        super.updateInteraction(dt)
        if (isClickable()) {
            updateInteractionMarkShape()
        }
    }

    fun updateInteractionMarkShape() {
        val markShape = mMarkShape ?: return
        val interactionRegion = mInteractionTextureRegion ?: return

        val shapeInteraction = mShapeInteraction!!
        var widthFrame = shapeInteraction.getWidth() / MyGame.SCALE_FACTOR
        var heightFrame = shapeInteraction.getHeight() / MyGame.SCALE_FACTOR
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
        markShape.setX(shapeInteraction.getX() + originX)
        markShape.setY(shapeInteraction.getY() + originY)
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
        val shapeInteraction = CircleShape()
        shapeInteraction.setY(getPosition().x)
        shapeInteraction.setX(getPosition().y)
        val radius = /*isClickable() ? 1F :*/ 0.5f
        shapeInteraction.setRadius(radius)
        mShapeInteraction = shapeInteraction
        return mShapeInteraction!!
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        !mCollisionObstacle && mActivatedByQuestId == null && mIsActivated &&
            InteractionState.STATE_ACTIVATED == mCurrentState!!.name &&
            aEntity.mInteraction!!.getType() == IInteraction.Type.HERO

    protected fun teleport() {
        if (mIsActivated && mTargetMapId != null &&
            InteractionState.STATE_ACTIVATED == mCurrentState!!.name
        ) {
            EventDispatcher.getInstance().onNewMapRequested(mTargetMapId, null)
        }
    }

    /*************************************** PHYSICAL COLLISION ************************************/
    override fun createShapeCollision(): Shape<*> {
        val shapeCollision = CircleShape()
        shapeCollision.setY(0f)
        shapeCollision.setX(0f)
        shapeCollision.setRadius(0.5f)
        mShapeCollision = shapeCollision
        return mShapeCollision!!
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret && mActivatedByItem == null && InteractionState.STATE_ACTIVATED == mCurrentState!!.name) {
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

        val shapeInteraction = mShapeInteraction!!
        // The Java computed these two and never used them; kept for fidelity, silenced for the reader.
        @Suppress("UNUSED_VARIABLE")
        val widthFrame = shapeInteraction.getWidth() / MyGame.SCALE_FACTOR
        @Suppress("UNUSED_VARIABLE")
        val heightFrame = shapeInteraction.getHeight() / MyGame.SCALE_FACTOR

        val interactionRegion: TextureRegion =
            if (mActivatedByItem != null) mInteractionEmptyTextureRegion!! else mInteractionTextureRegion!!
        val width = interactionRegion.regionWidth.toFloat()
        val height = interactionRegion.regionHeight.toFloat()
        val markShape = mMarkShape!!

        batch!!.draw(
            interactionRegion,
            markShape.getX(), markShape.getY(),
            0f, 0f,
            width, height,
            MyGame.SCALE_FACTOR, MyGame.SCALE_FACTOR,
            0f
        )
        val activatedByItem = mActivatedByItem
        if (activatedByItem != null) {
            val item = ItemFactory.getInstance()
                .getInventoryItem(Item.ItemTypeID.valueOf(activatedByItem))
            val itemRegion = item.textureRegion!!
            batch.draw(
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
        if (mActivatedByItem == null && InteractionState.STATE_ACTIVATED == mCurrentState!!.name) {
            teleport()
        }
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        mDef.isClickable && mIsActivated && mIsInteractionShown &&
            (mMarkShape!!.getBounds().contains(x, y) || getShapeInteraction()!!.getBounds().contains(x, y))

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (!mDef.isClickable) {
            teleport()
        } else {
            mIsInteractionShown = true
            if (mActivatedByItem != null) {
                val items = mMap!!.getPlayer()!!.getItemsInventoryById(mActivatedByItem)
                if (items.size > 0) {
                    mActivatedByItem = null
                    //  mMap.getPlayer().removeItem(items.first());
                    // TO DO store activation in persitence before removing item
                }
            }
        }
    }

    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (mActivatedByQuestId == null && InteractionState.STATE_ACTIVATED == mCurrentState!!.name) {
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
        if (activatedByQuestId != null && aQuest!!.id!!.compareTo(activatedByQuestId) == 0) {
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
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        return res
    }

    companion object {
        private const val KEY_STATE = "state"
    }
}
