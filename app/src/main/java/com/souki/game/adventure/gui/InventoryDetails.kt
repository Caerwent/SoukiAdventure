package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 16/12/2016.
 */
class InventoryDetails(aWidth: Int, aHeight: Int) : Table() {

    private val mItemDescLabel: Label
    private val mScrollPane: ScrollPane

    init {
        setSize(aWidth.toFloat(), aHeight.toFloat())
        mItemDescLabel = Label("", GenericUI.getInstance().getSkin(), "inventory-detail")
        mItemDescLabel.setWrap(true)
        mItemDescLabel.setSize(aWidth.toFloat(), aHeight.toFloat())
        mItemDescLabel.setAlignment(Align.topLeft)
        mScrollPane = ScrollPane(mItemDescLabel, GenericUI.getInstance().getSkin(), "inventoryPane")
        add(mScrollPane).width(aWidth.toFloat()).top().left().pad(5f).expand().fill()
        mScrollPane.setScrollingDisabled(true, false)
        mScrollPane.setFadeScrollBars(false)
        mScrollPane.setFlickScroll(true)
        setSkin(GenericUI.getInstance().getSkin())
        setName("Inventory_Details")
        row()
    }

    fun setText(aText: String?) {
        mItemDescLabel.setText(aText)
        mScrollPane.layout()
    }
}
