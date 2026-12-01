package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.ArrayMap
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.Settings
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 05/03/2017.
 */
class HelpPanel : Table() {

    private val mSlotWidth = 48
    private val mSlotHeight = 48
    private lateinit var mInventoryTable: Table
    private lateinit var mSlots: ArrayMap<String, InventorySlot>
    private var mSelectedItem: InventorySlot? = null

    private lateinit var mDetails: InventoryDetails

    init {
        init()
    }

    private fun init() {

        mSlots = ArrayMap()
        mInventoryTable = Table()

        mInventoryTable.setSkin(GenericUI.getInstance().getSkin())
        mInventoryTable.setName("Inventory_Slot_Table")
        mInventoryTable.padLeft(5f).padRight(10f)

        mDetails = InventoryDetails(300, (Settings.TARGET_HEIGHT - 64) / 2)

        val scrollPane = ScrollPane(mInventoryTable, GenericUI.getInstance().getSkin(), "inventoryPane")
        scrollPane.setScrollingDisabled(true, false)
        scrollPane.setFadeScrollBars(false)
        scrollPane.setFlickScroll(true)
        scrollPane.setCancelTouchFocus(true)
        add(scrollPane).fillY().expand().left()

        add(mDetails).top().left()
        row()
        mDetails.setVisible(false)
    }

    fun update() {

        mInventoryTable.clear()
        mSlots.clear()
        // Profile.foundScrolls is a non-null ArrayList on the Kotlin side, so the Java's null test could
        // never fire and is dropped.
        val foundScrolls = Profile.getInstance().foundScrolls

        val genericStart = AssetsUtility.getString("item_scroll_generic_start")

        for (i in foundScrolls.indices) {
            if (mSlots.get(foundScrolls[i]) == null) {
                // A fresh val per scroll rather than the loop variable the Java reused: a listener
                // closing over a var would see the next iteration's slot.
                val inventorySlot = InventorySlot()
                val scroll = ItemFactory.getInstance()
                    .getInventoryItem(Item.ItemTypeID.valueOf(foundScrolls[i]))
                mSlots.put(foundScrolls[i], inventorySlot)
                inventorySlot.setTouchable(Touchable.enabled)
                mInventoryTable.top().add(inventorySlot).size(mSlotWidth.toFloat(), mSlotHeight.toFloat())
                inventorySlot.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        val listenerActor = event!!.getListenerActor()
                        if (listenerActor is InventorySlot) {
                            val newSelectedItem = listenerActor
                            // Identity comparisons (=== / !==): the Java compared actor references, and
                            // the panels are picked by "is this the very slot I already hold".
                            if (mSelectedItem !== newSelectedItem) {
                                if (mSelectedItem != null) mSelectedItem!!.setSelected(false)
                                mSelectedItem = newSelectedItem
                                mSelectedItem!!.setSelected(true)
                                // The !! are the Java's: a scroll slot with no item on top or no
                                // description threw here too.
                                // The second !! is the Java's too: genericStart.length() threw on a
                                // missing "item_scroll_generic_start" key, which is the same failure this
                                // line has always had.
                                val page = mSelectedItem!!.getItemOnTop()!!.itemShortDescription!!
                                    .substring(genericStart!!.length)

                                mDetails.setText(page)
                                mDetails.setVisible(true)
                            } else if (mSelectedItem != null && mSelectedItem === newSelectedItem) {
                                mDetails.setVisible(false)
                                mSelectedItem!!.setSelected(false)
                                mSelectedItem = null
                            }
                        }
                    }
                })

                mInventoryTable.row()

                inventorySlot.add(scroll)
            }
        }
    }
}
