package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// The map the player is standing on, and the one they came from, so a reload lands where they left.
//
// Renamed from mMapId/mFromMapId per the conversion rules, and both readers (GameMap and MyGame) were
// updated to the new names. Written to save.json, so these names are on-disk keys and must not move
// again; the annotation never influenced which key kotlinx wrote (measured).
@Serializable
class LocationProfile {

    var mapId: String? = null

    var fromMapId: String? = null
}
