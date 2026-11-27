package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector2

class LightComponent : Component {

    // `position` is a plain field, read from MovementSystem as `light.position.x += …`.
    @JvmField
    var position = Vector2(0f, 0f)

    // @JvmField, because Interaction.java reads them as fields too, not only through the accessors:
    // `lightComponent.color.toString()` in saveInPersistence, and `col.getRadius()` /
    // `col.getColor()` in GameMap. The accessors therefore stay hand-written methods — a Kotlin
    // property named `radius` or `color` would generate the very same getRadius()/getColor() and
    // collide with them (rule 2: never write a getter for a property that already has that name).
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
}
