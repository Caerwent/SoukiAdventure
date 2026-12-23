package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// An invisible zone that only emits its events: MAPINTERACTION_NOT_OBSTACLE so the hero walks through
// it, and zIndex 0 so the renderer draws it with the ground rather than among the entities.
//
// Both sides of the session entry use the state *name* (a String): the writer below and the reader
// above agree on that type, which is what the StringValue leaf expects.
//
// restoreFromPersistence does not call super: a trigger never carries a light, so it
// neither restores nor saves one.
class InteractionTrigger(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    init {
        collisionType = CollisionObstacleComponent.MAPINTERACTION_NOT_OBSTACLE
        initialize(x, y, aMapping)
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val state = aGameSession.get<SessionValue.StringValue>(map.mapName, id, KEY_STATE)?.value
        if (state != null) {
            currentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        // The state name goes straight through, not the currentState object. A stateless interaction
        // stores a null leaf rather than taking the GLThread down with it.
        aGameSession.put(map.mapName, id, KEY_STATE, SessionValue.StringValue(currentState?.name))
        return aGameSession
    }

    override val zIndex: Int get() = 0

    companion object {
        private const val KEY_STATE = "state"
    }
}
