package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.Window
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.InventorySlot
import com.souki.game.adventure.gui.UIStage
import com.souki.game.adventure.interactions.InteractionChallenge
import com.souki.game.adventure.interactions.InteractionEvent
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 04/04/2017.
 */
open class ChallengeUI : Window("", GenericUI.getInstance().getSkin(), "solidbackground") {

    enum class ChallengeType(val clazz: Class<out ChallengeUI>) {
        TEST(ChallengeTest::class.java),
        MACHINE(ChallengeMachine::class.java),
        PUZZLE(ChallengeSlidingPuzzle::class.java),
        PORTAL_CHECKPOINT(ChallengePortalCheckpoint::class.java),
        STEAM_MACHINE(ChallengeSteamMachine::class.java),
        INPUT_CODE(ChallengeInputCode::class.java),
        LASER(ChallengeLaser::class.java),
    }

    companion object {

        // The Java did `aType.mClass.newInstance()`. That method is deprecated because it swallows the
        // constructor's own exception into an InstantiationException with no cause; getDeclaredConstructor
        // .newInstance() propagates the real reason. Same behaviour for the game — null either way, and
        // InteractionChallenge dereferences it — but a broken challenge panel now leaves a readable cause
        // on the stack trace instead of an empty one.
        @JvmStatic
        fun createInstance(aType: ChallengeType): ChallengeUI? = try {
            aType.clazz.getDeclaredConstructor().newInstance()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Dead in the Java too: declared, never assigned nor read. Kept so the field list stays reviewable;
    // wave 9 can drop it.
    @Suppress("unused")
    protected var mTable: Table? = null

    protected lateinit var mClose: Image

    // @JvmField with the Java names, exactly as the wave 6b rule for a converted base class: the six
    // panels still written in Java *read and assign* these two (mContent is their layout root, and every
    // one of them calls mInteractionChallenge.getMap()/getId()/setState()). A Kotlin property would put
    // both behind private backing fields that Java cannot reach. They become plain properties in packet 4,
    // when those six are Kotlin.
    // Initialised at the declaration rather than lateinit: @JvmField cannot apply to a lateinit
    // property, and the field has to exist before the createView() call at the end of init below.
    @JvmField
    protected var mContent = Table()

    @JvmField
    protected var mInteractionChallenge: InteractionChallenge? = null

    protected var mSizeInvalid = true

    init {
        mClose = Image(GenericUI.getInstance().getTextureAtlas().findRegion("checkbox_cross"))
        mClose.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                UIStage.getInstance().closeChallengeUI()
            }
        })
        add(mClose).top().right().expandX()
        row()
        add(mContent).top().left().fill().expand()
        // Called from the constructor, so every override runs before the subclass' own field
        // initialisers — the same ordering trap the wave 6c note records for Interaction.initialize.
        // An override of createView must therefore only assign its own fields, never read one.
        createView()
    }

    // HashMap and not Map: the six Java subclasses override setProperties with a raw `HashMap` parameter,
    // and the base hook has to keep the same erased JVM signature or they stop overriding it. The caller
    // is InteractionChallenge, whose mProperties is already a HashMap produced by PropertiesMapSerializer.
    fun setInteractionChallenge(
        aInteractionChallenge: InteractionChallenge?,
        aProperties: HashMap<String, Any?>?,
    ) {
        mInteractionChallenge = aInteractionChallenge
        setProperties(aProperties)
        createDragAndDropTarget(UIStage.getInstance().getMainHUD()!!.getItemDragAndDrop())
    }

    // No caller anywhere — InteractionChallenge goes through the GameSession-taking overload below.
    // Kept for the same reason the Java kept it; wave 9 can drop it.
    @Suppress("unused")
    fun restoreFromPersistence() {
        mInteractionChallenge?.restoreFromPersistence()
    }

    // Used by the subclasses: ChallengePortalCheckpoint and ChallengeSlidingPuzzle call this no-arg form
    // after the player solves part of the panel.
    protected fun saveInPersistence() {
        mInteractionChallenge?.saveInPersistence()
    }

    protected open fun setProperties(aProperties: HashMap<String, Any?>?) = Unit

    protected open fun createDragAndDropTarget(aDragAndDrop: DragAndDrop?) = Unit

    protected open fun removeDragAndDropTarget(aDragAndDrop: DragAndDrop?) = Unit

    open fun onItemDrop(aSourceSlot: InventorySlot?) = Unit

    protected open fun createView() = Unit

    protected open fun layoutView() = Unit

    override fun layout() {
        super.layout()
        // Order is semantic: the size has to be settled by super before layoutView reads it, and the
        // guard makes that happen once per size change rather than on every layout pass.
        if (mSizeInvalid) {
            mSizeInvalid = false
            layoutView()
        }
    }

    open fun release() {
        if (UIStage.getInstance().getMainHUD() != null) {
            removeDragAndDropTarget(UIStage.getInstance().getMainHUD()!!.getItemDragAndDrop())
        }
    }

    open fun restoreFromPersistence(aGameSession: GameSession?) = Unit

    open fun saveInPersistence(aGameSession: GameSession): GameSession = aGameSession

    protected fun challengeCompleted() {
        EventDispatcher.getInstance().onInteractionEvent(
            InteractionEvent(
                mInteractionChallenge!!.getId(),
                InteractionEvent.EventType.CHALLENGE_COMPLETED.name,
                null,
            ),
        )
    }
}
