package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.interactions.IInteraction

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionInteractionComponent : Component {

    // Non-null since wave 10, like CollisionObstacleComponent: the three-arg constructor is the only
    // way to build one, Interaction.kt hands over a shape it owns and itself twice, and the no-arg
    // constructor nothing called is gone.
    var mShape: Shape<*>

    var mHandler: ICollisionInteractionHandler

    var mInteraction: IInteraction

    constructor(shape: Shape<*>, aInteraction: IInteraction, aHandler: ICollisionInteractionHandler) {
        mShape = shape
        mHandler = aHandler
        mInteraction = aInteraction
    }
}
