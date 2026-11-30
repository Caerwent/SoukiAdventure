package com.souki.game.adventure.map

/**
 * Created by gwalarn on 13/11/16.
 */

interface IItemInteraction {

    enum class Type {
        ITEM
    }

    fun getX(): Float

    fun getY(): Float

    fun getInteractionType(): Type?

    fun destroy()
}
