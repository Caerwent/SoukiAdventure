package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.AssetsUtility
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
class ChallengeLaser : ChallengeUI() {

    companion object {
        private const val KEY_IS_RESOLVED = "IS_RESOLVED"

        private const val KEY_HAS_POTION = "HAS_POTION"
        private const val KEY_HAS_TORCH = "HAS_TORCH"
        private const val KEY_HAS_CRYSTAL = "HAS_CRYSTAL"
    }

    enum class LASER_COLOR(colorCode: String, val mPotionType: Item.ItemTypeID, val mLaserRegion: String) {
        BLUE("0000FF", Item.ItemTypeID.VialBlue, "laser_blue"),
        RED("FF0000", Item.ItemTypeID.VialRed, "laser_red"),
        GREEN(
            "00FF00",
            if (ChallengeMachine.IS_ADDITIVE) Item.ItemTypeID.VialGreen else Item.ItemTypeID.PotionGreenSmall,
            "laser_green",
        ),
        PURPLE("d91aea", Item.ItemTypeID.PotionVioletLarge, "laser_purple"),
        TEAL("8bdcf7", Item.ItemTypeID.PotionTealBig, "laser_teal"),
        WHITE("FFFFFF", Item.ItemTypeID.PotionSilver, "laser_white"),
        YELLOW(
            "f6ee16",
            if (ChallengeMachine.IS_ADDITIVE) Item.ItemTypeID.PotionYellowLarge else Item.ItemTypeID.VialYellow,
            "laser_yellow",
        ),
        ORANGE("ff9600", Item.ItemTypeID.PotionOrangeLarge, "laser_orange");

        // Public: Interaction.kt resolves a colour name coming from the interaction properties with
        // LASER_COLOR.valueOf(name).mColor to light the challenge up, so this is a cross-package read.
        val mColor: Color = Color.valueOf(colorCode)
    }

    private var mIsResolved = false
    private var mhasPotion = false
    private var mHasTorch = false
    private var mHasCrystal = false
    private var mColor: LASER_COLOR? = null
    private var mDropTarget: ChallengeTarget? = null
    private lateinit var mGroup: WidgetGroup

    private lateinit var mMirrorImage: Image
    private lateinit var mCrystalImage: Image
    private lateinit var mPotionImage: Image
    private lateinit var mTorchImage: Image
    private lateinit var mPreLaserImage: Image
    private lateinit var mLaserImage: Image
    private lateinit var mHelpTable: Table
    private var mAtlas: TextureAtlas? = null

    override fun createView() {
        mHelpTable = Table()
        mContent.top().add(mHelpTable)
        mContent.row()
        val torch = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.TorchFire).getTextureRegion(),
        )
        torch.setScaling(Scaling.none)
        mHelpTable.add(torch)

        var helpPlus = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus.setAlignment(Align.center)
        mHelpTable.add(helpPlus)

        val crystal = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.CrystalAnimBlue).getTextureRegion(),
        )
        crystal.setScaling(Scaling.none)
        mHelpTable.add(crystal)

        helpPlus = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus.setAlignment(Align.center)
        mHelpTable.add(helpPlus)

        mContent.align(Align.top)
        mGroup = WidgetGroup()
        mContent.top().add(mGroup).padTop(10f).padBottom(10f).expand().fill().center()
    }

    private fun createUI() {
        val atlas = mAtlas!!

        var backImage = Image(atlas.findRegion("laser_bkg"))
        backImage.setSize(128f, 128f)
        backImage.setPosition(0f, 128f)
        mGroup.addActor(backImage)
        backImage = Image(atlas.findRegion("laser_bkg"))
        backImage.setSize(128f, 128f)
        backImage.setPosition(128f, 128f)
        mGroup.addActor(backImage)

        mMirrorImage = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.Mirror).getTextureRegion(),
        )
        mMirrorImage.setScaling(Scaling.none)
        mMirrorImage.setPosition(10f, 48 + 128f)
        mGroup.addActor(mMirrorImage)

        mTorchImage = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.TorchFire).getTextureRegion(),
        )
        mTorchImage.setScaling(Scaling.none)
        mTorchImage.setVisible(false)
        mTorchImage.setPosition(42f, 48 + 128f)
        mGroup.addActor(mTorchImage)

        mCrystalImage = Image(
            ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.CrystalAnimBlue).getTextureRegion(),
        )
        mCrystalImage.setScaling(Scaling.none)
        mCrystalImage.setVisible(false)
        mCrystalImage.setPosition(74f, 48 + 128f)
        mGroup.addActor(mCrystalImage)

        Gdx.app.error("DEBUG", "mPotionType: " + mColor!!.mPotionType)
        val potion = Image(
            ItemFactory.getInstance().getInventoryItem(mColor!!.mPotionType).getTextureRegion(),
        )
        potion.setScaling(Scaling.none)
        mHelpTable.add(potion)

        mPreLaserImage = Image(atlas.findRegion(LASER_COLOR.WHITE.mLaserRegion))
        mPreLaserImage.setScaling(Scaling.none)
        mPreLaserImage.setVisible(false)
        mPreLaserImage.setPosition(110f, 48 + 128f)
        mGroup.addActor(mPreLaserImage)

        mPotionImage = Image(
            ItemFactory.getInstance().getInventoryItem(mColor!!.mPotionType).getTextureRegion(),
        )
        mPotionImage.setScaling(Scaling.none)
        mPotionImage.setVisible(false)
        mPotionImage.setPosition(174f, 48 + 128f)
        mGroup.addActor(mPotionImage)

        mLaserImage = Image(atlas.findRegion(mColor!!.mLaserRegion))
        mLaserImage.setScaling(Scaling.none)
        mLaserImage.setVisible(false)
        mLaserImage.setPosition(206f, 48 + 128f)
        mGroup.addActor(mLaserImage)

        refreshUI()
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()

        if (aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_IS_RESOLVED)?.value == true) {
            mIsResolved = true
        }
        if (aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_POTION)?.value == true) {
            mhasPotion = true
        }
        if (aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_TORCH)?.value == true) {
            mHasTorch = true
        }
        if (aGameSession.get<SessionValue.BoolValue>(mapName, entityId, KEY_HAS_CRYSTAL)?.value == true) {
            mHasCrystal = true
        }
        refreshUI()
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()!!
        aGameSession.put(mapName, entityId, KEY_IS_RESOLVED, SessionValue.BoolValue(mIsResolved))
        aGameSession.put(mapName, entityId, KEY_HAS_TORCH, SessionValue.BoolValue(mHasTorch))
        aGameSession.put(mapName, entityId, KEY_HAS_CRYSTAL, SessionValue.BoolValue(mHasCrystal))
        aGameSession.put(mapName, entityId, KEY_HAS_POTION, SessionValue.BoolValue(mhasPotion))
        return aGameSession
    }

    override fun setProperties(aProperties: Map<String, Any?>?) {

        if (aProperties != null && aProperties.containsKey("color")) {
            try {
                mColor = LASER_COLOR.valueOf(aProperties["color"] as String)
            } catch (e: Exception) {
                // Empty in the Java too: an unknown colour name leaves mColor null, and createUI below
                // dereferences it. Reproduced, not "fixed".
            }
        }
        AssetsUtility.loadTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())

        mAtlas = AssetsUtility.getTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())
        createUI()
    }

    private fun refreshUI() {
        if (mAtlas == null) return
        mCrystalImage.setVisible(mHasCrystal)
        mTorchImage.setVisible(mHasTorch)
        mPotionImage.setVisible(mhasPotion)
        mPreLaserImage.setVisible(mHasCrystal && mHasTorch)
        mLaserImage.setVisible(mHasCrystal && mHasTorch && mhasPotion)
    }

    override fun createDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        mDropTarget = ChallengeTarget(mGroup, this)
        aDragAndDrop!!.addTarget(mDropTarget)
    }

    override fun removeDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        aDragAndDrop!!.removeTarget(mDropTarget)
    }

    override fun onItemDrop(aSourceSlot: InventorySlot?) {
        if (!mHasTorch && aSourceSlot!!.doesAcceptItemUseType(Item.ItemTypeID.TorchFire)) {
            mHasTorch = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (!mHasCrystal && aSourceSlot!!.doesAcceptItemUseType(Item.ItemTypeID.CrystalAnimBlue)) {
            mHasCrystal = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (!mhasPotion && aSourceSlot!!.doesAcceptItemUseType(mColor!!.mPotionType)) {
            mhasPotion = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else {
            return
        }
        checkIsResolved()
        refreshUI()
        mInteractionChallenge!!.saveInPersistence()
    }

    private fun checkIsResolved() {
        mIsResolved = mHasCrystal && mHasTorch && mhasPotion
        if (mIsResolved) {
            mInteractionChallenge!!.setState("COMPLETED")
            challengeCompleted()
        }
    }
}
