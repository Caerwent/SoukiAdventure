package com.souki.game.adventure.serialization

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Guards the semantics of the tolerance layer: the Flex* serializers and the properties mapping must
// agree with what com.badlogic.gdx.utils.Json did with the same tokens. These are the cases the real
// asset files contain, quoted primitives being the commonest by far (543 of them under interactions/).
class FlexibleSerializersTest {

    @Serializable
    private data class FlexSample(
        @Serializable(with = FlexIntSerializer::class) val fps: Int = 0,
        @Serializable(with = FlexFloatSerializer::class) val distance: Float = 0f,
        @Serializable(with = FlexBooleanSerializer::class) val isLooping: Boolean = false,
        @Serializable(with = PropertiesMapSerializer::class)
        val properties: MutableMap<String, Any?> = mutableMapOf(),
    )

    private val json: Json = GameJson

    private fun decode(text: String): FlexSample = json.decodeFromString(FlexSample.serializer(), text)

    @Test
    fun readsQuotedPrimitivesExactlyLikeTheAssetFiles() {
        // Straight out of the interaction files and effects/effects.json.
        val sample = decode("""{"fps":"10","distance":"0.5","isLooping":"true","properties":{}}""")

        assertEquals(10, sample.fps)
        assertEquals(0.5f, sample.distance, 0f)
        assertTrue(sample.isLooping)
    }

    @Test
    fun alsoReadsBarePrimitives() {
        val sample = decode("""{"fps":10,"distance":0.5,"isLooping":true,"properties":{}}""")

        assertEquals(10, sample.fps)
        assertEquals(0.5f, sample.distance, 0f)
        assertTrue(sample.isLooping)
    }

    @Test
    fun keepsTheGdxQuirksInsteadOfNormalisingThem() {
        // JsonValue.asBoolean is stringValue.equalsIgnoreCase("true"), so any other text is false and
        // never an error: a quoted "1" is FALSE, and so is text nobody would write.
        assertEquals(false, decode("""{"isLooping":"1"}""").isLooping)
        assertEquals(false, decode("""{"isLooping":"yes"}""").isLooping)
        assertEquals(true, decode("""{"isLooping":"TRUE"}""").isLooping)

        // JsonValue.asInt truncates a double, so "10.9" reads as 10 rather than failing.
        assertEquals(10, decode("""{"fps":"10.9"}""").fps)

        // A missing primitive falls back to its default, as an absent gdx field did.
        assertEquals(0, decode("""{}""").fps)
    }

    @Test
    fun propertiesKeepTheRuntimeTypeGdxAssigned() {
        // Quoted values stay String even when they look like numbers: gdx never coerced a raw Map
        // value, and the code leans on it with Float.valueOf((String) mProperties.get(...)).
        val quoted = decode(
            """{"properties":{"ZIndex":"3","speedFactor":"1.5","pathId":"path1"}}""",
        ).properties
        assertEquals("3", quoted["ZIndex"])
        assertEquals("1.5", quoted["speedFactor"])
        assertEquals("path1", quoted["pathId"])

        // A bare number becomes a Float, because gdx parsed every JSON number as a float.
        val bare = decode("""{"properties":{"ZIndex":3,"lightRadius":2.5}}""").properties
        assertEquals(3f, bare["ZIndex"])
        assertEquals(2.5f, bare["lightRadius"])

        // Booleans stay Boolean, and an explicit null keeps its key.
        val mixed = decode("""{"properties":{"hasLight":true,"note":null}}""").properties
        assertEquals(true, mixed["hasLight"])
        assertTrue(mixed.containsKey("note"))
        assertNull(mixed["note"])
    }

    @Test
    fun theTwoInconsistentCastStylesBothStillWork() {
        // Interaction.java casts (Float) and InteractionWalker.java casts (String). Both styles exist
        // in the code because both spellings exist in the data, so both must keep working.
        val quoted = decode("""{"properties":{"speedFactor":"1.5"}}""")
        assertEquals(1.5f, java.lang.Float.valueOf(quoted.properties["speedFactor"] as String), 0f)

        val bare = decode("""{"properties":{"ZIndex":3}}""")
        assertEquals(3, (bare.properties["ZIndex"] as Float).toInt())
    }

    @Test
    fun unknownKeysAreIgnoredAsGdxWasConfiguredToDo() {
        // template.json carries "isPersistent", which no class declares.
        val sample = decode("""{"fps":"0","isPersistent":"false","unknown":{"a":[1,2]}}""")

        assertEquals(0, sample.fps)
    }

    @Test
    fun unquotedWordsAreAcceptedForLenientData() {
        // data/items/item_combinaisons.json writes "item1":LanternOn, which is not valid JSON. A plain
        // String property already reads it, because GameJson turns isLenient on.
        @Serializable
        data class ItemPair(val item1: String = "")

        val decoded = json.decodeFromString(ItemPair.serializer(), """{"item1":LanternOn}""")

        assertEquals("LanternOn", decoded.item1)
    }
}
