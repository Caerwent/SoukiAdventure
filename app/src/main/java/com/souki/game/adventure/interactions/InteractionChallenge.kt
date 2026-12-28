package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.gui.UIStage
import com.souki.game.adventure.gui.challenge.ChallengeUI
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.screens.GenericUI

// A mini-game standing on the map: the interaction only owns the mark that invites the player and the
// plumbing that opens the ChallengeUI panel; the puzzle itself lives in that panel, and persists itself
// through the same GameSession the interaction writes its state to.
//
// Its z-index can be 0, which takes it out of the depth sort entirely — and with it its collision
// components, so a ground-level challenge neither blocks nor is drawn over the hero.
class InteractionChallenge(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    // Declared before the init block, which calls initialize(); the base constructor does not reach
    // initialize(), so nothing reads these before the init block runs.
    // protected, not public: every reader is inside this class now that the 22 subclasses of
    // Interaction are Kotlin. The ChallengeUI instances the challenges hold are their own fields.
    // Nullable, and not lateinit: super.initialize() virtually calls restoreFromPersistence(), which
    // lands in the override below while this field is still null — the init block has not reached
    // initialize() yet. The two persistence overrides keep that construction window null-safe.
    protected var mChallengeUI: ChallengeUI? = null

    // Same: the template's "type" is read once, in initialize, and getChallengeType() is the only reader.
    protected lateinit var mChallengeType: String

    protected var mZindex: Int = 1

    private var mIsInteractionShown: Boolean = false
    private var mMarkShape: RectangleShape? = null
    private var mInteractionTextureRegion: TextureRegion? = null

    init {
        type = IInteraction.Type.CHALLENGE
        mInteractionTextureRegion = GenericUI.getInstance().getTextureAtlas().findRegion("InteractionDialog")
        initialize(x, y, aMapping)
        mMarkShape = RectangleShape()
        updateInteractionMarkShape()
    }

    override fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        super.initialize(x, y, aMapping)
        // The one door from the data file to a panel: a challenge template with no "type" key, or one
        // naming no ChallengeType, fails here — requireNotNull catches the first case, valueOf the
        // second. createPanel() has no fallback either, so a kind that is not wired is a compile error
        // rather than a null panel.
        val challengeType = requireNotNull(properties["type"] as String?) {
            "challenge ${aMapping.id} has no type"
        }
        mChallengeType = challengeType
        val panel = ChallengeUI.ChallengeType.valueOf(challengeType).createPanel()
        mChallengeUI = panel
        panel.setInteractionChallenge(this, properties)
        if (persistence == IInteraction.Persistence.GAME) {
            panel.restoreFromPersistence(Profile.getInstance().persistentGameSession)
        } else if (persistence == IInteraction.Persistence.SESSION) {
            panel.restoreFromPersistence(GameSession.getInstance())
        }
        mZindex = if (properties.containsKey("zindex")) {
            (properties["zindex"] as Float).toInt()
        } else {
            super.zIndex
        }
    }

    fun getChallengeType(): ChallengeUI.ChallengeType = ChallengeUI.ChallengeType.valueOf(mChallengeType)

    override fun startToInteract() {
        super.startToInteract()
        if (zIndex == 0) {
            remove(CollisionObstacleComponent::class.java)
            remove(CollisionEffectComponent::class.java)
        }
    }

    override val zIndex: Int get() = mZindex

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val state = aGameSession.get<SessionValue.StringValue>(map.mapName, id, KEY_STATE)?.value
        if (state != null) {
            setState(state)
        }
        // ?. for the construction window: the base initialize() calls this override before
        // initialize() below has created the panel, and a challenge with no panel yet has no panel
        // state to restore.
        mChallengeUI?.restoreFromPersistence(aGameSession)
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        var session = aGameSession
        // `?.` not `!!`: a challenge that never entered a state has no name to store, and unload
        // must not crash on it; the session simply records no state for it.
        session.put(map.mapName, id, KEY_STATE, SessionValue.StringValue(currentState?.name))
        // Same construction-window guard as restoreFromPersistence; a session saved before the panel
        // simply records no panel state.
        mChallengeUI?.let { session = it.saveInPersistence(session) }
        return session
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        aEntity.mInteraction.type == IInteraction.Type.HERO

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (isClickable) {
            mIsInteractionShown = true
        }
    }

    // Walking away closes the panel — but only if *this* challenge is the one open, so a panel opened
    // from elsewhere is left alone.
    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (hasCollisionInteraction(aEntity)) {
            mIsInteractionShown = false
            val currentChallengeUI = UIStage.getInstance().getChallengeUIOpened()
            if (currentChallengeUI != null && currentChallengeUI === mChallengeUI) {
                UIStage.getInstance().closeChallengeUI()
            }
        }
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        mIsInteractionShown &&
            (mMarkShape!!.getBounds().contains(x, y) || shapeInteraction.getBounds().contains(x, y))

    // Tapping the same challenge twice closes it; tapping another swaps panels.
    override fun onTouchInteraction() {
        val currentChallengeUI = UIStage.getInstance().getChallengeUIOpened()
        if (currentChallengeUI != null) {
            UIStage.getInstance().closeChallengeUI()
            if (currentChallengeUI !== mChallengeUI) {
                UIStage.getInstance().openChallengeUI(mChallengeUI)
            }
        } else {
            UIStage.getInstance().openChallengeUI(mChallengeUI)
        }
    }

    protected fun closeChallengeUI() {
        val currentChallengeUI = UIStage.getInstance().getChallengeUIOpened()
        if (currentChallengeUI != null && currentChallengeUI !== mChallengeUI) {
            UIStage.getInstance().closeChallengeUI()
        }
    }

    /************************ RENDERING *********************************/
    override fun render(batch: Batch?) {
        super.render(batch)
        val transform = this.getComponent(TransformComponent::class.java)
        val interactionRegion = mInteractionTextureRegion

        if (mIsInteractionShown && interactionRegion != null) {
            val widthFrame = currentFrame!!.regionWidth.toFloat()
            val heightFrame = currentFrame!!.regionHeight.toFloat()

            val width = interactionRegion.regionWidth.toFloat()
            val height = interactionRegion.regionHeight.toFloat()

            //Allow for Offset
            val originX = (widthFrame - width) / 2 * transform.scale //transform.originOffset.x;
            val originY = heightFrame * transform.scale //transform.originOffset.y;

            batch!!.draw(
                interactionRegion,
                transform.position.x + transform.originOffset.x,
                transform.position.y + transform.originOffset.y,
                originX, originY,
                width, height,
                transform.scale, transform.scale,
                transform.angle
            )
        }
    }

    fun updateInteractionMarkShape() {
        val markShape = mMarkShape ?: return

        val transform = this.getComponent(TransformComponent::class.java)
        val widthFrame = currentFrame!!.regionWidth.toFloat()
        val heightFrame = currentFrame!!.regionHeight.toFloat()

        val interactionRegion = mInteractionTextureRegion ?: return
        val width = interactionRegion.regionWidth.toFloat()
        val height = interactionRegion.regionHeight.toFloat()

        //Allow for Offset
        val originX = (widthFrame - width) / 2 * transform.scale //transform.originOffset.x;
        val originY = heightFrame * transform.scale //transform.originOffset.y;

        markShape.getShape().set(0f, 0f, width, height)
        markShape.setX(transform.position.x + transform.originOffset.x + originX)
        markShape.setY(transform.position.y + transform.originOffset.y + originY)
    }

    override fun setPosition(x: Float, y: Float) {
        super.setPosition(x, y)
        updateInteractionMarkShape()
    }

    override fun setPosition(pos: Vector2) {
        super.setPosition(pos)
        updateInteractionMarkShape()
    }

    // The panel holds listeners on the UI stage; leaving the map has to let them go. The panel
    // always exists by destroy time (the constructor's initialize() creates it), hence ?..
    override fun destroy() {
        mChallengeUI?.release()
        super.destroy()
    }

    companion object {
        private const val KEY_STATE = "state"
    }
}
