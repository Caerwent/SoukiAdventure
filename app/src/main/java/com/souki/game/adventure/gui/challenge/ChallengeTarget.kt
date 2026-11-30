package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target
import com.souki.game.adventure.gui.InventorySlotSource

/**
 * Created by vincent on 24/02/2017.
 */
class ChallengeTarget(targetActor: Actor, private val mChallengeUI: ChallengeUI) : Target(targetActor) {

    override fun drag(source: Source?, payload: Payload?, x: Float, y: Float, pointer: Int): Boolean = true

    override fun reset(source: Source?, payload: Payload?) = Unit

    override fun drop(source: Source?, payload: Payload?, x: Float, y: Float, pointer: Int) {
        mChallengeUI.onItemDrop((source as InventorySlotSource).getSourceSlot())
    }
}
