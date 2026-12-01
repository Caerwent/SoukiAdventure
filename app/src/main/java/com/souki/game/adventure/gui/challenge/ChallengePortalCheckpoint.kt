package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.InventorySlot
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.Profile

/**
 * Created by vincent on 07/04/2017.
 */
class ChallengePortalCheckpoint : ChallengeUI() {

    companion object {
        // Declared and never used in the Java either: this panel's own state lives entirely in
        // Profile.portalCheckpoints. Kept so the constant list stays reviewable; wave 9 can drop it.
        @Suppress("unused")
        private const val KEY_ACTIVATION_MAP = "ACTIVATION_MAP"
    }

    enum class PortalMap(
        val mMapName: String,
        val mEmptyStone: String,
        val mActivateStone: Item.ItemTypeID,
    ) {
        FOREST("forest1", "EmptyStone13", Item.ItemTypeID.Stone13),
        ELVES_FOREST("elves_forest4", "EmptyStone15", Item.ItemTypeID.Stone15),
        CAVES("village", "EmptyStone1", Item.ItemTypeID.Stone1),
        DESERT("desert1", "EmptyStone3", Item.ItemTypeID.Stone3),
        MOUNTAIN("mountain3", "EmptyStone12", Item.ItemTypeID.Stone12),
        MINES("mines5", "EmptyStone4", Item.ItemTypeID.Stone4),
        VILLAGE("village_tower2", "EmptyStone14", Item.ItemTypeID.Stone14),
    }

    private lateinit var mGroup: WidgetGroup
    private var mIsActivated = false
    private lateinit var mAtlas: TextureAtlas

    private var mCurrentPortal: PortalMap? = null

    private lateinit var mStoneLocationImage: Image
    private lateinit var mCompletedImage: Image

    private var mStoneTarget: ChallengeTarget? = null

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val portal = mCurrentPortal
        val checkpoints = Profile.getInstance().portalCheckpoints
        if (portal != null && !checkpoints.contains(portal.name) && mIsActivated) {
            checkpoints.add(portal.name)
            Profile.getInstance().updatePortalCheckpoints(checkpoints)
        }
        // KEY_ACTIVATION_MAP is declared but never written nor read — the Java left it that way too, so
        // this panel's own state lives entirely in Profile.portalCheckpoints.
        return aGameSession
    }

    override fun setProperties(aProperties: Map<String, Any?>?) {

        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        mCurrentPortal = PortalMap.entries.firstOrNull { it.mMapName == mapName }

        mIsActivated = mCurrentPortal != null &&
            Profile.getInstance().portalCheckpoints.contains(mCurrentPortal!!.name)

        AssetsUtility.loadTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())

        // !! : getTextureAtlasAsset can hand back null (it logs and returns null when the path never
        // loaded), and the Java dereferenced it two lines later through mAtlas.findRegion("bkg").
        mAtlas = AssetsUtility.getTextureAtlasAsset(mInteractionChallenge!!.getAtlasFilename())!!
        mCompletedImage = Image(mAtlas.findRegion("bkg"))
    }

    override fun createView() {
        mGroup = WidgetGroup()
        mContent.align(Align.center)
        mContent.top().add(mGroup).pad(20f).expand().fill().center()
    }

    override fun layoutView() {
        mCompletedImage.setScaling(Scaling.none)
        mCompletedImage.setAlign(Align.center)
        mGroup.clear()
        mGroup.addActor(mCompletedImage)
        mCompletedImage.setPosition(
            (mGroup.getWidth() - mCompletedImage.getWidth()) / 2,
            (mGroup.getHeight() - mCompletedImage.getHeight()) / 2,
        )

        mStoneLocationImage = if (mCurrentPortal == null) {
            Image(mAtlas.findRegion("EmptyStone"))
        } else {
            Image(mAtlas.findRegion(mCurrentPortal!!.mEmptyStone))
        }
        mStoneLocationImage.setScaling(Scaling.none)
        mStoneLocationImage.setAlign(Align.center)
        mGroup.addActor(mStoneLocationImage)
        mStoneLocationImage.setPosition(
            (mGroup.getWidth() - mStoneLocationImage.getWidth()) / 2,
            (mGroup.getHeight() - mStoneLocationImage.getHeight()) / 2,
        )

        if (mIsActivated) {
            val stone = ItemFactory.getInstance().getInventoryItem(mCurrentPortal!!.mActivateStone)
            setCurrentStone(stone)
        }

        setOtherStones()
    }

    private fun setCurrentStone(stone: Item?) {
        if (stone != null) {
            val stoneImage = Image(stone.textureRegion)
            stoneImage.setScaling(Scaling.none)
            stoneImage.setAlign(Align.center)
            mGroup.addActor(stoneImage)
            stoneImage.setPosition(
                (mGroup.getWidth() - stoneImage.getWidth()) / 2,
                (mGroup.getHeight() - stoneImage.getHeight()) / 2,
            )
        }
    }

    private fun setOtherStones() {
        val activatedPortalNames = Profile.getInstance().portalCheckpoints

        val PI3 = Math.PI / 3
        val PI6 = Math.PI / 6
        val dist = Math.max(
            mCompletedImage.getWidth().toDouble() / 2,
            mCompletedImage.getHeight().toDouble() / 2,
        ) + 20
        val offsetX = mGroup.getWidth() / 2.0
        val offsetY = mGroup.getHeight() / 2.0

        for (i in activatedPortalNames.indices) {
            val x = dist * Math.cos(PI3 * i + PI6)
            val y = dist * Math.sin(PI3 * i + PI6)
            // valueOf throws on an unknown name rather than answering null, so the Java's
            // `portal == null` test could never fire; the current-portal test is the live one.
            val portal = PortalMap.valueOf(activatedPortalNames[i])
            if (portal === mCurrentPortal) continue
            // The Java also fetched the stone here and tested it for null before `continue`. Dropped:
            // ItemFactory.getInventoryItem is a non-null Kotlin fun since wave 3, so that branch was
            // already unreachable, and the stone itself is never drawn from this loop (the symbol region
            // from this panel's own atlas is).
            val stoneImage = Image(mAtlas.findRegion("Symbol" + portal.mActivateStone.name))
            stoneImage.setScaling(Scaling.none)
            stoneImage.setAlign(Align.center)
            stoneImage.setName(portal.name)
            mGroup.addActor(stoneImage)
            stoneImage.setPosition(
                (offsetX + x).toInt() - stoneImage.getWidth() / 2,
                (offsetY + y).toInt() - stoneImage.getHeight() / 2,
            )
            stoneImage.setTouchable(Touchable.enabled)
            stoneImage.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    teleport(event!!.getTarget().getName()!!)
                }
            })
        }
    }

    override fun createDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        mStoneTarget = ChallengeTarget(mCompletedImage, this)
        aDragAndDrop!!.addTarget(mStoneTarget)
    }

    override fun removeDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        aDragAndDrop!!.removeTarget(mStoneTarget)
    }

    override fun onItemDrop(aSourceSlot: InventorySlot?) {
        val portal = mCurrentPortal
        if (portal != null && aSourceSlot != null && aSourceSlot.doesAcceptItemUseType(portal.mActivateStone)) {

            mIsActivated = true
            saveInPersistence()
            val stone = aSourceSlot.getItemOnTop()
            EventDispatcher.getInstance().onItemLost(stone)
            setCurrentStone(stone)
            challengeCompleted()
        }
    }

    private fun teleport(aPortalName: String) {
        // valueOf again: an unknown name throws instead of returning null, so the Java's null test was
        // dead code and is not reproduced as a guard.
        val portal = PortalMap.valueOf(aPortalName)
        val portalInfo = MapTownPortalInfo()
        portalInfo.originMap = mInteractionChallenge!!.getMap()!!.mapName
        portalInfo.isCheckpoint = true

        EventDispatcher.getInstance().onNewMapRequested(portal.mMapName, portalInfo)
    }
}
