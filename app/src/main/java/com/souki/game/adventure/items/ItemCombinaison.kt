package com.souki.game.adventure.items

import kotlinx.serialization.Serializable

// A crafting recipe: two items in, one or more items out.
//
// data/items/item_combinaisons.json writes the two inputs as bare words, "item1":LanternOn, which is
// not valid JSON. gdx's parser accepted it; kotlinx reads it because GameJson turns isLenient on, and
// that file is the only reason that option is on.
//
// The property names are the JSON keys kotlinx writes, so they must not be renamed. resultItems stays
// an ArrayList because InventorySlotTarget iterates it as a java.util.ArrayList and kotlinx has a
// dedicated serializer for that type.
@Serializable
class ItemCombinaison {

    var item1: Item.ItemTypeID? = null

    var item2: Item.ItemTypeID? = null

    var resultItems: ArrayList<Item.ItemTypeID>? = null
}
