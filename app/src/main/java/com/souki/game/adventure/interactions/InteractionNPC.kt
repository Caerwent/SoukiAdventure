package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.dialogs.DialogsManager
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.effects.EffectFactory
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.screens.GenericUI

// A non-player character: walks a path if given one, shows a speech-bubble mark when the hero stands
// next to it, and hands out its conversation when the hero taps it. QuestManager uses it to advance
// TALK-style quest tasks.
//
// mDialogId stays public like the Java field was; getDialogId()/setDialogId() keep their names because
// a Kotlin property of the same JVM name would clash with them.
class InteractionNPC(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionFollowPath(aDef, x, y, aMapping, aProperties, aMap) {

    // The Java field was public and DialogTable read it; every caller is inside this class now, and
    // getDialogId()/setDialogId() are what QuestManager and the challenges use. @JvmField is dropped with
    // the last Java reader gone — the field is private and kotlinx cannot see it either way.
    private var mDialogId: String? = null

    protected var mQuestId: String? = null

    private var mIsInteractionShown: Boolean = false
    private var mMarkShape: RectangleShape? = null
    private var mInteractionTextureRegion: TextureRegion? = null

    init {
        mType = IInteraction.Type.NPC
        mInteractionTextureRegion = GenericUI.getInstance().getTextureAtlas().findRegion("InteractionDialog")
        initialize(x, y, aMapping)
        mMarkShape = RectangleShape()
        updateInteractionMarkShape()
    }

    override fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        super.initialize(x, y, aMapping)
        mDialogId = mProperties["dialogId"] as String?
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val dialogId = aGameSession.get<SessionValue.StringValue>(mMap?.mapName, getId(), KEY_DIALOG_ID)?.value
        if (dialogId != null) {
            mDialogId = dialogId
        }
    }

    // No `!!` on the dialogue id: the Java handed `getDialogId()` straight to the session, and an NPC
    // with no `dialogId` in its Tiled object — or one whose quest has not assigned it yet — is a
    // ordinary case, not a bug. It used to write a JSON null leaf and come back as null.
    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        aGameSession.put(mMap!!.mapName, mId!!, KEY_DIALOG_ID, SessionValue.StringValue(getDialogId()))
        return aGameSession
    }

    fun updateInteractionMarkShape() {
        val markShape = mMarkShape ?: return

        val transform = this.getComponent(TransformComponent::class.java)
        // toFloat(): getRegionWidth()/getRegionHeight() return int, which Java widened silently.
        val widthFrame = mCurrentFrame!!.regionWidth.toFloat()
        val heightFrame = mCurrentFrame!!.regionHeight.toFloat()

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

    fun getDialogId(): String? = mDialogId

    // Switching the conversation is worth remembering: an NPC whose dialogue has moved on (a quest
    // advanced) must keep the new one across sessions.
    fun setDialogId(aDialogId: String?) {
        mDialogId = aDialogId
        if (getPersistence() != IInteraction.Persistence.NONE) {
            saveInPersistence()
        }
    }

    /************************ RENDERING *********************************/
    override fun render(batch: Batch?) {
        super.render(batch)
        val transform = this.getComponent(TransformComponent::class.java)
        val interactionRegion = mInteractionTextureRegion

        if (mIsInteractionShown && interactionRegion != null) {
            val widthFrame = mCurrentFrame!!.regionWidth.toFloat()
            val heightFrame = mCurrentFrame!!.regionHeight.toFloat()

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

    /************************ INTERACTION *********************************/
    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        aEntity.mInteraction!!.getType() == IInteraction.Type.HERO

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (isClickable()) {
            mIsInteractionShown = true
        }
    }

    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        mIsInteractionShown = false
        if (getDialogId() != null) {
            EventDispatcher.getInstance()
                .onStopDialog(DialogsManager.getInstance().getDialog(getDialogId()))
        }
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        mIsInteractionShown &&
            ((mMarkShape!!.getBounds().contains(x, y)) || getShapeInteraction()!!.getBounds().contains(x, y))

    override fun onTouchInteraction() {
        QuestManager.getInstance().onNPC(this)
        if (getDialogId() != null) {
            //Gdx.app.debug("DEBUG", "start dialog " + getDialogId());

            EventDispatcher.getInstance()
                .onStartDialog(DialogsManager.getInstance().getDialog(getDialogId()))
        }
    }

    /************************ EVENTS*********************************/
    fun getQuestId(): String? = mQuestId

    fun setQuestId(aQuestId: String?) {
        mQuestId = aQuestId
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        //Gdx.app.debug("DEBUG", "doAction target=" + getId() + " actionType=" + aAction.type.name() + " value=" + aAction.value);
        if (!res && aAction != null && InteractionActionType.ActionType.DIALOG == aAction.type) {
            setDialogId(aAction.value)
        } else if (!res && aAction != null && InteractionActionType.ActionType.LAUNCH_EFFECT == aAction.type) {
            launchEffect(EffectFactory.getInstance().getEffect(Effect.Type.valueOf(aAction.value!!))!!)
        } else if (!res && aAction != null && InteractionActionType.ActionType.REMOVED == aAction.type) {
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        return res
    }

    companion object {
        private const val KEY_DIALOG_ID = "dialog_id"
    }
}
