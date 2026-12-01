package com.souki.game.adventure.persistence

import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.Settings
import com.souki.game.adventure.effects.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Locks the new save format, written against the converted classes. The old gdx format is deliberately
// not supported, so there is no golden file to compare against; what this guards instead is that every
// field survives encode -> decode, which is the failure mode a renamed @SerialName would otherwise
// introduce silently.
class SaveRoundTripTest {

    private val json = kotlinx.serialization.json.Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun roundTrip(profile: Profile): Profile =
        json.decodeFromString(Profile.serializer(), json.encodeToString(Profile.serializer(), profile))

    @Test
    fun aFreshProfileRoundTripsWithAllDefaults() {
        val restored = roundTrip(Profile())

        assertEquals(Profile.GAME_MODE.MODE_NORMAL, restored.gameMode)
        assertNull(restored.selectedEffect)
        assertTrue(restored.inventory.isEmpty())
        assertTrue(restored.availableEffects.isEmpty())
        assertTrue(restored.portalCheckpoints.isEmpty())
        assertTrue(restored.mapProfiles.isEmpty())
        assertTrue(restored.questProfiles.isEmpty())
        assertNull(restored.locationProfile.mapId)
    }

    @Test
    fun aPopulatedProfileKeepsEveryField() {
        val profile = Profile().apply {
            gameMode = Profile.GAME_MODE.MODE_FINAL
            selectedEffect = Effect.Type.BURN
            inventory.add("Torch")
            foundScrolls.add("ScrollFire")
            availableEffects.add(Effect.Type.FREEZE)
            portalCheckpoints.add("east_land3:portal2")
            locationProfile = LocationProfile().apply {
                mapId = "mines5_1"
                fromMapId = "mines5"
            }
            mapProfiles["mines5_1"] = MapProfile().apply {
                items["JewelsBlue"] = arrayListOf(Vector2(1.5f, -2.25f), Vector2(0f, 0f))
            }
            questProfiles["quest_tree"] = QuestProfile().apply {
                isActivated = true
                isCompleted = false
                tasks.add(QuestTaskProfile().apply {
                    id = "quest_tree_task1"
                    isCompleted = true
                })
            }
        }

        val restored = roundTrip(profile)

        assertEquals(Profile.GAME_MODE.MODE_FINAL, restored.gameMode)
        assertEquals(Effect.Type.BURN, restored.selectedEffect)
        assertEquals(arrayListOf("Torch"), restored.inventory)
        assertEquals(arrayListOf("ScrollFire"), restored.foundScrolls)
        assertEquals(arrayListOf(Effect.Type.FREEZE), restored.availableEffects)
        assertEquals(arrayListOf("east_land3:portal2"), restored.portalCheckpoints)
        assertEquals("mines5_1", restored.locationProfile.mapId)
        assertEquals("mines5", restored.locationProfile.fromMapId)

        val positions = restored.mapProfiles.getValue("mines5_1").items.getValue("JewelsBlue")
        assertEquals(2, positions.size)
        // The custom Vector2 serializer must keep both components and their float precision.
        assertEquals(1.5f, positions[0].x, 0f)
        assertEquals(-2.25f, positions[0].y, 0f)
        assertEquals(Vector2(0f, 0f), positions[1])

        val quest = restored.questProfiles.getValue("quest_tree")
        assertTrue(quest.isActivated)
        assertEquals(false, quest.isCompleted)
        assertEquals("quest_tree_task1", quest.tasks[0].id)
        assertTrue(quest.tasks[0].isCompleted)
    }

    @Test
    fun everyFieldIsWrittenEvenWhenItStillHoldsItsDefault() {
        // encodeDefaults is required: without it a brand new profile would serialise to almost nothing,
        // and `musicActivated = true` or `gameMode = MODE_NORMAL` would silently vanish from the save.
        val encoded = json.encodeToString(Profile.serializer(), Profile())

        assertTrue(encoded, encoded.contains("gameMode"))
        assertTrue(encoded, encoded.contains("MODE_NORMAL"))
        assertTrue(encoded, encoded.contains("availableEffects"))
        assertTrue(encoded, encoded.contains("persistentGameSession"))
    }

    @Test
    fun settingsKeepTheirFourKeysWithoutJvmField() {
        // settings.json is the one file the app re-reads after an upgrade, so its four keys are pinned
        // literally. Wave 8 dropped @JvmField from them once AssetsUtility stopped being Java, and
        // "does kotlinx still write these keys when the property has no backing Java field" is exactly
        // the question a build cannot answer — hence this test rather than a look at the code.
        val settings = Settings().apply {
            musicVolume = 42F
            musicActivated = false
            language = "fr"
            countryCode = "FR"
        }

        val encoded = json.encodeToString(Settings.serializer(), settings)
        listOf("musicVolume", "musicActivated", "language", "countryCode").forEach { key ->
            assertTrue("$key vanished from settings.json: $encoded", encoded.contains("\"$key\""))
        }
        assertTrue(encoded, encoded.contains("42.0"))
        assertTrue(encoded, encoded.contains("\"fr\""))

        val restored = json.decodeFromString(Settings.serializer(), encoded)
        assertEquals(42F, restored.musicVolume, 0f)
        assertEquals(false, restored.musicActivated)
        assertEquals("fr", restored.language)
        assertEquals("FR", restored.countryCode)

        // A language never chosen must stay absent-or-null rather than the string "null": AssetsUtility
        // tests both forms, and the file the Java wrote had "language":null in it.
        val fresh = json.encodeToString(Settings.serializer(), Settings())
        val freshRestored = json.decodeFromString(Settings.serializer(), fresh)
        assertNull(freshRestored.language)
        assertNull(freshRestored.countryCode)
    }

    @Test
    fun theSaveUsesReadableNestedObjectsNotClassNames() {
        // The old format wrote "t": "int[][]" and resolved it with Class.forName. The new one must not.
        val profile = Profile().apply {
            persistentGameSession.put("forest1", "puzzle1", "state", SessionValue.StringValue("IDLE"))
            persistentGameSession.put("forest1", "puzzle1", "solved", SessionValue.BoolValue(true))
        }

        val encoded = json.encodeToString(Profile.serializer(), profile)

        assertTrue(encoded, encoded.contains("forest1"))
        assertTrue(encoded, encoded.contains("puzzle1"))
        assertTrue("the old class-name tag leaked into the format: $encoded", !encoded.contains("\"t\""))
        assertTrue("the old value tag leaked into the format: $encoded", !encoded.contains("int[][]"))

        val restored = roundTrip(profile)
        // Typed reads now that every caller speaks SessionValue: the String? and Boolean? the old Any API
        // handed back would have needed a cast here, and a wrong expectation would only fail at runtime.
        assertEquals(
            "IDLE",
            restored.persistentGameSession
                .get<SessionValue.StringValue>("forest1", "puzzle1", "state")?.value,
        )
        assertEquals(
            true,
            restored.persistentGameSession
                .get<SessionValue.BoolValue>("forest1", "puzzle1", "solved")?.value,
        )
        // A key never stored must stay distinguishable from one stored as null.
        assertNull(
            restored.persistentGameSession
                .get<SessionValue.StringValue>("forest1", "puzzle1", "absent")?.value,
        )
    }

    // Wave 9 removes the @JvmField annotations that the persistence DTOs still carry. The annotation is
    // irrelevant to the emitted keys (verified by probe: the same JSON comes out with and without it),
    // but the *property name* is exactly the key, and PersistenceProvider deletes a save it cannot read.
    // A renamed property therefore does not crash — it silently erases the player's game. This pins every
    // key to the literal string a real save.json carries on the device, with a populated Profile: an empty
    // one would encode {} and prove nothing, which is how the first version of wave 9's probe misled.
    @Test
    fun theSaveKeepsEveryKeyThatRealSavesCarry() {
        val profile = Profile().apply {
            inventory.add("Torch")
            foundScrolls.add("ScrollFire")
            selectedEffect = Effect.Type.BURN
            availableEffects.add(Effect.Type.FREEZE)
            portalCheckpoints.add("east_land3:portal2")
            gameMode = Profile.GAME_MODE.MODE_NORMAL
            locationProfile = LocationProfile().apply {
                mapId = "village"
                fromMapId = "home"
            }
            mapProfiles["home"] = MapProfile().apply {
                items["JewelsBlue"] = arrayListOf(Vector2(1.5f, -2.25f))
            }
            questProfiles["quest_start"] = QuestProfile().apply {
                isActivated = true
                isCompleted = true
                tasks.add(QuestTaskProfile().apply {
                    id = "quest_start_task1"
                    isCompleted = true
                })
            }
            persistentGameSession.put("village", "carriage", "dialog_id", SessionValue.StringValue(null))
        }

        // encodeDefaults stays off here, as in PersistenceProvider, so only populated fields are written.
        val encoded = json.encodeToString(Profile.serializer(), profile)
        val root = json.parseToJsonElement(encoded) as kotlinx.serialization.json.JsonObject

        // Top level. `maps`/`quests`/`location` come from @SerialName, not from the property name, so a
        // rename that drops the annotation would change these three keys and strand every existing save.
        listOf(
            "maps", "inventory", "foundScrolls", "quests", "location",
            "selectedEffect", "availableEffects", "persistentGameSession",
            "portalCheckpoints", "gameMode",
        ).forEach { key ->
            assertTrue("top-level key '$key' vanished from save.json: $encoded", root.containsKey(key))
        }

        // Nested, one level down. `items` is MapProfile's only key; `isActivated`/`isCompleted`/`tasks` are
        // QuestProfile's; `id`/`isCompleted` are QuestTaskProfile's.
        fun objAt(path: List<String>): kotlinx.serialization.json.JsonObject {
            var node: kotlinx.serialization.json.JsonElement = root
            for (step in path) {
                node = (node as kotlinx.serialization.json.JsonObject)[step]
                    ?: throw AssertionError("missing path $path in $encoded")
            }
            return node as kotlinx.serialization.json.JsonObject
        }

        objAt(listOf("maps", "home")).let { assertTrue("MapProfile.items vanished: $it", it.containsKey("items")) }
        objAt(listOf("quests", "quest_start")).let { quest ->
            listOf("isActivated", "isCompleted", "tasks").forEach { key ->
                assertTrue("QuestProfile.$key vanished: $quest", quest.containsKey(key))
            }
        }
        (objAt(listOf("quests", "quest_start"))["tasks"] as kotlinx.serialization.json.JsonArray)
            .let { tasks ->
                val task = tasks[0] as kotlinx.serialization.json.JsonObject
                listOf("id", "isCompleted").forEach { key ->
                    assertTrue("QuestTaskProfile.$key vanished: $task", task.containsKey(key))
                }
            }

        // LocationProfile.mapId — spelled mapId, NOT map_id. It reads like a leftover from the old mMapId
        // field and invites a "cleanup" rename; that rename is exactly what would silently wipe the
        // player's position on the next load. Pinned on purpose.
        objAt(listOf("location")).let { location ->
            listOf("mapId", "fromMapId").forEach { key ->
                assertTrue("LocationProfile.$key vanished: $location", location.containsKey(key))
            }
        }

        // The null dialog leaf still survives, alongside the key locks (wave 8's regression).
        assertEquals(
            null,
            roundTrip(profile).persistentGameSession
                .get<SessionValue.StringValue>("village", "carriage", "dialog_id")?.value,
        )
    }

    // Regression for the crash that wave 8's in-game run revealed: leaving a map ran
    // GameScreen.releaseMap -> GameMap.destroy -> Interaction.destroy -> saveInPersistence, and
    // InteractionNPC forced its dialogue id non-null. An NPC whose Tiled object carries no `dialogId`
    // is a ordinary case — the Java wrote that null into the session as a JSON null leaf. Forcing the
    // leaf types non-null at construction pushed the null check out of `put` (where it is free) onto
    // the call site as a `!!`, which killed the GLThread.
    @Test
    fun aNullSessionValueSurvivesTheSave() {
        val profile = Profile()
        // Exactly what InteractionNPC.saveInPersistence writes for a dialogue-less NPC, and what the
        // state-bearing interactions now write for an interaction that never entered a state.
        profile.persistentGameSession.put("forest1", "npc1", "dialog_id", SessionValue.StringValue(null))
        profile.persistentGameSession.put("forest1", "portal1", "state", SessionValue.StringValue(null))
        profile.persistentGameSession.put("forest1", "chest1", "is_open", SessionValue.BoolValue(null))

        val restored = roundTrip(profile)

        // The leaf survives as a stored null: `get` finds it and hands back a null value, so
        // "stored as null" stays distinguishable from "never stored" (the Absent key below).
        assertEquals(
            null,
            restored.persistentGameSession
                .get<SessionValue.StringValue>("forest1", "npc1", "dialog_id")?.value,
        )
        assertEquals(
            null,
            restored.persistentGameSession
                .get<SessionValue.BoolValue>("forest1", "chest1", "is_open")?.value,
        )
        assertNull(
            restored.persistentGameSession
                .get<SessionValue.StringValue>("forest1", "npc1", "Absent"),
        )
    }
}
