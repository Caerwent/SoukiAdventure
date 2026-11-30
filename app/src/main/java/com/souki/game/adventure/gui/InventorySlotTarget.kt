package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.items.Item.HELP_PAGE_ITEM
import com.souki.game.adventure.persistence.Profile

/**
 * Created by vincent on 24/02/2017.
 */
class InventorySlotTarget(actor: InventorySlot) : Target(actor) {

    private val _targetSlot: InventorySlot = actor

    override fun drag(source: Source?, payload: Payload?, x: Float, y: Float, pointer: Int): Boolean {
        _targetSlot.setDragOver(true)
        return true
    }

    override fun reset(source: Source?, payload: Payload?) {
        _targetSlot.setDragOver(false)
    }

    override fun drop(source: Source?, payload: Payload?, x: Float, y: Float, pointer: Int) {
        val sourceSlot = (source as InventorySlotSource).getSourceSlot()

        if (sourceSlot === _targetSlot) {
            return
        }

        // First, does the target accept the source item type?
        val sourceItem = sourceSlot.getItemOnTop()
        val targetItem = _targetSlot.getItemOnTop()
        if (sourceItem == null || targetItem == null) return

        val sourceType = sourceItem.getItemTypeID()
        val targetType = targetItem.getItemTypeID()

        when {
            // A scroll dropped on the book is read: it joins the help pages and disappears.
            sourceType.name.startsWith(HELP_PAGE_ITEM) && targetType == Item.ItemTypeID.Book ->
                consumeScroll(sourceItem)

            targetType.name.startsWith(HELP_PAGE_ITEM) && sourceType == Item.ItemTypeID.Book ->
                consumeScroll(targetItem)

            else -> {
                val combinaison = ItemFactory.getInstance().getItemCombinaison(sourceType, targetType)
                val resultItems = combinaison?.resultItems
                if (combinaison != null && resultItems != null) {
                    for (itemId in resultItems) {
                        EventDispatcher.getInstance().onItemFound(ItemFactory.getInstance().getInventoryItem(itemId))
                    }
                    EventDispatcher.getInstance().onItemLost(sourceItem)
                    EventDispatcher.getInstance().onItemLost(targetItem)
                }
            }
        }
    }

    // The two branches of the Java were identical apart from which of the two items was eaten.
    private fun consumeScroll(scroll: Item) {
        val scrolls = Profile.getInstance().foundScrolls
        scrolls.add(scroll.getItemTypeID()!!.name)
        Profile.getInstance().updateFoundScrolls(scrolls)
        EventDispatcher.getInstance().onItemLost(scroll)
        EventDispatcher.getInstance().onNewHelpPage()
    }
}
