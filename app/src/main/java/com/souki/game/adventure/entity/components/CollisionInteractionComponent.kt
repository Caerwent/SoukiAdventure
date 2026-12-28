package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.interactions.IInteraction
import ktx.ashley.mapperFor

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionInteractionComponent : Component {

    // Non-null, like CollisionObstacleComponent: the three-arg constructor is the only way to build
    // one, and Interaction.kt hands over a shape it owns and itself twice.
    var mShape: Shape<*>

    var mHandler: ICollisionInteractionHandler

    var mInteraction: IInteraction

    constructor(shape: Shape<*>, aInteraction: IInteraction, aHandler: ICollisionInteractionHandler) {
        mShape = shape
        mHandler = aHandler
        mInteraction = aInteraction
    }

    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as CollisionInteractionComponent.mapper.
        val mapper: ComponentMapper<CollisionInteractionComponent> = mapperFor()
    }
}
