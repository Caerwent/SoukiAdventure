package com.souki.game.adventure.serialization

import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Answers two questions the plan assumed rather than verified, both of which would otherwise fail at
// runtime rather than compile time.
class SerializationCapabilitiesTest {

    // Settings is read and written as plain fields from Java (`getSettings().musicActivated = value`),
    // which a Kotlin property would replace with accessors. @JvmField keeps a real field, but only
    // helps if kotlinx.serialization still serialises it.
    @Serializable
    private data class JvmFieldProbe(
        @JvmField var musicVolume: Float = 100F,
        @JvmField var musicActivated: Boolean = true,
    )

    // Whether kotlinx picks ArrayList up as an implementation of List. If it does, Profile can keep
    // exposing ArrayList<String> and the eight Java callers that declare ArrayList<...> keep compiling.
    @Serializable
    private data class ListProbe(
        val asList: List<String> = listOf(),
        val asArrayList: ArrayList<String> = arrayListOf(),
    )

    @Test
    fun jvmFieldPropertiesAreStillSerialised() {
        val encoded = GameJson.encodeToString(JvmFieldProbe.serializer(), JvmFieldProbe(42F, false))

        assertEquals("""{"musicVolume":42.0,"musicActivated":false}""", encoded)
    }

    @Test
    fun arrayListSerialisesLikeAList() {
        val probe = ListProbe(asList = listOf("a"), asArrayList = arrayListOf("b", "c"))

        val encoded = GameJson.encodeToString(ListProbe.serializer(), probe)
        val decoded = GameJson.decodeFromString(ListProbe.serializer(), encoded)

        assertEquals(listOf("a"), decoded.asList)
        assertEquals(arrayListOf("b", "c"), decoded.asArrayList)
        // Both must be JSON arrays, not wrapped objects, so the save format stays readable.
        assertTrue(encoded, encoded.contains("""["b","c"]"""))
    }

}
