package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// The map the player is standing on, and the one they came from, so a reload lands where they left.
//
// Written to save.json, so these names are on-disk keys and must not move.
@Serializable
class LocationProfile {

    var mapId: String? = null

    var fromMapId: String? = null
}
