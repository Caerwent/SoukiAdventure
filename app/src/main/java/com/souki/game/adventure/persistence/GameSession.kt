package com.souki.game.adventure.persistence

import com.badlogic.gdx.Gdx
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Per-run state of every map and entity: opened chests, defeated monsters, solved challenges.
//
// Persisted inside Profile, so it does survive a restart; the "session" name is historical.
//
// The public API deliberately still speaks Any, because all 24 call sites are Java and move to the
// typed get/put only in a later wave. What changed is the storage. Values used to be kept as raw
// Objects and com.badlogic.gdx.utils.Json preserved their runtime type by writing the JVM class name
// and calling Class.forName on the way back. kotlinx.serialization cannot serialise an Any, so values
// cross the boundary through the closed SessionValue hierarchy and come back as they went in.
@Serializable
class GameSession {

    // map id -> entity id -> key -> value
    @Serializable(with = SessionDataSerializer::class)
    var sessionData: MutableMap<String, MutableMap<String, MutableMap<String, SessionValue>>> = mutableMapOf()

    fun getSessionDataForMapAndEntity(aMapId: String?, aEntity: String?, aKey: String?): Any? {
        val value = rawSessionValue(aMapId, aEntity, aKey) ?: return null
        return value.toJavaValue()
    }

    fun putSessionDataForMapAndEntity(aMapId: String, aEntity: String, aKey: String, aValue: Any?) {
        put(aMapId, aEntity, aKey, aValue.toSessionValue()
            ?: unexpectedValue(aMapId, aEntity, aKey, aValue))
    }

    // The typed pair, for the Kotlin call sites of wave 6c. They replace the `(Boolean)` / `(String)` /
    // `(int[][])` casts the Java callers still need: a wrong expectation becomes a compile error here
    // instead of a ClassCastException at map load. Both accept null keys the way the Any versions always
    // did, so a caller whose map or id happens to be null gets null back rather than an exception.
    inline fun <reified T : SessionValue> get(aMapId: String?, aEntity: String?, aKey: String?): T? =
        rawSessionValue(aMapId, aEntity, aKey) as? T

    fun put(aMapId: String, aEntity: String, aKey: String, aValue: SessionValue?) {
        sessionData.getOrPut(aMapId) { mutableMapOf() }
            .getOrPut(aEntity) { mutableMapOf() }[aKey] = aValue ?: SessionValue.NullValue
    }

    // The leaf as stored, or null when any key is missing — the one reading shared by the Any and the
    // typed accessor. @PublishedApi because the typed get is inline.
    @PublishedApi
    internal fun rawSessionValue(aMapId: String?, aEntity: String?, aKey: String?): SessionValue? {
        if (aMapId == null || aEntity == null || aKey == null) return null
        return sessionData[aMapId]?.get(aEntity)?.get(aKey)
    }

    // InteractionActivator and InteractionTrigger store `mCurrentState`, which is an InteractionState
    // rather than one of the kinds the rest of the code stores, and then read it back with `(String)`.
    // Under gdx that pairing could not have worked either: the leaf was written as a nested object
    // keyed by its class name, and the cast on read would have thrown ClassCastException and aborted
    // the whole profile load. Storing its text keeps the value readable instead of crashing; both call
    // sites pass the state name explicitly from the wave that converts them.
    private fun unexpectedValue(aMapId: String, aEntity: String, aKey: String, aValue: Any?): SessionValue {
        Gdx.app?.log(TAG, "Unexpected session value for $aMapId/$aEntity/$aKey: $aValue")
        return SessionValue.StringValue(aValue.toString())
    }

    companion object {

        private const val TAG = "GameSession"

        private var sSession: GameSession? = null

        @JvmStatic
        fun createNewSession() {
            sSession = GameSession()
        }

        @JvmStatic
        fun getInstance(): GameSession {
            var session = sSession
            if (session == null) {
                session = GameSession()
                sSession = session
            }
            return session
        }
    }
}

// Reads and writes sessionData as plain nested JSON objects, so a save stays readable and a new key
// never needs a migration.
private object SessionDataSerializer :
    KSerializer<MutableMap<String, MutableMap<String, MutableMap<String, SessionValue>>>> {

    // Mutable, because the maps inside it are read-modified in place by putSessionDataForMapAndEntity.
    private val delegate = MapSerializer(
        String.serializer(),
        MapSerializer(
            String.serializer(),
            MapSerializer(String.serializer(), SessionValue.serializer()),
        ),
    )

    override val descriptor: SerialDescriptor = delegate.descriptor

    @Suppress("UNCHECKED_CAST")
    override fun deserialize(decoder: Decoder): MutableMap<String, MutableMap<String, MutableMap<String, SessionValue>>> {
        // MapSerializer builds immutable maps, so each level is reboxed as a MutableMap. Copying all
        // three levels matters: the outer map alone would still hand back read-only inner maps, and
        // the first chest opened after loading a save would throw UnsupportedOperationException.
        val loaded = delegate.deserialize(decoder)
        val result = LinkedHashMap<String, MutableMap<String, MutableMap<String, SessionValue>>>(loaded.size)
        for (mapEntry in loaded.entries) {
            val entities = LinkedHashMap<String, MutableMap<String, SessionValue>>(mapEntry.value.size)
            for (entityEntry in mapEntry.value.entries) {
                entities[entityEntry.key] = LinkedHashMap(entityEntry.value)
            }
            result[mapEntry.key] = entities
        }
        return result
    }

    override fun serialize(
        encoder: Encoder,
        value: MutableMap<String, MutableMap<String, MutableMap<String, SessionValue>>>,
    ) = delegate.serialize(encoder, value)
}
