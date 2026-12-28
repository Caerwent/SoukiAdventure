package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import ktx.ashley.mapperFor

class TransformComponent : Component {
    // Not nullable and initialised inline: the copy constructor delegates to the no-arg one, so the
    // defaults exist before it overwrites them.
    var position: Vector3 = Vector3()

    var originOffset: Vector2 = Vector2(0f, 0f)

    var scale: Float = 0f

    var angle: Float = 0f

    // The no-arg constructor has to be declared explicitly: as soon as the copy constructor exists,
    // Kotlin no longer generates a default one.
    // reset() gives scale/angle their 1.0f/0.0f starting values, and the copy constructor chains to
    // this before overwriting them.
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

    // These three keep their original signature — a `TransformComponent` return value used for
    // chaining — so they stay functions and cannot become properties.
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

    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as TransformComponent.mapper.
        val mapper: ComponentMapper<TransformComponent> = mapperFor()
    }
}
