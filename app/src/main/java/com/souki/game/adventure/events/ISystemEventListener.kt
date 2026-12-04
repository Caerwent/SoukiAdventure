package com.souki.game.adventure.events

import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.MapTownPortalInfo

/**
 * Created by vincent on 27/01/2017.
 */

interface ISystemEventListener {

    // aTownPortalInfo is nullable because MyGame calls loadMap(..., null) for the final map. aMapName is
    // tested for null by the implementations, as in the Java; aMap is a non-null GameMap since wave 10 —
    // the one caller, GameScreen.loadMap, only dispatches it after the map has been built.
    fun onNewMapRequested(aMapId: String?, aTownPortalInfo: MapTownPortalInfo?)

    fun onMapReloadRequested(aMapId: String?, aFromMapId: String?)

    fun onMapLoaded(aMap: GameMap)

    fun onMapUnloaded(aMapName: String?)

    fun onNewSelectedEffect(aEffectType: Effect.Type?)

    fun onEffectFound(aEffectType: Effect.Type?)

    fun onNewHelpPage()
}
