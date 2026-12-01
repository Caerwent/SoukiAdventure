package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// An invisible zone that only emits its events: MAPINTERACTION_NOT_OBSTACLE so the hero walks through
// it, and getZIndex() 0 so the renderer draws it with the ground rather than among the entities.
//
// It is one of the two call sites the plan flagged (see GameSession): the Java wrote `mCurrentState`,
// an InteractionState, where every other caller writes a String, and read it back with `(String)`.
// Under gdx that pairing could not have worked. Both sides now use the state *name*, which is what the
// reader always expected.
//
// restoreFromPersistence does not call super, as in the Java: a trigger never carries a light, so it
// neither restores nor saves one.
class InteractionTrigger(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    init {
        mCollisionType = CollisionObstacleComponent.MAPINTERACTION_NOT_OBSTACLE
        initialize(x, y, aMapping)
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val state = aGameSession.get<SessionValue.StringValue>(mMap?.mapName, mId, KEY_STATE)?.value
        if (state != null) {
            mCurrentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        // Written straight through, as the Java did with `mCurrentState` (an object, not a name). A
        // stateless interaction stores a null leaf rather than taking the GLThread down with it.
        aGameSession.put(mMap!!.mapName, mId!!, KEY_STATE, SessionValue.StringValue(mCurrentState?.name))
        return aGameSession
    }

    override fun getZIndex(): Int = 0

    companion object {
        private const val KEY_STATE = "state"
    }
}
