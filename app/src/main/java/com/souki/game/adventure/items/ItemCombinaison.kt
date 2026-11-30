package com.souki.game.adventure.items

import kotlinx.serialization.Serializable

// A crafting recipe: two items in, one or more items out.
//
// data/items/item_combinaisons.json writes the two inputs as bare words, "item1":LanternOn, which is
// not valid JSON. gdx's parser accepted it; kotlinx reads it because GameJson turns isLenient on, and
// that file is the only reason that option is on.
//
// All three stayed @JvmField because ItemFactory reads item1/item2 to index the recipes and
// InventorySlotTarget iterates resultItems. Both callers are Kotlin since wave 7 (ItemFactory since wave
// 3), so the annotation is no longer load-bearing — dropping it is wave 9's, and needs a re-check that
// kotlinx still writes the same keys without it.
@Serializable
class ItemCombinaison {

    @JvmField
    var item1: Item.ItemTypeID? = null

    @JvmField
    var item2: Item.ItemTypeID? = null

    @JvmField
    var resultItems: ArrayList<Item.ItemTypeID>? = null
}
