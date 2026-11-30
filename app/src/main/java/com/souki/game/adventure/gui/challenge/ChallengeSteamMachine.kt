package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.AnimatedImage
import com.souki.game.adventure.gui.InventorySlot
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 07/04/2017.
 */
class ChallengeSteamMachine : ChallengeUI() {

    companion object {
        private const val KEY_HAS_GEAR = "has_gear"
        private const val KEY_HAS_COAL = "has_coal"
        private const val KEY_IS_RESOLVED = "is_resolved"
    }

    // lateinit and not `TextureAtlas? = null` for every field written by createView: that method is
    // called from the base constructor, i.e. before the initialisers of this class run, so an `= null`
    // here would erase the atlas it just loaded (the wave 6c note on InteractionChest/Challenge).
    private lateinit var mAtlas: TextureAtlas
    private lateinit var mImage: AnimatedImage
    private var mDropTarget: ChallengeTarget? = null
    private lateinit var mGroup: Table
    private lateinit var mHelpTable: Table

    private var mHasGear = false
    private var mHasCoal = false
    private var mIsResolved = false

    // No explicit constructor: ChallengeUI.createInstance reaches this class through
    // getDeclaredConstructor().newInstance(), so the implicit no-arg one has to stay.

    override fun createView() {
        mAtlas = TextureAtlas("data/interactions/challenge_steam_machine.atlas")
        mGroup = Table()
        mImage = AnimatedImage()

        mHelpTable = Table()
        mContent.top().add(mHelpTable)
        mContent.row()
        val gearImg = Image(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.Gear).getTextureRegion())
        gearImg.setScaling(Scaling.none)
        mHelpTable.add(gearImg)

        val helpPlus = Label("+", GenericUI.getInstance().getSkin(), "big-font")
        helpPlus.setAlignment(Align.center)
        mHelpTable.add(helpPlus)

        val coalImg = Image(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.Coal).getTextureRegion())
        coalImg.setScaling(Scaling.none)
        mHelpTable.add(coalImg)

        mContent.align(Align.center)
        mContent.top().add(mGroup).pad(10f).expand().fill().center()
        mGroup.center().add(mImage).center()
        mImage.setScaling(Scaling.fit)
        mImage.setAlign(Align.center)
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()

        // `?: mHasGear` keeps the Java shape: a missing flag leaves the field at whatever it was, which
        // for these three is the false they were initialised to.
        mHasGear = sessionValue(aGameSession, mapName, entityId, KEY_HAS_GEAR) ?: mHasGear
        mHasCoal = sessionValue(aGameSession, mapName, entityId, KEY_HAS_COAL) ?: mHasCoal
        mIsResolved = sessionValue(aGameSession, mapName, entityId, KEY_IS_RESOLVED) ?: mIsResolved

        updateUI()
    }

    private fun sessionValue(
        aGameSession: GameSession,
        aMapName: String,
        aEntityId: String?,
        aKey: String,
    ): Boolean? = aGameSession.get<SessionValue.BoolValue>(aMapName, aEntityId, aKey)?.value

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val mapName = mInteractionChallenge!!.getMap()!!.mapName
        val entityId = mInteractionChallenge!!.getId()!!
        aGameSession.put(mapName, entityId, KEY_HAS_GEAR, SessionValue.BoolValue(mHasGear))
        aGameSession.put(mapName, entityId, KEY_HAS_COAL, SessionValue.BoolValue(mHasCoal))
        aGameSession.put(mapName, entityId, KEY_IS_RESOLVED, SessionValue.BoolValue(mIsResolved))
        return aGameSession
    }

    override fun createDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        mDropTarget = ChallengeTarget(mImage, this)
        aDragAndDrop!!.addTarget(mDropTarget)
    }

    override fun removeDragAndDropTarget(aDragAndDrop: DragAndDrop?) {
        aDragAndDrop!!.removeTarget(mDropTarget)
    }

    override fun onItemDrop(aSourceSlot: InventorySlot?) {
        // !! at each use site rather than a non-null local: the Java short-circuits on mHasGear/mHasCoal,
        // so a null slot was only dereferenced on the branches that still needed it.
        if (!mHasGear && aSourceSlot!!.doesAcceptItemUseType(Item.ItemTypeID.Gear)) {
            mHasGear = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else if (!mHasCoal && aSourceSlot!!.doesAcceptItemUseType(Item.ItemTypeID.Coal)) {
            mHasCoal = true
            EventDispatcher.getInstance().onItemLost(aSourceSlot.getItemOnTop())
        } else {
            return
        }
        checkIsResolved()
        updateUI()
        mInteractionChallenge!!.saveInPersistence()
    }

    private fun checkIsResolved() {
        mIsResolved = mHasCoal && mHasGear
        if (mIsResolved) {
            challengeCompleted()
        }
    }

    private fun updateUI() {
        val challenge = mInteractionChallenge!!
        when {
            mIsResolved -> {
                mImage.setState(challenge.getState("COMPLETED_BIG"))
                challenge.setState("COMPLETED")
            }

            mHasGear && !mHasCoal -> {
                mImage.setState(challenge.getState("HAS_GEAR_ONLY_BIG"))
                challenge.setState("HAS_GEAR_ONLY")
            }

            !mHasGear && mHasCoal -> {
                mImage.setState(challenge.getState("HAS_FIRE_ONLY_BIG"))
                challenge.setState("HAS_FIRE_ONLY")
            }

            else -> {
                mImage.setState(challenge.getState("IDLE_BIG"))
                challenge.setState("IDLE")
            }
        }
    }
}
