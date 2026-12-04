package com.souki.game.adventure.interactions

import com.badlogic.gdx.Gdx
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
    aMap: GameMap
) : InteractionFollowPath(aDef, x, y, aMapping, aProperties, aMap) {

    // The Java field was public and DialogTable read it; every caller is inside this class now, and
    // getDialogId()/setDialogId() are what QuestManager and the challenges use. It is private, so
    // kotlinx cannot see it either way — it is not a JSON key.
    private var mDialogId: String? = null

    protected var mQuestId: String? = null

    private var mIsInteractionShown: Boolean = false
    private var mMarkShape: RectangleShape? = null
    private var mInteractionTextureRegion: TextureRegion? = null

    init {
        type = IInteraction.Type.NPC
        mInteractionTextureRegion = GenericUI.getInstance().getTextureAtlas().findRegion("InteractionDialog")
        initialize(x, y, aMapping)
        mMarkShape = RectangleShape()
        updateInteractionMarkShape()
    }

    override fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        super.initialize(x, y, aMapping)
        mDialogId = properties["dialogId"] as String?
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val dialogId = aGameSession.get<SessionValue.StringValue>(map.mapName, id, KEY_DIALOG_ID)?.value
        if (dialogId != null) {
            mDialogId = dialogId
        }
    }

    // No `!!` on the dialogue id: the Java handed `getDialogId()` straight to the session, and an NPC
    // with no `dialogId` in its Tiled object — or one whose quest has not assigned it yet — is a
    // ordinary case, not a bug. It used to write a JSON null leaf and come back as null.
    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        aGameSession.put(map.mapName, id, KEY_DIALOG_ID, SessionValue.StringValue(getDialogId()))
        return aGameSession
    }

    fun updateInteractionMarkShape() {
        val markShape = mMarkShape ?: return

        val transform = this.getComponent(TransformComponent::class.java)
        // toFloat(): getRegionWidth()/getRegionHeight() return int, which Java widened silently. A
        // frameless NPC has no mark size to compute (the Java's currentFrame!! was the NPE).
        val frame = currentFrame ?: return
        val widthFrame = frame.regionWidth.toFloat()
        val heightFrame = frame.regionHeight.toFloat()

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
        if (persistence != IInteraction.Persistence.NONE) {
            saveInPersistence()
        }
    }

    /************************ RENDERING *********************************/
    override fun render(batch: Batch?) {
        super.render(batch)
        val transform = this.getComponent(TransformComponent::class.java)
        val interactionRegion = mInteractionTextureRegion

        if (mIsInteractionShown && interactionRegion != null) {
            // A frameless NPC cannot size the mark (the Java's currentFrame!! / batch!! were NPEs);
            // the batch arrives from the renderer, so the ?. below only marks its parameter type.
            val frame = currentFrame ?: return
            val widthFrame = frame.regionWidth.toFloat()
            val heightFrame = frame.regionHeight.toFloat()

            val width = interactionRegion.regionWidth.toFloat()
            val height = interactionRegion.regionHeight.toFloat()

            //Allow for Offset
            val originX = (widthFrame - width) / 2 * transform.scale //transform.originOffset.x;
            val originY = heightFrame * transform.scale //transform.originOffset.y;

            batch?.draw(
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
        aEntity.mInteraction.type == IInteraction.Type.HERO

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (isClickable) {
            mIsInteractionShown = true
        }
    }

    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        mIsInteractionShown = false
        if (getDialogId() != null) {
            EventDispatcher
                .onStopDialog(DialogsManager.getDialog(getDialogId()))
        }
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        mIsInteractionShown &&
            // The mark exists as soon as the interaction is shown, which gates this && chain; ?. says
            // it where the Java dereferenced the field blind (same shape as InteractionPortal).
            (mMarkShape?.getBounds()?.contains(x, y) == true || shapeInteraction.getBounds().contains(x, y))

    override fun onTouchInteraction() {
        QuestManager.onNPC(this)
        if (getDialogId() != null) {
            //Gdx.app.debug("DEBUG", "start dialog " + getDialogId());

            EventDispatcher
                .onStartDialog(DialogsManager.getDialog(getDialogId()))
        }
    }

    /************************ EVENTS*********************************/
    fun getQuestId(): String? = mQuestId

    fun setQuestId(aQuestId: String?) {
        mQuestId = aQuestId
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        //Gdx.app.debug("DEBUG", "doAction target=" + id + " actionType=" + aAction.type.name() + " value=" + aAction.value);
        if (!res && aAction != null && InteractionActionType.ActionType.DIALOG == aAction.type) {
            setDialogId(aAction.value)
        } else if (!res && aAction != null && InteractionActionType.ActionType.LAUNCH_EFFECT == aAction.type) {
            // An effect value that names no loaded effect launches nothing — the Java's chained !!
            // threw there, which was noisy about which action was broken; say it in the log instead.
            val effectValue = aAction.value
            val effect = effectValue?.let { EffectFactory.getEffect(Effect.Type.valueOf(it)) }
            if (effect == null) {
                Gdx.app.error("InteractionNPC", "LAUNCH_EFFECT " + aAction.value + " names no loaded effect")
                return res
            }
            launchEffect(effect)
        } else if (!res && aAction != null && InteractionActionType.ActionType.REMOVED == aAction.type) {
            map.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        return res
    }

    companion object {
        private const val KEY_DIALOG_ID = "dialog_id"
    }
}
