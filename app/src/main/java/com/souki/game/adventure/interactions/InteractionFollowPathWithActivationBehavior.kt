package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.map.GameMap

// A path-walker that other interactions are allowed to push: the marker interface is all it adds, so
// that InteractionActivator's `aEntity.mHandler is IInteractionActivateBehavior` test answers true for
// it. The type is ACTIVATOR rather than MONSTER, which is what puts it in the activator's push group.
class InteractionFollowPathWithActivationBehavior(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionFollowPath(aDef, x, y, aMapping, aProperties, aMap), IInteractionActivateBehavior {

    init {
        mType = IInteraction.Type.ACTIVATOR
    }
}
