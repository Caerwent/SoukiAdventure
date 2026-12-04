package com.souki.game.adventure.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Serializer for the untyped "properties" objects of the interaction data, which the classes read as
// Map<String, Any?> and whose values are then cast to a specific type at each use site.
//
// The casts in the code are not consistent with each other, and that is the whole reason this
// serializer exists. Depending on the file, the same kind of key arrives as a different runtime type:
//
//   ((Float) mProperties.get("ZIndex")).intValue()          -- Interaction.java
//   (Boolean) mProperties.get("hasLight")                   -- Interaction.java
//   Boolean.valueOf((String) mProperties.get("looping"))    -- InteractionFollowPath.java
//   Float.valueOf((String) mProperties.get("speedFactor"))  -- InteractionWalker.java
//
// So values must keep arriving with exactly the runtime type gdx gave them, or a cast that works today
// starts throwing. gdx's Json.readValue, for a raw Map, produces:
//
//   JSON string  -> String
//   JSON number  -> Float     (gdx parses every number as a float, never an int or a double)
//   JSON boolean -> Boolean
//   JSON null    -> null
//   JSON array   -> ArrayList of the same
//   JSON object  -> LinkedHashMap of the same
//
// This serializer reproduces that mapping value for value. In practice these DTOs are only ever read
// from the assets and never written back, so serialize() is symmetric but nothing depends on it.
object PropertiesMapSerializer : KSerializer<MutableMap<String, Any?>> {

    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): MutableMap<String, Any?> {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw IllegalStateException("PropertiesMapSerializer requires a Json decoder")
        return jsonDecoder.decodeSerializableValue(JsonObject.serializer()).toGdxRuntimeMap()
    }

    override fun serialize(encoder: Encoder, value: MutableMap<String, Any?>) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw IllegalStateException("PropertiesMapSerializer requires a Json encoder")
        val members = LinkedHashMap<String, JsonElement>(value.size)
        for ((key, item) in value) {
            members[key] = item.toJsonElementLike()
        }
        jsonEncoder.encodeSerializableValue(JsonObject.serializer(), JsonObject(members))
    }
}

private fun JsonObject.toGdxRuntimeMap(): LinkedHashMap<String, Any?> {
    val result = LinkedHashMap<String, Any?>(size)
    for ((key, item) in this) {
        result[key] = item.toGdxRuntimeValue()
    }
    return result
}

// Maps one JSON value onto the runtime type gdx would have stored for it.
private fun JsonElement.toGdxRuntimeValue(): Any? = when (this) {
    is JsonArray -> {
        val list = ArrayList<Any?>(size)
        for (item in this) {
            list.add(item.toGdxRuntimeValue())
        }
        list
    }

    is JsonObject -> toGdxRuntimeMap()

    is JsonPrimitive -> gdxRuntimeValueOf(this)

    // No else: JsonNull is a JsonPrimitive in kotlinx.serialization, so the arm above already covers
    // the four cases of the sealed JsonElement and the compiler calls an else redundant.
}

// Decides the runtime type a properties value takes, mirroring gdx.
private fun gdxRuntimeValueOf(primitive: JsonPrimitive): Any? {
    // A quoted value stays a String, exactly as gdx left it. That is what keeps the
    // Boolean.valueOf((String) ...) and Float.valueOf((String) ...) call sites working.
    if (primitive.isString) return primitive.content

    // Unquoted tokens only reach here because GameJson is lenient (the item_combinaisons.json style).
    // isString is false for numbers, booleans and null alike, so text is what tells them apart.
    val text = primitive.content
    return when {
        text == "null" -> null
        text == "true" -> true
        text == "false" -> false
        // gdx reads every JSON number as a float, and the call sites cast to (Float).
        else -> text.toFloatOrNull()
            ?: throw IllegalArgumentException("Cannot read property value '$text'")
    }
}

private fun Any?.toJsonElementLike(): JsonElement = when (this) {
    null -> JsonPrimitive("null")
    is String -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(toString())
    is List<*> -> JsonArray(map { it.toJsonElementLike() })
    is Map<*, *> -> {
        val members = LinkedHashMap<String, JsonElement>(size)
        for (entry in entries) {
            members[entry.key.toString()] = entry.value.toJsonElementLike()
        }
        JsonObject(members)
    }

    else -> JsonPrimitive(toString())
}
