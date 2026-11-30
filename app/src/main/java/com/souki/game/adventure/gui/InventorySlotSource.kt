package com.souki.game.adventure.gui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target
import com.badlogic.gdx.scenes.scene2d.utils.DragScrollListener
import com.badlogic.gdx.utils.Scaling

/**
 * Created by vincent on 24/02/2017.
 */
class InventorySlotSource(
    sourceSlot: InventorySlot,
    private val _dragAndDrop: DragAndDrop,
    private val mDragListener: DragScrollListener,
) : Source(sourceSlot) {

    private val _sourceSlot: InventorySlot = sourceSlot

    // The ghost drawn under the finger between dragStart and dragStop; null again once the drag ends.
    private var img: Image? = null

    override fun dragStart(event: InputEvent?, x: Float, y: Float, pointer: Int): Payload {
        val payload = Payload()

        val image = Image(_sourceSlot.getItemOnTop()!!.getTextureRegion())
        img = image
        image.setSize(_sourceSlot.width, _sourceSlot.height)
        image.setScaling(Scaling.fit)
        val color: Color = image.getColor()
        color.a *= 0.5f
        image.setColor(color)
        _sourceSlot.addActor(image)
        image.addCaptureListener(mDragListener)
        _sourceSlot.addListener(mDragListener)
        payload.setDragActor(image)
        _dragAndDrop.setDragActorPosition(x - image.width / 2, y - image.height / 2)

        return payload
    }

    override fun dragStop(
        event: InputEvent?,
        x: Float,
        y: Float,
        pointer: Int,
        payload: Payload?,
        target: Target?,
    ) {
        val image = img
        _sourceSlot.removeActor(image)
        img = null
    }

    fun getSourceSlot(): InventorySlot = _sourceSlot
}
