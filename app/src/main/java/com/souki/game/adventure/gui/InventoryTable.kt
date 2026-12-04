package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.scenes.scene2d.utils.DragScrollListener
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.ArrayMap
import com.souki.game.adventure.Settings
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IPlayerListener
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.player.Player
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 09/12/2016.
 */
class InventoryTable : Table(), IPlayerListener {

    private val mSlotWidth = 68
    private val mSlotHeight = 68
    private var mLengthSlotRow = 2
    private lateinit var mInventoryTable: Table
    private lateinit var mScrollPane: ScrollPane
    private lateinit var mDragListener: DragScrollListener
    private lateinit var mSlots: ArrayMap<Item.ItemTypeID, InventorySlot>
    private var mSelectedItem: InventorySlot? = null
    private lateinit var mDetails: InventoryDetails
    private val mSlotTargets = ArrayList<InventorySlotTarget>()
    private val mSlotSources = ArrayList<InventorySlotSource>()

    private lateinit var _dragAndDrop: DragAndDrop

    init {
        init()
    }

    private fun enableDragScroll(aIsEnabled: Boolean) {
        if (aIsEnabled) {
            _dragAndDrop.setCancelTouchFocus(false)
            mScrollPane.setFlickScroll(false)
            mScrollPane.setCancelTouchFocus(false)
            mScrollPane.addListener(mDragListener)
        } else {
            _dragAndDrop.setCancelTouchFocus(true)
            mScrollPane.setFlickScroll(true)
            mScrollPane.setCancelTouchFocus(true)
            mScrollPane.removeListener(mDragListener)
        }
    }

    private fun init() {
        mSlots = ArrayMap()
        _dragAndDrop = DragAndDrop()
        _dragAndDrop.setCancelTouchFocus(true)
        mInventoryTable = Table()

        mInventoryTable.setSkin(GenericUI.getInstance().getSkin())
        mInventoryTable.setName("Inventory_Slot_Table")
        mInventoryTable.padLeft(5f).padRight(10f)
        EventDispatcher.addPlayerListener(this)
        mDetails = InventoryDetails(200, (Settings.TARGET_HEIGHT - 64) / 2)

        mScrollPane = ScrollPane(mInventoryTable, GenericUI.getInstance().getSkin(), "inventoryPane")
        mScrollPane.setScrollingDisabled(true, false)
        mScrollPane.setFadeScrollBars(false)
        mScrollPane.setFlickScroll(true)
        mScrollPane.setCancelTouchFocus(true)
        mScrollPane.setSize(150f, ((Settings.TARGET_HEIGHT - 64) / 2).toFloat())
        mDragListener = DragScrollListener(mScrollPane)

        add(mScrollPane).top().left().expandY().fillX()
        add(mDetails).top().right().expand().fill()
        row()
        mDetails.setVisible(false)
    }

    fun getDragAndDrop(): DragAndDrop = _dragAndDrop

    fun destroy() {
        EventDispatcher.removePlayerListener(this)
    }

    fun update(aPlayer: Player?) {
        var nbItemInRow = 0
        mInventoryTable.clear()
        for (slotTarget in mSlotTargets) {
            _dragAndDrop.removeTarget(slotTarget)
        }
        mSlotTargets.clear()
        for (slotSource in mSlotSources) {
            _dragAndDrop.removeSource(slotSource)
        }
        mSlotSources.clear()
        mSlots.clear()
        mSelectedItem = null

        // A refresh with no player (the Java's aPlayer!! was an NPE) lays out the table the clear above
        // just emptied.
        val inventory = aPlayer?.getInventory() ?: Array()
        for (i in 0 until inventory.size) {
            val item = inventory.get(i)
            // No !! : ArrayMap's key parameter is a platform type, so a null id reaches the map exactly
            // as it did in the Java, where get(null)/put(null, …) were legal.
            var inventorySlot = mSlots.get(item.itemTypeID)
            if (inventorySlot == null) {
                // Fresh val per slot so the listener below closes over this slot and not over a loop
                // variable the next iteration reassigns.
                inventorySlot = InventorySlot()

                mSlots.put(item.itemTypeID, inventorySlot)
                inventorySlot.setTouchable(Touchable.enabled)
                mInventoryTable.top().add(inventorySlot).size(mSlotWidth.toFloat(), mSlotHeight.toFloat())
                inventorySlot.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        // ?. : the event is the one this listener was installed on, so it carries its
                        // slot; the ?. only marks the parameter's nullability.
                        val listenerActor = event?.getListenerActor()
                        if (listenerActor is InventorySlot) {
                            val newSelectedItem = listenerActor
                            // Identity comparisons, as in the Java: "is this the slot I already hold".
                            if (mSelectedItem !== newSelectedItem) {
                                // A local for the previously selected slot: mSelectedItem is a nullable
                                // field, which is what the `!= null` followed by `!!` was spelling.
                                val previous = mSelectedItem
                                if (previous != null) {
                                    previous.setSelected(false)
                                    // The Java indexed slot 0 blindly: mSlotSources only ever holds the
                                    // one source of the currently selected slot, and the list is kept
                                    // in step with mSelectedItem by the two branches below.
                                    _dragAndDrop.removeSource(mSlotSources[0])
                                    mSlotSources.removeAt(0)
                                }
                                mSelectedItem = newSelectedItem
                                newSelectedItem.setSelected(true)
                                // An empty slot has nothing on top to describe; setText(null) simply
                                // leaves the details line blank (the Java's getItemOnTop()!! threw).
                                mDetails.setText(newSelectedItem.getItemOnTop()?.itemShortDescription)
                                mDetails.setVisible(true)

                                val source =
                                    InventorySlotSource(newSelectedItem, _dragAndDrop, mDragListener)
                                mSlotSources.add(source)
                                _dragAndDrop.addSource(source)
                            } else {
                                val selected = mSelectedItem
                                if (selected != null && selected === newSelectedItem) {
                                    mDetails.setVisible(false)
                                    selected.setSelected(false)
                                    mSelectedItem = null
                                    _dragAndDrop.removeSource(mSlotSources[0])
                                    mSlotSources.removeAt(0)
                                }
                            }
                        }
                        enableDragScroll(mSelectedItem != null)
                    }
                })
                val target = InventorySlotTarget(inventorySlot)
                mSlotTargets.add(target)
                _dragAndDrop.addTarget(target)

                nbItemInRow++
                if (nbItemInRow % mLengthSlotRow == 0) {
                    mInventoryTable.row()
                }
            }
            inventorySlot.add(item)
        }
        mScrollPane.layout()
        mScrollPane.updateVisualScroll()
    }

    override fun onInventoryChanged(aPlayer: Player?) {
        update(aPlayer)
    }
}
