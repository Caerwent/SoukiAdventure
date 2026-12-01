package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.interactions.IInteraction

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionInteractionComponent : Component {

    // Nullable because the no-arg constructor leaves them unset; the three-arg constructor fills them in.
    var mShape: Shape<*>? = null

    var mHandler: ICollisionInteractionHandler? = null

    var mInteraction: IInteraction? = null

    constructor()

    constructor(shape: Shape<*>?, aInteraction: IInteraction?, aHandler: ICollisionInteractionHandler?) {
        mShape = shape
        mHandler = aHandler
        mInteraction = aInteraction
    }
}
