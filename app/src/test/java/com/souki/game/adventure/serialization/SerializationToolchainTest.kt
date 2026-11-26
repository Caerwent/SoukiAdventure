package com.souki.game.adventure.serialization

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Proves the serialization toolchain is wired end to end: the compiler plugin must generate the
 * serializer, and unit tests must run against the Kotlin sources. If the plugin ever stops being
 * applied, this fails at compile time rather than silently at runtime.
 */
class SerializationToolchainTest {

    @Serializable
    private data class Sample(val fps: Int = 0, val isLooping: Boolean = false)

    @Test
    fun generatedSerializerEncodesAndDecodes() {
        val encoded = Json.encodeToString(Sample.serializer(), Sample(fps = 10, isLooping = true))

        assertEquals("""{"fps":10,"isLooping":true}""", encoded)
        assertEquals(Sample(fps = 10, isLooping = true), Json.decodeFromString(Sample.serializer(), encoded))
    }
}
