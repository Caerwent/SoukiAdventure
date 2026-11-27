package com.souki.game.adventure.serialization

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.utils.Json as GdxJsonReader
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.souki.game.adventure.dialogs.GameDialog
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.items.Chest
import com.souki.game.adventure.items.ItemCombinaison
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Differential oracle for the switch from com.badlogic.gdx.utils.Json to kotlinx.serialization.
//
// Nothing else in this project can catch a silent regression here. The compiler says nothing about what
// a field decodes to, and the game has no other test; worse, InteractionFactory catches a bad file and
// carries on, so one field reading 0 instead of 10 empties a level without any error. So every file of
// every converted family is read twice — once by gdx, once by kotlinx — and the two results are compared.
//
// gdx is the oracle. It is not kept around as a second DTO: `readValue` builds the very same Kotlin
// class, and where gdx cannot reach (the bare words in item_combinaisons.json, which gdx's readValue
// chokes on but its JsonReader tokenises), the comparison is against the JsonValue tree the raw gdx
// parser produced. Both halves ask the same question a field asks at runtime: "what does asInt/asFloat
// give for this token".
//
// These are plain JVM tests, so no libGDX backend is initialised: files are read from the source tree
// rather than through Gdx.files (AppFiles is an Android class). That is enough because only the JSON
// layer is under test — Effect.init(), which loads atlases, is deliberately never called here.
class GdxJsonParityTest {

    private val assetsRoot: File by lazy {
        val candidates = listOf(File("src/main/assets/data"), File("app/src/main/assets/data"))
        candidates.firstOrNull { it.isDirectory }
            ?: throw IllegalStateException("assets/data not found from ${File("").absolutePath}")
    }

    private fun asset(relative: String): File =
        File(assetsRoot, relative).also { assertTrue("missing asset $it", it.isFile) }

    private fun read(relative: String): String = FileHandle(asset(relative)).readString("UTF-8")

    // What each loader was configured with before the switch: gdx ignored unknown fields, and its parser
    // accepted bare words without an option (unlike kotlinx, where isLenient has to be asked for).
    private fun gdxReader(): GdxJsonReader = GdxJsonReader().apply { setIgnoreUnknownFields(true) }

    private fun gdxTree(relative: String): JsonValue = JsonReader().parse(read(relative))

    // gdx fills the same Kotlin classes the game uses, through its own parser. The result is typed as
    // List<T> so the assertions read as properties rather than as casts to Any.
    @Suppress("UNCHECKED_CAST")
    private fun <T> gdxList(relative: String, type: Class<T>): List<T> =
        gdxReader().fromJson(ArrayList::class.java, type, FileHandle(asset(relative))) as List<T>

    private fun <T : Any> kotlinx(relative: String, element: KSerializer<T>): List<T> =
        GameJson.decodeFromString(ListSerializer(element), read(relative))

    // ---- effects/effects.json : every number in the file is quoted ----

    @Test
    fun effectsMatchGdxFieldByField() {
        // effects.json quotes all of them: "particuleScale":"0.5", "distance": "2", "targetDuration":
        // "-1", "fps": "10". gdx coerced each string to the field type; FlexFloat/FlexInt must land on
        // the same number, or a spell silently stops animating. This is the same Kotlin class on both
        // sides, read by two parsers — gdx reaches it through readValue, not through a lookalike.
        val expected = gdxList("effects/effects.json", Effect::class.java)
        val actual = kotlinx("effects/effects.json", Effect.serializer())

        assertEquals("every effect in the file is loaded", expected.size, actual.size)

        for (index in 0 until actual.size) {
            val fromGdx = expected[index]
            val fromKotlinx = actual[index]

            assertEquals("id", fromGdx.id, fromKotlinx.id)
            assertEquals("atlasFile", fromGdx.atlasFile, fromKotlinx.atlasFile)
            assertEquals("particuleFile", fromGdx.particuleFile, fromKotlinx.particuleFile)
            assertEquals("particuleScale", fromGdx.particuleScale, fromKotlinx.particuleScale, 0f)
            assertEquals("distance", fromGdx.distance, fromKotlinx.distance, 0f)
            assertEquals("duration", fromGdx.duration, fromKotlinx.duration, 0f)
            assertEquals("targetState", fromGdx.targetState, fromKotlinx.targetState)
            assertEquals("targetDuration", fromGdx.targetDuration, fromKotlinx.targetDuration, 0f)
            assertEquals("description", fromGdx.description, fromKotlinx.description)
            assertEquals("sound", fromGdx.sound, fromKotlinx.sound)
            assertEquals("fps", fromGdx.fps, fromKotlinx.fps)
            assertEquals("icon", fromGdx.icon, fromKotlinx.icon)
            assertEquals("frames", fromGdx.frames, fromKotlinx.frames)
        }

        // Anchors, so a blanket 0f from a broken serializer cannot pass by matching a blanket 0f.
        val portal = actual.first { it.id == Effect.Type.PORTAL }
        assertEquals(10, portal.fps)
        assertEquals(14, portal.frames?.size)
        assertTrue("PORTAL is the animated effect and has no particle file",
            portal.particuleFile.isNullOrEmpty())

        val burn = actual.first { it.id == Effect.Type.BURN }
        assertEquals(-1f, burn.targetDuration, 0f)
        assertEquals(0.5f, burn.particuleScale, 0f)
    }

    // ---- items/item_combinaisons.json : not valid JSON, bare words only gdx parsed ----

    @Test
    fun itemCombinationsWithBareWordsMatchTheGdxParse() {
        // "item1":LanternOn with no quotes. gdx's JsonReader tokenises it, and so does kotlinx because
        // GameJson sets isLenient. gdx's object binding is not used here: it reads the raw token through
        // its own parser instead, which is the half that actually differs.
        val tree = gdxTree("items/item_combinaisons.json")
        val actual = kotlinx("items/item_combinaisons.json", ItemCombinaison.serializer())

        assertEquals("recipe count", tree.size, actual.size)

        for (index in 0 until tree.size) {
            val node = tree.get(index)
            val combination = actual[index]

            assertEquals(node.get("item1").asString(), combination.item1?.name)
            assertEquals(node.get("item2").asString(), combination.item2?.name)

            // resultItems *is* properly quoted, so one file exercises both shapes at once.
            val results = node.get("resultItems")
            assertEquals(results.size, combination.resultItems?.size ?: 0)
            for (position in 0 until results.size) {
                assertEquals(results.get(position).asString(), combination.resultItems?.get(position)?.name)
            }
        }

        assertTrue(actual.isNotEmpty())
        assertEquals("LanternOn", actual.first().item1?.name)
    }

    // ---- items/chest.json : private fields behind getters, so @SerialName had to be explicit ----

    @Test
    fun chestsMatchGdxFieldByField() {
        val expected = gdxList("items/chest.json", Chest::class.java)
        val actual = kotlinx("items/chest.json", Chest.serializer())

        assertEquals(expected.size, actual.size)

        for (index in 0 until actual.size) {
            val fromGdx = expected[index]
            val fromKotlinx = actual[index]

            assertEquals("id", fromGdx.id, fromKotlinx.id)
            assertEquals("items of ${fromGdx.id}", fromGdx.items, fromKotlinx.items)
        }

        // A specific chest, so the fields are proven to carry real content rather than all being null.
        val chest = actual.first { it.id == "desert1_chest1" }
        assertEquals(6, chest.items?.size)
        assertEquals("Oil", chest.items?.first())
    }

    // ---- dialogs/dialogs.json : gdx Array<GameDialogStep> became ArrayList ----

    @Test
    fun dialogsKeepEveryStepAndPhrase() {
        // The largest of these files (1 633 lines), and the one whose type changed: a step lost here is a
        // line of story nobody ever reads.
        val expected = gdxList("dialogs/dialogs.json", GameDialog::class.java)
        val actual = kotlinx("dialogs/dialogs.json", GameDialog.serializer())

        assertEquals("dialog count", expected.size, actual.size)

        var steps = 0
        var phrases = 0

        for (index in 0 until actual.size) {
            val fromGdx = expected[index]
            val fromKotlinx = actual[index]

            assertEquals("id", fromGdx.id, fromKotlinx.id)
            assertEquals("step count of ${fromGdx.id}",
                fromGdx.dialogs?.size, fromKotlinx.dialogs?.size)

            val gdxSteps = fromGdx.dialogs
            val kotlinxSteps = fromKotlinx.dialogs
            if (gdxSteps == null || kotlinxSteps == null) continue

            for (position in gdxSteps.indices) {
                assertEquals("speaker ${fromGdx.id}[$position]",
                    gdxSteps[position].speaker, kotlinxSteps[position].speaker)
                assertEquals("phrases ${fromGdx.id}[$position]",
                    gdxSteps[position].phrases, kotlinxSteps[position].phrases)
                steps += 1
                phrases += kotlinxSteps[position].phrases?.size ?: 0
            }
        }

        // Anchors: the file is known to carry a couple of hundred lines of story text.
        assertTrue("steps compared ($steps)", steps > 50)
        assertTrue("phrases compared ($phrases)", phrases > 100)
    }

    // ---- the traps that are not visible in the files converted so far ----

    @Test
    fun unknownKeysDoNotAbortALoadForEitherReader() {
        // gdx ran with setIgnoreUnknownFields(true) and the data relies on it: template.json carries
        // "isPersistent" while InteractionDef declares "persistence". Checked on a snippet because the
        // interaction files that carry a stray key are converted in wave 6.
        val withStrayKey = """{"id":"BURN","fps":"10","isPersistent":"false","frames":[]}"""

        val fromGdx = gdxReader().readValue(Effect::class.java, JsonReader().parse(withStrayKey))
        val fromKotlinx = GameJson.decodeFromString(Effect.serializer(), withStrayKey)

        assertEquals(fromGdx.id, fromKotlinx.id)
        assertEquals(fromGdx.fps, fromKotlinx.fps)
        assertEquals(Effect.Type.BURN, fromKotlinx.id)
        assertEquals(10, fromKotlinx.fps)
    }

    @Test
    fun everyConvertedFileTokenisesWithBothReaders() {
        // Guards the data itself: if a file is edited into something gdx can no longer read, this says so
        // instead of the game failing quietly at runtime.
        listOf(
            "effects/effects.json",
            "items/chest.json",
            "items/item_combinaisons.json",
            "dialogs/dialogs.json",
        ).forEach { relative ->
            val tree = gdxTree(relative)
            assertTrue("$relative is an array", tree.isArray)
            assertTrue("$relative is not empty", tree.size > 0)
            // kotlinx must at least tokenise the same file; the result is discarded, the point is that
            // it does not throw. No DTO is involved, so this works for a family whose classes are not
            // converted yet.
            GameJson.parseToJsonElement(read(relative))
        }
    }


    // ---- interactions/: not converted until wave 6, but the tolerance layer must already hold ----

    @Test
    fun interactionFilesAllTokeniseAndStillCarryQuotedPrimitives() {
        val directory = File(assetsRoot, "interactions")
        assertTrue("interactions directory missing", directory.isDirectory)

        val files = directory.listFiles { file -> file.extension == "json" }.orEmpty().toList()
            .sortedBy { it.name }
        assertTrue("no interaction files found", files.isNotEmpty())

        var quotedPrimitives = 0
        var totalKeys = 0
        for (file in files) {
            val text = FileHandle(file).readString("UTF-8")
            quotedPrimitives += Regex(""""(fps|isLooping|isClickable|targetDuration|distance)"\s*:\s*"""")
                .findAll(text).count()

            // gdx parses it, kotlinx parses it, and neither throws — and they agree on the number of
            // top-level keys, which is as far as the shape can be compared before wave 6 turns
            // InteractionDef/InteractionState into Kotlin classes worth comparing field by field.
            val gdxTree: JsonValue? = JsonReader().parse(text)
            assertNotNull("${file.name} parses with gdx", gdxTree)
            val kotlinxTree = GameJson.parseToJsonElement(text)
            if (gdxTree != null && gdxTree.isObject && kotlinxTree is JsonObject) {
                totalKeys += gdxTree.size
                // JsonValue has no key set to ask: its children are a linked list, each carrying a name.
                val gdxKeys = ArrayList<String>()
                for (child in gdxTree) {
                    gdxKeys.add(child.name)
                }
                assertEquals(
                    "${file.name}: same keys in both parsers",
                    gdxKeys.sorted(),
                    kotlinxTree.keys.toList().sorted()
                )
            }
        }

        // The plan counts 543 quoted primitives under interactions/. The exact count moves when the data
        // is edited, so this pins the shape of the problem rather than the number.
        assertTrue(
            "expected quoted primitives in the interaction data, found $quotedPrimitives",
            quotedPrimitives > 100
        )
        assertTrue("interaction files carry keys to compare ($totalKeys)", totalKeys > 100)
        assertNotNull(files.firstOrNull { it.name == "template.json" })
    }
}
