package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 09/12/2016.
 */
class InventorySlot : Stack() {

    // All slots have this default image
    private val _defaultBackground: Table

    private var _mImg: Image? = null
    private val _numItemsLabel: Label
    private var _numItemsVal = 0
    private var _filterItemType: Item.ItemTypeID? = null
    private val mItems: Array<Item>
    private var mIsSelected = false

    init {
        _defaultBackground = Table()
        _defaultBackground.setBackground(GenericUI.getInstance().getSkin().getDrawable("window1"))
        _defaultBackground.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
        _numItemsLabel =
            Label(_numItemsVal.toString(), GenericUI.getInstance().getSkin(), "inventory-item-count")
        _numItemsLabel.setAlignment(Align.bottomRight)
        _numItemsLabel.setVisible(false)
        setTouchable(Touchable.enabled)
        mItems = Array()
        add(_defaultBackground)
        add(_numItemsLabel)
    }

    fun updateItemCount() {
        _numItemsVal++
        // The counter is incremented above but the label shows the item count — as in the Java.
        _numItemsLabel.setText(mItems.size.toString())

        checkVisibilityOfItemCount()
    }

    fun add(aItem: Item) {
        if (mItems.size <= 0) {
            _filterItemType = aItem.getItemTypeID()
            mItems.add(aItem)
            val image = Image(aItem.getTextureRegion())
            _mImg = image
            _defaultBackground.add(image)
            updateItemCount()
        } else if (!mItems.contains(aItem, true)) {
            mItems.add(aItem)
            updateItemCount()
        }
    }

    fun remove(aItem: Item) {
        if (mItems.contains(aItem, true)) {
            mItems.removeValue(aItem, true)
            updateItemCount()
        }
        if (mItems.size <= 0) {
            _defaultBackground.removeActor(_mImg)
            _mImg = null
        }
    }

    private fun checkVisibilityOfItemCount() {
        _numItemsLabel.setVisible(mItems.size >= 2)
    }

    fun getNumItems(): Int = mItems.size

    fun getItemOnTop(): Item? {
        if (mItems.size <= 0) {
            return null
        } else {
            return mItems.first()
        }
    }

    fun doesAcceptItemUseType(aType: Item.ItemTypeID?): Boolean =
        mItems.size <= 0 || _filterItemType == aType

    fun setSelected(aIsSelected: Boolean) {
        mIsSelected = aIsSelected
        _defaultBackground.setColor(
            GenericUI.getInstance().getSkin()
                .getColor(if (aIsSelected) "background-color-2" else "background-color-1")
        )
    }

    fun setDragOver(aIsDragOver: Boolean) {
        if (aIsDragOver) {
            _defaultBackground.setColor(GenericUI.getInstance().getSkin().getColor("background-color-3"))
        } else {
            setSelected(mIsSelected)
        }
    }
}
