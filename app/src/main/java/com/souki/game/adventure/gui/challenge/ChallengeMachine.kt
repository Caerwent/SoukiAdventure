package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.InventorySlot
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 07/04/2017.
 */
class ChallengeMachine : ChallengeUI() {

    companion object {
        private const val LIQUID_FULL_X = 38f
        private const val LIQUID_FULL_Y = -116f
        private const val LIQUID_RESULT_NONE = 0
        private const val LIQUID_RESULT_BLUE = 1
        private const val LIQUID_RESULT_RED = 2
        private const val LIQUID_RESULT_YELLOW_OR_GREEN = 3
        private const val LIQUID_RESULT_BLUE_RED = 4
        private const val LIQUID_RESULT_BLUE_YELLOW_OR_GREEN = 5
        private const val LIQUID_RESULT_RED_YELLOW_OR_GREEN = 6
        private const val LIQUID_RESULT_BLUE_RED_YELLOW_OR_GREEN = 7

        private const val KEY_HAS_BLUE = "has_blue"
        private const val KEY_HAS_RED = "has_red"
        private const val KEY_HAS_YELLOW_OR_GREEN = "has_yellow_or_green"
        private const val KEY_MIX_RESULT = "mix_result"
        private const val KEY_HAS_ACTIVATOR = "has_activator"

        // The one switch that decides whether the machine mixes lights (additive: blue+green+cyan) or
        // pigments (yellow/orange). Read by ChallengeLaser too, hence not private.
        const val IS_ADDITIVE = false
    }

    private var mAtlas: TextureAtlas? = null
    private lateinit var mBackground: Image
    private lateinit var mBlue: Image
    private lateinit var mBubbleBlue: Image
    private lateinit var mRed: Image
    private lateinit var mBubbleRed: Image
    private lateinit var mYellowOrGreen: Image
    private lateinit var mBubbleYellowOrGreen: Image
    private lateinit var mMixImg: Image
    private lateinit var mActivatorOn: Image
    private lateinit var mActivatorOff: Image
    private lateinit var mPipe: Image
    private var mBackgroundTarget: ChallengeTarget? = null
    private lateinit var mGroup: Group
    private lateinit var mHelpTable: Table

    private var mHasBlue = false
    private var mHasRed = false
    private var mHasYellowOrGreen = false
    private var mMixResult = LIQUID_RESULT_NONE
    private var mHasActivator = false
    private var mIsActivated = false

    override fun createView() {
        mAtlas = TextureAtlas("data/challenges/the_machine.atlas")
        val atlas = mAtlas!!
        mGroup = Group()
        mBackground = Image(atlas.findRegion("theMachine_bkg"))
        mBlue = Image(atlas.findRegion("theMachine_liquid_blue"))
        mBlue.setScaling(Scaling.none)
        mBlue.setVisible(false)
        mBubbleBlue = Image(atlas.findRegion("theMachine_bubble_on"))
        mBubbleBlue.setScaling(Scaling.none)
        mBubbleBlue.setVisible(false)
        mRed = Image(atlas.findRegion("theMachine_liquid_red"))
        mRed.setScaling(Scaling.none)
        mRed.setVisible(false)
        mBubbleRed = Image(atlas.findRegion("theMachine_bubble_on"))
        mBubbleRed.setScaling(Scaling.none)
        mBubbleRed.setVisible(false)
        mYellowOrGreen = Image(
            if (IS_ADDITIVE) atlas.findRegion("theMachine_liquid_green")
            else atlas.findRegion("theMachine_liquid_yellow"),
        )
        mYellowOrGreen.setScaling(Scaling.none)
        mYellowOrGreen.setVisible(false)
        mBubbleYellowOrGreen = Image(atlas.findRegion("theMachine_bubble_on"))
        mBubbleYellowOrGreen.setScaling(Scaling.none)
        mBubbleYellowOrGreen.setVisible(false)
        mPipe = Image(atlas.findRegion("theMachine_pipe"))
        mPipe.setScaling(Scaling.none)
        mPipe.setVisible(true)
        mPipe.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onPipe()
            }
        })

        mActivatorOn = Image(atlas.findRegion("theMachine_liquid_activator_on"))
        mActivatorOn.setScaling(Scaling.none)
        mActivatorOn.setVisible(false)
        mActivatorOn.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onActivate(false)
            }
        })

        mActivatorOff = Image(atlas.findRegion("theMachine_liquid_activator_off"))
        mActivatorOff.setScaling(Scaling.none)
        mActivatorOff.setVisible(false)
        mActivatorOff.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onActivate(true)
            }
        })

        mHelpTable = Table()
        mContent.top().add(mHelpTable).expandX().padBottom(20f)
        mContent.row().top().fill().center()
        val helpVialBlue = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialBlue).textureRegion,
        )
        helpVialBlue.setScaling(Scaling.none)
        mHelpTable.add(helpVialBlue)

        val helpPlus = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus.setAlignment(Align.center)
        mHelpTable.add(helpPlus)

        val helpVialGreen = Image(
            if (IS_ADDITIVE) {
                ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialGreen).textureRegion
            } else {
                ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialYellow).textureRegion
            },
        )
        helpVialGreen.setScaling(Scaling.none)
        mHelpTable.add(helpVialGreen)

        val helpPlus2 = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus2.setAlignment(Align.center)
        mHelpTable.add(helpPlus2)

        val helpVialRed = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialRed).textureRegion,
        )
        helpVialRed.setScaling(Scaling.none)
        mHelpTable.add(helpVialRed)

        val helpPlus3 = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus3.setAlignment(Align.center)
        mHelpTable.add(helpPlus3)

        val helpActivator = Image(atlas.findRegion("theMachine_liquid_activator_on"))
        helpActivator.setScaling(Scaling.none)
        mHelpTable.add(helpActivator)

        val helpPlus4 = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus4.setAlignment(Align.center)
        mHelpTable.add(helpPlus4)

        val helpPipe = Image(atlas.findRegion("theMachine_pipe"))
        helpPipe.setScaling(Scaling.none)
        mHelpTable.add(helpPipe)

        mContent.add(mGroup)
        mGroup.addActor(mBackground)
        mBackground.setPosition(0f, -mBackground.getHeight())
        mGroup.addActor(mBlue)
        mGroup.addActor(mBubbleBlue)
        mBlue.setPosition(153f, -137f)
        mBubbleBlue.setPosition(152f, -56f)
        mGroup.addActor(mYellowOrGreen)
        mGroup.addActor(mBubbleYellowOrGreen)
        mYellowOrGreen.setPosition(182f, -137f)
        mBubbleYellowOrGreen.setPosition(182f, -56f)
        mGroup.addActor(mRed)
        mGroup.addActor(mBubbleRed)
        mRed.setPosition(208f, -137f)
        mBubbleRed.setPosition(210f, -56f)

        mMixImg = Image()
        mMixImg.setScaling(Scaling.none)
        mMixImg.setVisible(false)
        mGroup.addActor(mMixImg)
        mMixImg.setPosition(LIQUID_FULL_X, LIQUID_FULL_Y)

        // The Java used mActivatorOn's width in both of these, including on the mActivatorOff line.
        // Reproduced literally — it is what places the lever on screen today.
        mGroup.addActor(mActivatorOn)
        mActivatorOn.setPosition(36 - mActivatorOn.getWidth(), -129 - mActivatorOn.getHeight() / 2 - 3)
        mGroup.addActor(mActivatorOff)
        mActivatorOff.setPosition(36 - mActivatorOn.getWidth(), -129 - mActivatorOff.getHeight() / 2 + 3)

        mGroup.addActor(mPipe)
        mPipe.setPosition(36 - mPipe.getWidth(), -129 - 44 - mPipe.getHeight() / 2)
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()

        // `?.let { mHasBlue = it.value ?: false }`: the Java tested the boxed Boolean for null and then
        // unboxed it (`hasBlue.booleanValue()`), so a leaf stored as null threw NPE there. The `?: false`
        // is the minimum that keeps this compiling now that BoolValue.value is nullable; it reads the same
        // as the field's own default, which is what the Java would have fallen back to had it not crashed.
        aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_BLUE)?.let {
            mHasBlue = it.value ?: false
        }
        aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_YELLOW_OR_GREEN)?.let {
            mHasYellowOrGreen = it.value ?: false
        }
        aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_RED)?.let {
            mHasRed = it.value ?: false
        }
        // IntValue, where the Java read an Integer out of the Any map: same int, no cast to get wrong.
        aGameSession.get<SessionValue.IntValue>(mapName, entityId, KEY_MIX_RESULT)?.let {
            mMixResult = it.value ?: LIQUID_RESULT_NONE
        }
        aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_ACTIVATOR)?.let {
            mHasActivator = it.value ?: false
        }
        updateUI()
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()!!
        aGameSession.put(mapName, entityId, KEY_HAS_BLUE, SessionValue.BoolValue(mHasBlue))
        aGameSession.put(mapName, entityId, KEY_HAS_RED, SessionValue.BoolValue(mHasRed))
        aGameSession.put(
            mapName,
            entityId,
            KEY_HAS_YELLOW_OR_GREEN,
            SessionValue.BoolValue(mHasYellowOrGreen),
        )
        aGameSession.put(mapName, entityId, KEY_MIX_RESULT, SessionValue.IntValue(mMixResult))
        aGameSession.put(mapName, entityId, KEY_HAS_ACTIVATOR, SessionValue.BoolValue(mHasActivator))
        return aGameSession
    }

    override fun createDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        mBackgroundTarget = ChallengeTarget(mBackground, this)
        aDragAndDrop!!.addTarget(mBackgroundTarget)
    }

    override fun removeDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        aDragAndDrop!!.removeTarget(mBackgroundTarget)
    }

    override fun onItemDrop(aSourceSlot: InventorySlot?) {
        if (aSourceSlot!!.doesAcceptItemUseType(Item.ItemTypeID.VialBlue) && !mHasBlue) {
            mHasBlue = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (
            (if (IS_ADDITIVE) aSourceSlot.doesAcceptItemUseType(Item.ItemTypeID.VialGreen)
                else aSourceSlot.doesAcceptItemUseType(Item.ItemTypeID.VialYellow)) &&
            !mHasYellowOrGreen
        ) {
            mHasYellowOrGreen = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (aSourceSlot.doesAcceptItemUseType(Item.ItemTypeID.VialRed) && !mHasRed) {
            mHasRed = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (aSourceSlot.doesAcceptItemUseType(Item.ItemTypeID.MachineActivator) && !mHasActivator) {
            mHasActivator = true
            mIsActivated = false
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        }
        mInteractionChallenge!!.saveInPersistence()
        updateUI()
    }

    private fun onActivate(isActivated: Boolean) {
        mIsActivated = isActivated
        if (isActivated) {
            mMixResult = when {
                mHasBlue && !mHasYellowOrGreen && !mHasRed -> LIQUID_RESULT_BLUE
                mHasYellowOrGreen && !mHasBlue && !mHasRed -> LIQUID_RESULT_YELLOW_OR_GREEN
                mHasRed && !mHasYellowOrGreen && !mHasBlue -> LIQUID_RESULT_RED
                mHasRed && mHasYellowOrGreen && !mHasBlue -> LIQUID_RESULT_RED_YELLOW_OR_GREEN
                !mHasRed && mHasYellowOrGreen && mHasBlue -> LIQUID_RESULT_BLUE_YELLOW_OR_GREEN
                mHasRed && !mHasYellowOrGreen && mHasBlue -> LIQUID_RESULT_BLUE_RED
                mHasRed && mHasYellowOrGreen && mHasBlue -> LIQUID_RESULT_BLUE_RED_YELLOW_OR_GREEN
                else -> LIQUID_RESULT_NONE
            }
            mHasBlue = false
            mHasRed = false
            mHasYellowOrGreen = false
        }
        mInteractionChallenge!!.saveInPersistence()
        updateUI()
    }

    private fun onPipe() {
        var hasChanged = false
        when (mMixResult) {
            LIQUID_RESULT_BLUE -> {
                hasChanged = true
                EventDispatcher.getInstance()
                    .onItemFound(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialBlue))
            }

            LIQUID_RESULT_YELLOW_OR_GREEN -> {
                hasChanged = true
                EventDispatcher.getInstance().onItemFound(
                    ItemFactory.getInstance().getInventoryItem(
                        if (IS_ADDITIVE) Item.ItemTypeID.VialGreen else Item.ItemTypeID.VialYellow,
                    ),
                )
            }

            LIQUID_RESULT_RED -> {
                hasChanged = true
                EventDispatcher.getInstance()
                    .onItemFound(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.VialRed))
            }

            // The Java had these two the other way round: RED_YELLOW read PotionYellowLarge under
            // IS_ADDITIVE and BLUE_YELLOW read PotionTealBig. Kept exactly as written.
            LIQUID_RESULT_RED_YELLOW_OR_GREEN -> {
                hasChanged = true
                EventDispatcher.getInstance().onItemFound(
                    ItemFactory.getInstance().getInventoryItem(
                        if (IS_ADDITIVE) Item.ItemTypeID.PotionYellowLarge
                        else Item.ItemTypeID.PotionOrangeLarge,
                    ),
                )
            }

            LIQUID_RESULT_BLUE_YELLOW_OR_GREEN -> {
                hasChanged = true
                EventDispatcher.getInstance().onItemFound(
                    ItemFactory.getInstance().getInventoryItem(
                        if (IS_ADDITIVE) Item.ItemTypeID.PotionTealBig
                        else Item.ItemTypeID.PotionGreenSmall,
                    ),
                )
            }

            LIQUID_RESULT_BLUE_RED -> {
                hasChanged = true
                EventDispatcher.getInstance()
                    .onItemFound(
                        ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.PotionVioletLarge),
                    )
            }

            LIQUID_RESULT_BLUE_RED_YELLOW_OR_GREEN -> {
                hasChanged = true
                EventDispatcher.getInstance()
                    .onItemFound(
                        ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.PotionSilver),
                    )
            }
        }

        if (hasChanged) {
            mIsActivated = false
            mMixResult = LIQUID_RESULT_NONE
            mInteractionChallenge!!.saveInPersistence()
            updateUI()
        }
    }

    private fun updateUI() {
        val atlas = mAtlas!!
        mBlue.setVisible(mHasBlue)
        mBubbleBlue.setVisible(mHasBlue)
        mRed.setVisible(mHasRed)
        mBubbleRed.setVisible(mHasRed)
        mYellowOrGreen.setVisible(mHasYellowOrGreen)
        mBubbleYellowOrGreen.setVisible(mHasYellowOrGreen)

        if (mHasActivator) {
            mActivatorOff.setVisible(!mIsActivated)
            mActivatorOn.setVisible(mIsActivated)
        } else {
            mActivatorOff.setVisible(false)
            mActivatorOn.setVisible(false)
        }

        when (mMixResult) {
            LIQUID_RESULT_BLUE ->
                mMixImg.setDrawable(TextureRegionDrawable(atlas.findRegion("theMachine_liquid_few_blue")))

            LIQUID_RESULT_YELLOW_OR_GREEN ->
                mMixImg.setDrawable(
                    TextureRegionDrawable(
                        if (IS_ADDITIVE) atlas.findRegion("theMachine_liquid_few_green")
                        else atlas.findRegion("theMachine_liquid_few_yellow"),
                    ),
                )

            LIQUID_RESULT_RED ->
                mMixImg.setDrawable(TextureRegionDrawable(atlas.findRegion("theMachine_liquid_few_red")))

            LIQUID_RESULT_RED_YELLOW_OR_GREEN ->
                mMixImg.setDrawable(
                    TextureRegionDrawable(
                        if (IS_ADDITIVE) atlas.findRegion("theMachine_liquid_demi_green_red")
                        else atlas.findRegion("theMachine_liquid_demi_yellow_red"),
                    ),
                )

            LIQUID_RESULT_BLUE_YELLOW_OR_GREEN ->
                mMixImg.setDrawable(
                    TextureRegionDrawable(
                        if (IS_ADDITIVE) atlas.findRegion("theMachine_liquid_demi_blue_green")
                        else atlas.findRegion("theMachine_liquid_demi_blue_yellow"),
                    ),
                )

            LIQUID_RESULT_BLUE_RED ->
                mMixImg.setDrawable(
                    TextureRegionDrawable(atlas.findRegion("theMachine_liquid_demi_blue_red")),
                )

            LIQUID_RESULT_BLUE_RED_YELLOW_OR_GREEN ->
                mMixImg.setDrawable(TextureRegionDrawable(atlas.findRegion("theMachine_liquid_mixed_full")))
        }
        mMixImg.setScaling(Scaling.none)
        mMixImg.setSize(mMixImg.getPrefWidth(), mMixImg.getPrefHeight())
        mMixImg.setVisible(mMixResult != LIQUID_RESULT_NONE)

        mMixImg.setPosition(LIQUID_FULL_X, LIQUID_FULL_Y)
    }
}
