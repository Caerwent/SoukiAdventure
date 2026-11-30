package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Container
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 07/04/2017.
 */
class ChallengeInputCode : ChallengeUI() {

    companion object {
        private const val KEY_IS_RESOLVED = "IS_RESOLVED"

        private const val CODE_CLEAR = -1
    }

    private var mIsResolved = false

    // No `= IntArray(4)`-style initialisers on the fields createUI/refreshUI write: both run out of the
    // base constructor (through setProperties), i.e. before any initialiser of this class.
    private val mCode = IntArray(4)
    private var mNbInputs = 0
    private var mTargetCode = 0

    private val mCodeLabels = arrayOfNulls<Image>(4)
    private var mFeedback: Image? = null
    private lateinit var mScreenLayout: Table
    private var mAtlas: TextureAtlas? = null

    override fun createView() {
        mFeedback = Image()
        mScreenLayout = Table()
        mContent.top().add(mScreenLayout).center().padBottom(20f)
        mContent.row().top().fill().center()
    }

    private fun createUI() {

        mScreenLayout.setBackground(GenericUI.getInstance().getSkin().getDrawable("dialog"))
        val atlas = mAtlas!!
        for (i in 0..3) {
            mCodeLabels[i] = Image(atlas.findRegion("digit_null"))
            mScreenLayout.add(mCodeLabels[i]).pad(10f)
        }
        val feedback = Image(atlas.findRegion(if (mIsResolved) "bubble_on" else "bubble_off"))
        mFeedback = feedback
        feedback.setTouchable(if (mIsResolved) Touchable.enabled else Touchable.disabled)
        feedback.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onInput(CODE_CLEAR)
            }
        })
        mScreenLayout.add(mFeedback).pad(10f)

        val keyboardLayout = Table()
        mContent.add(keyboardLayout).pad(10f)
        val idx = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 0, CODE_CLEAR)
        for (i in idx.indices) {
            val cell = Container<Label>()
            cell.setBackground(TextureRegionDrawable(atlas.findRegion("keyboard")))
            cell.setTouchable(Touchable.enabled)
            cell.setSize(48f, 41f)
            val currIdx = idx[i]
            val label = Label(
                "" + if (currIdx != CODE_CLEAR) currIdx else "X",
                GenericUI.getInstance().getSkin(),
                "big-font",
            )
            label.setSize(48f, 32f)
            cell.setActor(label)
            // Local val so each key's listener carries its own digit.
            val code = currIdx
            cell.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    onInput(code)
                }
            })
            keyboardLayout.add(cell)

            if ((i + 1) % 3 == 0) {
                keyboardLayout.row()
            }
        }
        refreshUI()
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val isResolved = aGameSession.get<SessionValue.BoolValue>(
            mInteractionChallenge!!.getMap()!!.mapName,
            mInteractionChallenge!!.getId(),
            KEY_IS_RESOLVED,
        )?.value
        if (isResolved != null && isResolved) {
            mIsResolved = true
            // The four digits of the target, most significant first — the Java's integer divisions.
            mCode[0] = mTargetCode / 1000
            mCode[1] = (mTargetCode - mCode[0] * 1000) / 100
            mCode[2] = (mTargetCode - mCode[0] * 1000 - mCode[1] * 100) / 10
            mCode[3] = mTargetCode - mCode[0] * 1000 - mCode[1] * 100 - mCode[2] * 10
            mNbInputs = 4
        }
        refreshUI()
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        aGameSession.put(
            mInteractionChallenge!!.getMap()!!.mapName,
            mInteractionChallenge!!.getId()!!,
            KEY_IS_RESOLVED,
            SessionValue.BoolValue(mIsResolved),
        )
        return aGameSession
    }

    override fun setProperties(aProperties: Map<String, Any?>?) {

        if (aProperties != null && aProperties.containsKey("code")) {
            // Float, not Int: PropertiesMapSerializer maps a JSON number to Float exactly as gdx did.
            mTargetCode = (aProperties["code"] as Float).toInt()
        }
        AssetsUtility.loadTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())

        mAtlas = AssetsUtility.getTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())
        createUI()
    }

    private fun refreshUI() {
        val atlas = mAtlas ?: return

        mFeedback!!.setDrawable(
            TextureRegionDrawable(atlas.findRegion(if (mIsResolved) "bubble_on" else "bubble_off")),
        )
        mFeedback!!.setTouchable(if (mIsResolved) Touchable.enabled else Touchable.disabled)

        for (i in 0..3) {
            if (i <= mNbInputs - 1) {
                mCodeLabels[i]!!.setDrawable(TextureRegionDrawable(atlas.findRegion("digit", mCode[i])))
            } else {
                mCodeLabels[i]!!.setDrawable(TextureRegionDrawable(atlas.findRegion("digit_null")))
            }
        }
    }

    private fun onInput(aCode: Int) {
        if (mIsResolved) return
        if (aCode == CODE_CLEAR) {
            mNbInputs = 0
            for (i in mCode.indices) {
                mCode[i] = -1
            }
            refreshUI()
            return
        }
        if (mNbInputs < 4) {
            mCode[mNbInputs] = aCode
            mNbInputs++
        }
        if (!checkIsCorrectCode()) {
            refreshUI()
        }
    }

    private fun checkIsCorrectCode(): Boolean = if (mNbInputs == 4) {
        val code = mCode[3] + 10 * mCode[2] + 100 * mCode[1] + 1000 * mCode[0]
        if (code == mTargetCode) {
            if (!mIsResolved) {
                mIsResolved = true
                refreshUI()
                mInteractionChallenge!!.setState("COMPLETED")
                mInteractionChallenge!!.saveInPersistence()
                challengeCompleted()
            }
            true
        } else {
            false
        }
    } else {
        false
    }
}
