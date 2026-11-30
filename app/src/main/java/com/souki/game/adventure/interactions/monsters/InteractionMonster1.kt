package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.InteractionActionType
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionFollowPath
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A monster that walks a path and can be killed for good by a REMOVED action — killed monsters stay
// gone for the rest of the session, which is why they remove themselves from the map's list and record
// the fact in GameSession.
//
// restoreFromSessionPersistence / saveInSessionPersistence have no caller today (the map load calls the
// Interaction-level restoreFromPersistence only). They are kept, as every other method of this wave is,
// rather than dropped as dead code.
open class InteractionMonster1(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionFollowPath(aDef, x, y, aMapping, aProperties, aMap) {

    protected var mIsDestroyed: Boolean = false

    init {
        mType = IInteraction.Type.MONSTER
    }

    fun restoreFromSessionPersistence() {
        val isDestroyed = GameSession.getInstance()
            .get<SessionValue.BoolValue>(mMap?.mapName, mId, KEY_IS_DESTROYED)?.value
        if (isDestroyed != null && isDestroyed) {
            mIsDestroyed = true
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
        } else {
            mIsDestroyed = false
        }
    }

    fun saveInSessionPersistence() {
        GameSession.getInstance()
            .put(mMap!!.mapName, mId!!, KEY_IS_DESTROYED, SessionValue.BoolValue(mIsDestroyed))
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        if (!res && aAction != null && InteractionActionType.ActionType.REMOVED == aAction.type) {
            mIsDestroyed = true
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        return res
    }

    companion object {
        private const val KEY_IS_DESTROYED = "is_destroyed"
    }
}
