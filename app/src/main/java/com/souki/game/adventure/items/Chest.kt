package com.souki.game.adventure.items

import kotlinx.serialization.Serializable

// The contents of one treasure chest, keyed by the object name in the map (data/items/chest.json).
//
// The Java class kept these as private fields behind getters, and gdx filled the fields by name, so the
// getters were the only way in. InteractionChest is Kotlin now (wave 6c) and reads `chest.id` / 
// `chest.items`, which is the same access through the accessors Kotlin generates for these properties.
//
// Naming a Kotlin property "id" makes the compiler generate getId()/setId() for it, which is exactly the
// signature those callers want — so the property takes the JSON name and no getter is written by hand.
// The first version of this class named the fields mId/mItems and declared getId() alongside, and gdx's
// own readValue then left them null: gdx looks a JSON key up by *field* name, so "id" matched nothing,
// and every chest in the game loaded empty without a single warning. GdxJsonParityTest.chestsKeepTheir
// Contents is what catches that class of mistake; it is the reason it was written.
@Serializable
class Chest {

    var id: String? = null

    var items: ArrayList<String>? = null
}
