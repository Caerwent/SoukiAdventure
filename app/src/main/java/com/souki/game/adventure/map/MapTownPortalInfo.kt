package com.souki.game.adventure.map

/**
 * Created by vincent on 09/03/2017.
 */

// Which map the player came from when a town portal moved them, and whether that arrival should be
// recorded as a checkpoint. Built by ChallengePortalCheckpoint and InteractionHero, read by GameMap and
// InteractionHero, passed through onNewMapRequested.
//
// Wave 10: data class. The vars stay — callers build it in two steps (see originMap below), and
// equals/hashCode/copy come free for a value that is compared and passed around as data. Not
// serialized, so the property names carry no JSON meaning.
data class MapTownPortalInfo(
    var x: Float = 0f,

    var y: Float = 0f,

    // Read as originMap.compareTo(...) without a null check everywhere it is used, and always assigned
    // before the object is passed on; nullable anyway, because callers build it in two steps.
    var originMap: String? = null,

    var isCheckpoint: Boolean = false
)
