package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3

class TransformComponent : Component {
    // @JvmField: position / originOffset / scale / angle are read and written as fields all over the
    // Java side (MovementSystem writes transform.position.x, Interaction writes transform.scale and
    // reads tfm.position + tfm.originOffset).

    // Not nullable and initialised inline: the copy constructor delegates to the no-arg one, so the
    // defaults exist before it overwrites them.
    @JvmField
    var position: Vector3 = Vector3()

    @JvmField
    var originOffset: Vector2 = Vector2(0f, 0f)

    @JvmField
    var scale: Float = 0f

    @JvmField
    var angle: Float = 0f

    // The no-arg constructor has to be declared explicitly: as soon as the copy constructor exists,
    // Kotlin no longer generates a default one, and Interaction.java calls `new TransformComponent()`.
    // reset() gives scale/angle their 1.0f/0.0f starting values, exactly like the Java constructor,
    // and the copy constructor chains to it before overwriting.
    constructor() {
        reset()
    }

    constructor(other: TransformComponent) : this() {
        position = Vector3(other.position)
        scale = other.scale
        angle = other.angle
    }

    fun reset() {
        position.set(0.0f, 0.0f, 0.0f)
        scale = 1.0f
        angle = 0.0f
    }

    // These three keep their Java signature — a `TransformComponent` return value used for chaining —
    // so they stay functions and cannot become properties. There is no `position`/`originOffset`
    // accessor pair to collide with either, because those are @JvmField fields.
    fun setPosition(x: Float, y: Float): TransformComponent {
        return setPosition(x, y, this.position.z)
    }

    fun setPosition(x: Float, y: Float, z: Float): TransformComponent {
        this.position.set(x, y, z)
        return this
    }

    fun setOriginOffset(x: Float, y: Float): TransformComponent {
        this.originOffset.set(x, y)
        return this
    }
}
