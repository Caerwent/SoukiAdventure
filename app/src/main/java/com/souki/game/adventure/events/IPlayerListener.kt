package com.souki.game.adventure.events

import com.souki.game.adventure.player.Player

/**
 * Created by vincent on 27/01/2017.
 */

interface IPlayerListener {
    fun onInventoryChanged(aPlayer: Player?)
}
