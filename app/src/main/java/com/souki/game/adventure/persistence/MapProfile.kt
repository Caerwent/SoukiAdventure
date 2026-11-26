package com.souki.game.adventure.persistence

import com.badlogic.gdx.math.Vector2
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Where the player has already picked an item up, per map, so it does not respawn.
//
// `items` stays a real field (@JvmField) because GameMap reaches it as `mapProfile.items`; turning it
// into a property would rewrite those call sites. The inner lists are ArrayList rather than List
// because GameMap assigns them to a declared ArrayList<Vector2>, and a Kotlin MutableList<X> erases to
// List<X> in Java signatures. Vector2 itself needs Vector2Serializer, as libGDX types cannot carry
// @Serializable.
@Serializable
class MapProfile {

    @JvmField
    @Serializable(with = Vector2PositionsMapSerializer::class)
    var items: MutableMap<String, ArrayList<Vector2>> = HashMap()
}

// MapProfile.items maps an item id to the positions it was taken from.
object Vector2PositionsMapSerializer : KSerializer<MutableMap<String, ArrayList<Vector2>>> {

    private val delegate = MapSerializer(String.serializer(), ListSerializer(Vector2Serializer))

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): MutableMap<String, ArrayList<Vector2>> {
        val source = delegate.deserialize(decoder)
        val result = HashMap<String, ArrayList<Vector2>>(source.size)
        for (entry in source.entries) {
            result[entry.key] = ArrayList(entry.value)
        }
        return result
    }

    override fun serialize(encoder: Encoder, value: MutableMap<String, ArrayList<Vector2>>) {
        delegate.serialize(encoder, value)
    }
}
