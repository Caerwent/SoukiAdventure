package com.souki.game.adventure.items

import kotlinx.serialization.Serializable

// The contents of one treasure chest, keyed by the object name in the map (data/items/chest.json).
//
// InteractionChest reads `chest.id` / `chest.items`, which is the access through the accessors Kotlin
// generates for these properties.
//
// Naming a Kotlin property "id" makes the compiler generate getId()/setId() for it, which is exactly the
// signature those callers want — so the property takes the JSON name and no getter is written by hand.
// A property named mId with a hand-written getId() alongside would break this: kotlinx looks a JSON key
// up by *property* name, so "id" would match nothing, and every chest in the game would load empty
// without a single warning. GdxJsonParityTest.chestsKeepTheir
// Contents is what catches that class of mistake; it is the reason it was written.
@Serializable
class Chest {

    var id: String? = null

    var items: ArrayList<String>? = null
}
