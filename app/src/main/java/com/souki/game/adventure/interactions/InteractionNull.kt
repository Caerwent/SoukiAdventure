package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.InteractionComponent
import com.souki.game.adventure.map.GameMap

// The interaction a mapping declares when an object on the map must be inert: it is built like any
// other (so its template still loads and its state machine still exists) and then throws away every
// component that would make the collision and render systems react to it.
//
// `Type.NULL` is qualified because Kotlin, unlike Java, does not inherit the nested classifiers of the
// interface IInteraction that Interaction implements.
class InteractionNull(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    init {
        mType = IInteraction.Type.NULL
        initialize(x, y, aMapping)
    }

    override fun startToInteract() {
        super.startToInteract()
        remove(CollisionObstacleComponent::class.java)
        remove(CollisionEffectComponent::class.java)
        remove(InteractionComponent::class.java)
    }
}
