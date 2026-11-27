package com.souki.game.adventure.serialization

import com.souki.game.adventure.interactions.InteractionActionType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Bridge serializer for InteractionActionType, which is still a Java class, so the serialization plugin
// has no generated serializer to find for it and the two properties that hold one
// (InteractionEventAction.action, InteractionQuestAction.action) would not compile.
//
// It reads the public fields — type, value, stopPropagation — which is exactly how
// com.badlogic.gdx.utils.Json bound the class: by *field* name, never by accessor. Those three names are
// also what the data uses: "action": {"type": "SET_STATE", "value": "OPEN"} in every interaction file,
// and "stopPropagation":true in mines5_1_interactions_mapping.json.
//
// Deserialisation goes through the Json tree rather than decodeStructure, for the same reason
// PropertiesMapSerializer does: the keys have to be looked up by name, and the ~40 eventsAction entries
// in ortho_interactions_mapping.json and its friends carry keys the class does not declare, which gdx
// swallowed with setIgnoreUnknownFields(true).
//
// This file is a wave-6 artefact. When InteractionActionType is converted to Kotlin it takes
// @Serializable on the class itself, and this object plus the two @Serializable(with = …) annotations
// that point at it get deleted.
object InteractionActionTypeSerializer : KSerializer<InteractionActionType?> {

    // Declared nullable because "action" is optional: an eventsAction entry may list only inputEvents,
    // and gdx left the field null there.
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("com.souki.game.adventure.interactions.InteractionActionType") {
            element<String>("type")
            element<String>("value")
            element<Boolean>("stopPropagation")
        }

    override fun deserialize(decoder: Decoder): InteractionActionType? {
        val node = (decoder as JsonDecoder).decodeSerializableValue(JsonObject.serializer())

        val result = InteractionActionType()
        for ((key, item) in node) {
            when (key) {
                // Enum.valueOf, as gdx did: an unknown action name aborts the load rather than leaving
                // a null action that would NPE later in Interaction.doAction().
                "type" -> result.type = readEnum(item)

                // A bare word or a quoted string both arrive as content.
                "value" -> result.value = if (item is JsonNull) null else (item as JsonPrimitive).content

                // gdx coerced the token to the field type; the data only ever writes the bare literal.
                "stopPropagation" -> result.stopPropagation = when (item) {
                    is JsonPrimitive -> item.content.equals("true", ignoreCase = true)
                    else -> false
                }

                // Unknown key: ignored, exactly as setIgnoreUnknownFields(true) ignored it.
                else -> Unit
            }
        }
        return result
    }

    override fun serialize(encoder: Encoder, value: InteractionActionType?) {
        val jsonEncoder = encoder as kotlinx.serialization.json.JsonEncoder
        if (value == null) {
            jsonEncoder.encodeSerializableValue(JsonNull.serializer(), JsonNull)
            return
        }
        val members = java.util.LinkedHashMap<String, JsonElement>(3)
        members["type"] = JsonPrimitive(value.type?.name)
        members["value"] = JsonPrimitive(value.value)
        members["stopPropagation"] = JsonPrimitive(value.stopPropagation)
        jsonEncoder.encodeSerializableValue(JsonObject.serializer(), JsonObject(members))
    }

    private fun readEnum(item: JsonElement): InteractionActionType.ActionType? {
        val primitive = item as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        return java.lang.Enum.valueOf(InteractionActionType.ActionType::class.java, primitive.content)
    }
}
