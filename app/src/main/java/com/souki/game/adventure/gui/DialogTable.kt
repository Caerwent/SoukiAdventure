package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.souki.game.adventure.dialogs.GameDialog
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IDialogListener
import com.souki.game.adventure.interactions.InteractionEvent
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 06/01/2017.
 */
class DialogTable(aWidth: Int, aHeight: Int) : Table(), IDialogListener {

    private val mLabel: Label
    private val mSpeakerLabel: Label
    private val mScrollPane: ScrollPane
    private var mDialog: GameDialog? = null
    private var mCurrentDialogIdx = 0
    private var mCurrentDialogPhraseIdx = 0
    private var mSpeaker: String? = null

    init {
        setSize(aWidth.toFloat(), aHeight.toFloat())
        mSpeakerLabel = Label("", GenericUI.getInstance().getSkin(), "dialog-speaker")
        mSpeakerLabel.setAlignment(Align.topLeft)
        add(mSpeakerLabel).top().left()
        row()
        mLabel = Label("", GenericUI.getInstance().getSkin(), "dialog-detail")
        mLabel.setWrap(true)
        mLabel.setSize(aWidth.toFloat(), aHeight.toFloat())
        mLabel.setAlignment(Align.topLeft)
        mScrollPane = ScrollPane(mLabel, GenericUI.getInstance().getSkin(), "dialogPane")
        add(mScrollPane).pad(14f, 14f, 14f, 14f).expandX().fill().top().left()
        mScrollPane.setScrollingDisabled(true, false)
        mScrollPane.setFadeScrollBars(false)
        mScrollPane.setFlickScroll(true)
        setBackground(GenericUI.getInstance().getSkin().getDrawable("dialog"))
        setSkin(GenericUI.getInstance().getSkin())
        setName("Dialog")
        row()
        addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                val dialog = mDialog
                if (dialog != null) {
                    displayNextDialog()
                }
            }
        })
        setTouchable(Touchable.enabled)
        EventDispatcher.addDialogListener(this)
    }

    private fun displayNextDialog() {
        val dialog = mDialog ?: return

        // getDialogs() is an ArrayList now that GameDialog is Kotlin, so size is a property rather than
        // the public field of com.badlogic.gdx.utils.Array. A dialog with no steps (the Java's NPE here)
        // reads as an exhausted one and falls through to the close branch below rather than hanging on
        // screen.
        val steps = dialog.dialogs ?: ArrayList()
        if (mCurrentDialogIdx < steps.size) {
            val dialogStep = steps[mCurrentDialogIdx]

            val speaker = dialogStep.speaker
            mSpeaker = if (speaker != null && speaker.isNotEmpty()) speaker else null

            // A step with no phrases (the Java's NPE) reads as a used-up one and the else branch below
            // moves on to the next step.
            val phrases = dialogStep.phrases ?: ArrayList()
            if (mCurrentDialogPhraseIdx < phrases.size) {
                mLabel.setText(phrases[mCurrentDialogPhraseIdx])
                mSpeakerLabel.setVisible(mSpeaker != null)
                mSpeakerLabel.setText(mSpeaker ?: "")
                mCurrentDialogPhraseIdx++
            } else {
                mCurrentDialogIdx++
                mCurrentDialogPhraseIdx = 0
                mSpeaker = null
                displayNextDialog()
                return
            }
            mScrollPane.layout()
        } else {
            QuestManager.onDialogEnd(dialog)
            val event = InteractionEvent(null, InteractionEvent.EventType.DIALOG.name, dialog.id)
            EventDispatcher.onInteractionEvent(event)
            onStopDialog(dialog)
        }
    }

    override fun onStartDialog(aDialog: GameDialog?) {
        mDialog = aDialog
        mCurrentDialogIdx = 0
        mCurrentDialogPhraseIdx = 0
        mSpeaker = null
        setVisible(true)
        displayNextDialog()
    }

    override fun onStopDialog(aDialog: GameDialog?) {
        val dialog = mDialog
        if (dialog != null && aDialog != null && dialog.id == aDialog.id) {
            mDialog = null
            mCurrentDialogIdx = 0
            mCurrentDialogPhraseIdx = 0
            mSpeaker = null
            setVisible(false)
        }
    }
}
