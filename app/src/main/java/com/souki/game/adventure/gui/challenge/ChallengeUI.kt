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
 *
 * Wave 10 (task 10): the panel hierarchy is sealed and its factory is a `when`.
 *
 * Sealed class rather than a separate `sealed interface ChallengeKind`: the seven panels already share
 * this scene2d Window base and its protected plumbing (mContent, the persistence hooks, the drag
 * target), so a second axis named ChallengeKind would only restate what the hierarchy says while every
 * implementation still had to extend ChallengeUI. The kind the data files name stays the ChallengeType
 * enum below — it is what an interaction template writes in properties["type"] — and createPanel() is
 * the one door from a kind to a panel.
 *
 * What that gives the compiler: the `when` has no `else`, so a ChallengeType entry that names no panel
 * does not compile; and with the class sealed the hierarchy is closed — no panel can come from outside
 * this package, and a `when` over a panel can be exhaustive. What it does not check, because nothing can
 * from Kotlin: a panel class that no kind names is dead code rather than an error, and a data file
 * naming a kind the game does not have fails at load, in ChallengeType.valueOf.
 */
sealed class ChallengeUI : Window("", GenericUI.getInstance().getSkin(), "solidbackground") {

    // The kinds the challenge templates name. createPanel() is the only place a kind becomes a panel:
    // the Java kept a Class<out ChallengeUI> on each entry and called
    // Class.getDeclaredConstructor().newInstance() — reflection that no longer has anything to do here.
    // The old factory caught a constructor's own exception and returned null, which InteractionChallenge
    // dereferenced on the next line: the same failure, one frame later and with the cause printed
    // instead of the NPE. Letting the constructor throw says what actually broke.
    enum class ChallengeType {
        TEST,
        MACHINE,
        PUZZLE,
        PORTAL_CHECKPOINT,
        STEAM_MACHINE,
        INPUT_CODE,
        LASER,
        ;

        fun createPanel(): ChallengeUI = when (this) {
            TEST -> ChallengeTest()
            MACHINE -> ChallengeMachine()
            PUZZLE -> ChallengeSlidingPuzzle()
            PORTAL_CHECKPOINT -> ChallengePortalCheckpoint()
            STEAM_MACHINE -> ChallengeSteamMachine()
            INPUT_CODE -> ChallengeInputCode()
            LASER -> ChallengeLaser()
        }
    }

    // The corner cross. Assigned at the declaration, so the lateinit it carried is unnecessary: a val
    // with an initialiser is set before the init block below runs, which is where it is used. Sealing
    // the class changed nothing about that — it only made the subclass set a when exhaustive.
    private val mClose = Image(GenericUI.getInstance().getTextureAtlas().findRegion("checkbox_cross"))

    // Protected properties: all seven subclasses are Kotlin, so a protected property reaches them and the
    // panels can assign them.
    //
    // mContent is assigned at the declaration rather than with lateinit, and before the createView() call
    // at the end of init below, because the overrides read it while building their own layout.
    protected var mContent = Table()

    protected var mInteractionChallenge: InteractionChallenge? = null

    // Private: only layout() reads and clears the guard, no override touches it.
    private var mSizeInvalid = true

    init {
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

    // Map<String, Any?>: what PropertiesMapSerializer produces and what InteractionChallenge.properties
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
    // Not part of the dead-field pass: it is a public method on the Java surface, so it stays.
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
        EventDispatcher.onInteractionEvent(
            InteractionEvent(
                mInteractionChallenge!!.id,
                InteractionEvent.EventType.CHALLENGE_COMPLETED.name,
                null,
            ),
        )
    }
}
