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

    private lateinit var mClose: Image

    // Plain protected properties: the @JvmField these carried through packet 3 existed only because the
    // six panels used to *assign* them from Java (wave 6b's rule for a converted base class). All seven
    // subclasses are Kotlin now, so a protected property reaches them and the backing-field restriction is
    // lifted — same release the Interaction base class got at the end of wave 6c.
    //
    // mContent is assigned at the declaration rather than with lateinit, and before the createView() call
    // at the end of init below, because the overrides read it while building their own layout.
    protected var mContent = Table()

    protected var mInteractionChallenge: InteractionChallenge? = null

    // Private: only layout() reads and clears the guard, no override touches it.
    private var mSizeInvalid = true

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

    // Map<String, Any?>: what PropertiesMapSerializer produces and what InteractionChallenge.mProperties
    // already is. The panels override setProperties with the same type now that they are Kotlin.
    fun setInteractionChallenge(
        aInteractionChallenge: InteractionChallenge?,
        aProperties: Map<String, Any?>?,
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

    protected open fun setProperties(aProperties: Map<String, Any?>?) = Unit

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

    // Non-null GameSession on both hooks: the only caller is InteractionChallenge, which passes
    // Profile.persistentGameSession or GameSession.getInstance(), and every override dereferenced it
    // without a test.
    open fun restoreFromPersistence(aGameSession: GameSession) = Unit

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
