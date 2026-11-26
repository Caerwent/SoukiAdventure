package com.souki.game.adventure.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Serializers for the primitive fields the game data writes as quoted strings.
//
// The JSON under assets/data/ comes from Tiled and from the design tooling in design/, and it quotes
// primitives: "isClickable": "false", "fps": "0", "particuleScale": "0.5".
// com.badlogic.gdx.utils.Json tolerated that by coercing the string to the declared field type, so
// the data has always loaded. kotlinx.serialization is strict here, and JsonBuilder.isLenient does
// not help: leniency allows a bare literal where a *string* is expected, never the other way round.
//
// These serializers accept both shapes and mirror JsonValue.asInt / asFloat / asBoolean so a
// converted class reads a token exactly as gdx did. The quirks marked below are deliberate: they are
// what the existing data means today, and "fixing" them would silently change game behaviour.

// Reads and writes an Int but accepts "12"; a decimal is truncated, as (int) doubleValue did.
object FlexIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexInt", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Int {
        // Reading as a String is what accepts both "12" and a bare 12: String.serializer reads a
        // quoted value, and reads an unquoted literal while GameJson keeps isLenient on.
        val text = String.serializer().deserialize(decoder)
        // JsonValue.asInt: Integer.parseInt on a string, (int) doubleValue on a decimal (so "10.9"
        // truncates to 10), and true/false read as 1/0. Anything else used to throw a wrapped
        // SerializationException that aborted the whole load, so it still does.
        return text.toIntOrNull()
            ?: text.toDoubleOrNull()?.toInt()
            ?: when {
                text.equals("true", ignoreCase = true) -> 1
                text.equals("false", ignoreCase = true) -> 0
                else -> throw IllegalArgumentException("Cannot read '$text' as an Int")
            }
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

// Reads and writes a Float but accepts "0.5", the only form effects.json ever uses.
object FlexFloatSerializer : KSerializer<Float> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexFloat", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Float {
        val text = String.serializer().deserialize(decoder)
        // JsonValue.asFloat: Float.parseFloat on a string, true/false as 1/0.
        return text.toDoubleOrNull()?.toFloat()
            ?: when {
                text.equals("true", ignoreCase = true) -> 1f
                text.equals("false", ignoreCase = true) -> 0f
                else -> throw IllegalArgumentException("Cannot read '$text' as a Float")
            }
    }

    override fun serialize(encoder: Encoder, value: Float) = encoder.encodeFloat(value)
}

// Reads and writes a Boolean but accepts "true"/"false", the only form the interaction files use.
object FlexBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexBoolean", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Boolean {
        val text = String.serializer().deserialize(decoder)
        // JsonValue.asBoolean on a string value is stringValue.equalsIgnoreCase("true"), so any other
        // text is false rather than an error. A quoted "1" is therefore FALSE, and so is garbage:
        // matching that exactly is what keeps a malformed file loading as it always did.
        return text.equals("true", ignoreCase = true)
    }

    override fun serialize(encoder: Encoder, value: Boolean) = encoder.encodeBoolean(value)
}
