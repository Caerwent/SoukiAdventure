package com.souki.game.adventure.persistence

import com.badlogic.gdx.math.Vector2
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Reads and writes a libGDX Vector2 as a plain [x, y] pair.
//
// MapProfile stores the position of every picked-up item as a Vector2, and libGDX types cannot carry
// @Serializable, so the format is described here instead.
object Vector2Serializer : KSerializer<Vector2> {

    private val delegate = ListSerializer(Float.serializer())

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): Vector2 {
        val components = delegate.deserialize(decoder)
        if (components.size != 2) {
            throw IllegalArgumentException("A Vector2 needs exactly 2 components, got $components")
        }
        return Vector2(components[0], components[1])
    }

    override fun serialize(encoder: Encoder, value: Vector2) {
        delegate.serialize(encoder, listOf(value.x, value.y))
    }
}
