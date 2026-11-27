package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.interactions.IInteraction

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionInteractionComponent : Component {

    // @JvmField: CollisionInteractionSystem reads mHandler and mShape as fields, and the interaction
    // is reached the same way by the hasCollisionInteraction() overrides.
    @JvmField
    var mShape: Shape<*>? = null

    @JvmField
    var mHandler: ICollisionInteractionHandler? = null

    @JvmField
    var mInteraction: IInteraction? = null

    constructor()

    constructor(shape: Shape<*>?, aInteraction: IInteraction?, aHandler: ICollisionInteractionHandler?) {
        mShape = shape
        mHandler = aHandler
        mInteraction = aInteraction
    }
}
