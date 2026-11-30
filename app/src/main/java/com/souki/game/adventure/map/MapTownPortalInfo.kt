package com.souki.game.adventure.map

/**
 * Created by vincent on 09/03/2017.
 */

// Which map the player came from when a town portal moved them, and whether that arrival should be
// recorded as a checkpoint. Built by ChallengePortalCheckpoint and InteractionHero, read by GameMap and
// InteractionHero, passed through onNewMapRequested.
//
// @JvmField: ChallengePortalCheckpoint (line 214-216) and InteractionHero (line 185-186) write every
// field by name right after new MapTownPortalInfo(), and GameMap/InteractionHero read aTownPortalInfo
// .originMap / .isCheckpoint directly. Properties would hide all of it.
class MapTownPortalInfo {

    @JvmField
    var x: Float = 0f

    @JvmField
    var y: Float = 0f

    // Read as aTownPortalInfo.originMap.compareTo(...) without a null check everywhere it is used, and
    // always assigned before the object is passed on; nullable anyway, because `new` leaves it unset.
    @JvmField
    var originMap: String? = null

    @JvmField
    var isCheckpoint: Boolean = false
}
