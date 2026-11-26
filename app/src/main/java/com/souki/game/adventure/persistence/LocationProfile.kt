package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// The map the player is standing on, and the one they came from, so a reload lands where they left.
//
// Renamed from mMapId/mFromMapId per the conversion rules; both Java readers (GameMap and MyGame) were
// updated to the new names. @JvmField keeps them reachable as fields instead of accessors, so the
// callers only needed the name change, not a `getX()` rewrite.
@Serializable
class LocationProfile {

    @JvmField
    var mapId: String? = null

    @JvmField
    var fromMapId: String? = null
}
