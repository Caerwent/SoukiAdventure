package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2
import ktx.ashley.mapperFor

class LightComponent : Component {

    var position = Vector2(0f, 0f)

    // @JvmField is load-bearing here: a property named `radius` or `color` would generate exactly the
    // getRadius()/setRadius(F)/getColor()/setColor(Color) methods the hand-written accessors below
    // already declare, and the two collide on the JVM. Verified with a real compile.
    @JvmField
    var radius = 6f

    @JvmField
    var color = Color.WHITE

    fun reset() {
        position.set(0.0f, 0.0f)
    }

    // Chaining return, kept as a function like the other setters.
    fun setPosition(x: Float, y: Float): LightComponent {
        this.position.set(x, y)
        return this
    }

    fun setRadius(aRadius: Float) {
        this.radius = aRadius
    }

    fun getRadius(): Float {
        return radius
    }

    fun setColor(aColor: Color) {
        this.color = aColor
    }

    fun getColor(): Color {
        return color
    }

    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as LightComponent.mapper.
        val mapper: ComponentMapper<LightComponent> = mapperFor()
    }
}
