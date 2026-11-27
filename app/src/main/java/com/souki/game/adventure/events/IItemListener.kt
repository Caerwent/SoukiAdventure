package com.souki.game.adventure.events

import com.souki.game.adventure.items.Item

/**
 * Created by vincent on 13/01/2017.
 */

interface IItemListener {
    fun onItemFound(aItem: Item?)
    fun onItemLost(aItem: Item?)
}
