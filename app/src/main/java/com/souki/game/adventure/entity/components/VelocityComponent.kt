package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component

/**
 * Created by vincent on 07/07/2016.
 */

class VelocityComponent : Component {
    // @JvmField: MovementSystem.java does `transform.position.x += velocity.x * deltaTime` on plain
    // float fields.
    @JvmField
    var x = 0.0f

    @JvmField
    var y = 0.0f
}
