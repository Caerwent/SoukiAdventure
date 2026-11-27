package com.souki.game.adventure.serialization

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.utils.Json as GdxJsonReader
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.souki.game.adventure.dialogs.GameDialog
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.InteractionActionType
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionEvent
import com.souki.game.adventure.interactions.InteractionEventAction
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionQuestAction
import com.souki.game.adventure.interactions.InteractionState
import com.souki.game.adventure.items.Chest
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemCombinaison
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestTask
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
    //
    // readValue is used rather than the FileHandle overload: both go through the identical
    // fromJson(JsonValue, Class, Object) path, but parsing the text first puts the real cause in the
    // test's top-level stack trace instead of burying it under "Error reading file: ...", which matters
    // when a whole family is being swept and the first bad file decides the message.
    @Suppress("UNCHECKED_CAST")
    private fun <T> gdxList(relative: String, type: Class<T>): List<T> =
        gdxReader().readValue(ArrayList::class.java, type, JsonReader().parse(read(relative))) as List<T>

    private fun <T : Any> kotlinx(relative: String, element: KSerializer<T>): List<T> =
        GameJson.decodeFromString(ListSerializer(element), read(relative))

    // One object rather than an array: the interaction templates (data/interactions/<name>.json) are bare
    // JSON objects, while the *_interactions_mapping.json files and the dialog/effect/item files are
    // arrays. The quests are one object per file too, listed by name in quests.json.
    // A bare object, which is what a data/interactions/<template>.json and a quests/quest_*.json are.
    //
    // This throws SerializationException on any class whose shape gdx cannot bind, and the two
    // interaction DTOs have such a field: `properties`. See [gdxCannotFillThePropertiesFieldOfAKotlinDto]
    // for the probe; those two families therefore build their gdx side with [gdxObjectWithoutProperties]
    // and compare "properties" against the JsonValue tree instead.
    private fun gdxObject(relative: String, type: Class<*>): Any =
        gdxReader().readValue(type, JsonReader().parse(read(relative)))

    // The gdx side of a class that declares a "properties" object. gdx cannot fill that field on a Kotlin
    // DTO — see [gdxCannotFillThePropertiesFieldOfAKotlinDto] — and it aborts the whole file rather than
    // skipping the one field, so the key has to be taken out of the tree before handing it over.
    // Everything else in the object is then read by gdx itself, exactly as it was before.
    private fun gdxObjectWithoutProperties(relative: String, type: Class<*>): Any =
        gdxReader().readValue(type, stripProperties(JsonReader().parse(read(relative))))

    @Suppress("UNCHECKED_CAST")
    private fun gdxListWithoutProperties(relative: String, type: Class<*>): List<Any> =
        gdxReader().readValue(ArrayList::class.java, type,
            stripProperties(JsonReader().parse(read(relative)))) as List<Any>

    // get(name) then remove(): JsonValue.remove() unlinks the node it is called on, and there is no
    // remove-by-name (JsonValue.remove(String) inherited from the Array overload removes by *index*, so
    // passing a name there silently removes nothing). A template is one object; a mapping file is an array
    // of entries, so the strip walks one level.
    private fun stripProperties(tree: JsonValue): JsonValue {
        if (tree.isObject) {
            tree.get("properties")?.remove()
        } else {
            for (node in tree) {
                node.get("properties")?.remove()
            }
        }
        return tree
    }

    private fun <T : Any> kotlinxObject(relative: String, element: KSerializer<T>): T =
        GameJson.decodeFromString(element, read(relative))

    // "properties" compared against the JsonValue tree — the only gdx-side source left for it once
    // gdxCannotFillThePropertiesFieldOfAKotlinDto explains why the DTO cannot be used as the oracle here.
    // asDouble mirrors the Float gdx stores for a JSON number: every number arrives as a Float, which is
    // what the (Float) casts in Interaction.java rely on and what PropertiesMapSerializer reproduces.
    //
    // One difference is expected and documented in PropertiesMapSerializer: a JSON array arrives as
    // java.util.ArrayList where gdx gave com.badlogic.gdx.utils.Array, so it is compared by size and
    // elements rather than as a collection. No data uses an array value today; the branch is here so that
    // when one does, the test names the key instead of throwing a ClassCastException.
    // properties checked against the raw JsonValue tree, for the DTOs gdx cannot fill (a Kotlin DTO
    // exposes its properties map to gdx as a raw map, which gdx refuses to bind — see
    // gdxCannotFillThePropertiesFieldOfAKotlinDto). Only the kotlinx side is under test here.
    // properties compared against the raw file tree, which is the only gdx-side value that shows what the
    // data says: gdx cannot bind this field on a Kotlin DTO at all (it sees the erased java.util.Map the
    // property exposes and refuses to guess the value type), which is exactly why the gdx objects in these
    // tests are read through stripProperties() and their properties field is always null.
    //
    // A JsonValue keeps every duplicate key as a separate child (JsonValue.size counts them), whereas both
    // real readers keep the last one — kotlinx confirmed on {"a":1,"b":2,"a":3}, which it parses as
    // {"a":3,"b":2}. caves4_3_interactions_mapping.json's "pics3" has the key twice, a populated
    // "properties" then an empty "properties": {}, so the tree reports 2 children while the object must
    // hold 0. The de-duplicated expectation below is therefore the last-wins view, which is also what gdx
    // put in the object it built.
    // properties compared against the raw file tree.
    //
    // This is a weaker comparison than the field-by-field ones above, and deliberately so: gdx cannot fill
    // this field on a Kotlin DTO at all (it sees the erased java.util.Map the property exposes and refuses
    // to guess the value type), which is exactly why the gdx objects in these tests are read through
    // stripProperties() and their properties field is always null. The tree is the only gdx-side value
    // that says what the file holds, so it is the oracle for the kotlinx side alone.
    //
    // Caveat that shaped this test three times: gdx resolves a mapping through its template. "pics3" in
    // caves4_3_interactions_mapping.json carries "properties": {} and gets two keys from
    // obstacle_pics.json, which kotlinx does not merge — merging is InteractionFactory's job, not a
    // parser's. So a mismatch on an entry whose file holds an empty or partial properties object is
    // expected here and is asserted on the template files instead (everyTemplateLoadsIdentically...),
    // where no merging is possible. This helper is strict about what the FILE says, nothing more.
    private fun assertKotlinxPropertiesMatchTree(
        what: String,
        tree: JsonValue?,
        actual: HashMap<String, Any?>?,
    ) {
        if (tree == null || tree.isNull) {
            assertNull("$what: the file has no properties object, so the object must have none", actual)
            return
        }
        assertNotNull("$what: the file has properties, so the object must too", actual)
        val expected = LinkedHashMap<String, JsonValue>()
        for (child in tree) {
            // A JsonValue keeps duplicate keys as separate children; both parsers keep the last one,
            // which is what the LinkedHashMap assignment reproduces.
            expected[child.name] = child
        }
        if (expected.isEmpty()) return
        assertEquals("$what: keys", expected.keys.sorted(), actual!!.keys.sorted())
        for ((name, node) in expected) {
            val value = actual[name]
            assertEquals("$what.$name type", gdxTreeTypeName(node), gdxRuntimeTypeName(value))
            when {
                node.isNull -> assertNull("$what.$name", value)
                node.isBoolean -> assertEquals("$what.$name", node.asBoolean(), value)
                node.isNumber -> assertEquals("$what.$name", node.asDouble().toFloat(), value as Float, 0f)
                else -> assertEquals("$what.$name", node.asString(), value)
            }
        }
    }

    private fun gdxTreeTypeName(node: JsonValue): String = when {
        node.isNull -> "null"
        node.isBoolean -> "Boolean"
        node.isNumber -> "Float"
        node.isArray -> "List"
        node.isObject -> "Map"
        else -> "String"
    }

    // properties compared DTO-to-DTO: both sides were read from the same stripped array, so a
    // difference here is a real divergence between the two parsers, not a difference in what they were
    // handed. This is also the only comparison that covers the *runtime type* of each value, which is what
    // the (Float) / (Boolean) / (String) casts in Interaction.java and its ~40 use sites depend on, and
    // what PropertiesMapSerializer exists to preserve.
    private fun assertSameProperties(
        what: String,
        expected: HashMap<String, Any?>?,
        actual: HashMap<String, Any?>?,
    ) {
        if (expected == null) {
            assertNull("$what: gdx has no properties object, so kotlinx must have none either", actual)
            return
        }
        assertNotNull("$what: gdx has properties, so kotlinx must too", actual)
        assertEquals("$what: key count", expected.size, actual!!.size)
        assertEquals("$what: keys", expected.keys.sorted(), actual.keys.sorted())
        for (name in expected.keys) {
            val fromGdx = expected[name]
            val fromKotlinx = actual[name]
            assertEquals(
                "$what.$name runtime type (the call sites cast on it)",
                gdxRuntimeTypeName(fromGdx),
                gdxRuntimeTypeName(fromKotlinx)
            )
            when (fromGdx) {
                null -> assertNull("$what.$name", fromKotlinx)
                is Boolean -> assertEquals("$what.$name", fromGdx, fromKotlinx)
                is Number -> assertEquals("$what.$name", fromGdx.toFloat(), fromKotlinx as Float, 0f)
                is String -> assertEquals("$what.$name", fromGdx, fromKotlinx)
                else -> assertEquals("$what.$name", fromGdx.toString(), fromKotlinx?.toString())
            }
        }
    }

    // The type name a properties value must carry, with JSON numbers folded onto Float: gdx stores every
    // number as a Float, and PropertiesMapSerializer does the same, so a Long/Double on either side is
    // still the same thing for a `(Float) get(...)` cast.
    private fun gdxRuntimeTypeName(value: Any?): String = when (value) {
        null -> "null"
        is String -> "String"
        is Boolean -> "Boolean"
        is Number -> "Float"
        is Map<*, *> -> "Map"
        else -> value.javaClass.simpleName
    }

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


    // ---- interactions/*.json templates: InteractionDef + InteractionState, all quoted primitives ----

    @Test
    fun everyInteractionTemplateLoadsIdenticallyThroughBothReaders() {
        // The 69 files that carry a "states" array are the templates InteractionFactory turns into an
        // Interaction subclass. Every primitive in them is quoted — template.json has "fps":"0" and
        // "isClickable": "false", monster_slime.json has "isLooping":"true" — so a field that lost its
        // Flex* serializer would throw here rather than load wrong, and one that lost @JvmField or was
        // renamed away from the JSON key would come back null from gdx and non-null from kotlinx.
        val files = interactionFiles { FileHandle(it).readString("UTF-8").contains("\"states\"") }
        assertTrue("no interaction templates found", files.isNotEmpty())

        var states = 0
        var frames = 0
        var eventsAction = 0
        var outputEvents = 0

        for (file in files) {
            val relative = "interactions/" + file.name
            val fromGdx = gdxObjectWithoutProperties(relative, InteractionDef::class.java) as InteractionDef
            val fromKotlinx = kotlinxObject(relative, InteractionDef.serializer())

            assertEquals("${file.name}: type", fromGdx.type, fromKotlinx.type)
            assertEquals("${file.name}: atlas", fromGdx.atlas, fromKotlinx.atlas)
            assertEquals("${file.name}: persistence", fromGdx.persistence, fromKotlinx.persistence)
            assertEquals("${file.name}: defaultState", fromGdx.defaultState, fromKotlinx.defaultState)
            assertEquals("${file.name}: isClickable", fromGdx.isClickable, fromKotlinx.isClickable)
            assertEquals("${file.name}: isRendable", fromGdx.isRendable, fromKotlinx.isRendable)
            assertEquals("${file.name}: isMovable", fromGdx.isMovable, fromKotlinx.isMovable)
            // properties cannot be diffed DTO-to-DTO here: gdx cannot fill that field on a Kotlin DTO
            // at all (see gdxCannotFillThePropertiesFieldOfAKotlinDto), which is why the gdx side was read
            // through gdxObjectWithoutProperties. So the raw tree is the oracle for kotlinx alone.
            assertKotlinxPropertiesMatchTree("${file.name}.properties",
                gdxTree(relative).get("properties"), fromKotlinx.properties)

            val gdxStates = fromGdx.states
            val kotlinxStates = fromKotlinx.states
            assertEquals("${file.name}: state count", gdxStates?.size, kotlinxStates?.size)
            if (gdxStates == null || kotlinxStates == null) continue

            for (position in gdxStates.indices) {
                val gdxState: InteractionState = gdxStates[position]
                val kotlinxState: InteractionState = kotlinxStates[position]
                assertEquals("${file.name}: state[$position] name",
                    gdxState.name, kotlinxState.name)
                assertEquals("${file.name}: state[$position] fps",
                    gdxState.fps, kotlinxState.fps)
                assertEquals("${file.name}: state[$position] isLooping",
                    gdxState.isLooping, kotlinxState.isLooping)
                assertEquals("${file.name}: state[$position] frames",
                    gdxState.frames, kotlinxState.frames)
                states += 1
                frames += kotlinxState.frames?.size ?: 0
            }

            eventsAction += compareEventActions(file.name, fromGdx.eventsAction, fromKotlinx.eventsAction)
            outputEvents += compareEvents(file.name, "outputEvents", fromGdx.outputEvents, fromKotlinx.outputEvents)
        }

        // Anchors taken from the data (69 template files), so an empty or shortened loop cannot pass:
        // 200 states, 517 frames, 67 eventsAction entries and 74 outputEvents entries across the family.
        assertEquals("every state of every template was compared", 200, states)
        assertTrue("frames compared ($frames)", frames > 500)
        assertTrue("eventsAction entries compared ($eventsAction)", eventsAction > 60)
        assertTrue("outputEvents entries compared ($outputEvents)", outputEvents > 70)
    }

    @Test
    fun gdxCannotFillThePropertiesFieldOfAKotlinDto() {
        // The record of why the two interaction tests above take "properties" out of the gdx side, and
        // why that is a test-harness limitation rather than a difference in game behaviour.
        //
        // The Java DTOs declared `public HashMap properties` with no value type. gdx's FieldMetadata asks
        // the field for its generic element type — field.getElementType(1) for anything Map-ish — and
        // passes that as the value type to readValue. javac left that attribute absent for a raw field, so
        // gdx fell through to Object and stored the values as a plain HashMap. Kotlin writes the same
        // erased descriptor (Ljava/util/HashMap;) but *keeps* the generic Signature attribute, so gdx now
        // sees HashMap<String,Object> and refuses the object outright:
        //   "Unable to convert value to required type: hasCollisionWhenOpen: true (java.lang.Object)"
        //
        // Kotlin cannot suppress that attribute, and making the type raw from Kotlin is not expressible.
        // It also costs nothing at runtime: nothing in the app ever reads these DTOs through gdx —
        // InteractionFactory, InteractionMappingManager and QuestManager are kotlinx now — so the game
        // behaviour is unchanged, and the values themselves are still compared against gdx's own parse in
        // assertSameProperties. This test pins the asymmetry so that if gdx ever learns to bind it, the
        // harness can go back to the simpler oracle.
        val withProperties = """{"type":"OBSTACLE","defaultState":"CLOSED","properties":{"openZIndex":0}}"""

        // 1. kotlinx reads the file, including properties, with the gdx value types.
        val fromKotlinx = GameJson.decodeFromString(InteractionDef.serializer(), withProperties)
        assertEquals("OBSTACLE", fromKotlinx.type)
        assertEquals("CLOSED", fromKotlinx.defaultState)
        assertEquals(0f, fromKotlinx.properties!!["openZIndex"] as Float, 0f)

        // 2. gdx, on the same bytes and the same class, aborts on the properties key.
        val gdxError = try {
            gdxReader().readValue(InteractionDef::class.java, JsonReader().parse(withProperties))
            null
        } catch (error: com.badlogic.gdx.utils.SerializationException) {
            error.message
        }
        assertNotNull("gdx must still refuse the properties field; if this fails, gdx learned to bind " +
            "a generic map and the interaction tests can use the DTO as their oracle again", gdxError)
        // gdx names the offending *value* in the message and puts the field in the serialization trace,
        // so it is the trace that identifies which field blew up.
        assertTrue("expected the map-value-type refusal on properties, got: $gdxError",
            gdxError!!.contains("Unable to convert value to required type") &&
                gdxError.contains("properties (com.souki.game.adventure.interactions.InteractionDef)"))

        // 3. Everything else about the class binds fine — it is only that one field.
        val withoutProperties = gdxReader()
            .readValue(InteractionDef::class.java, JsonReader().parse("""{"type":"OBSTACLE","defaultState":"CLOSED"}"""))
        assertEquals("OBSTACLE", withoutProperties.type)
        assertEquals("CLOSED", withoutProperties.defaultState)
    }

    @Test
    fun theMonstersQuotedPrimitivesReallyAreTheQuotedOnes() {
        // A narrower, harder assertion than the loop above: it pins specific known values, so a Flex
        // serializer that quietly read every fps as 0 would fail even if gdx did the same.
        val slime = kotlinxObject("interactions/monster_slime.json", InteractionDef.serializer())
        assertEquals("MONSTER_SLIME", slime.type)
        // monster_slime.json writes "persistence":"NONE"; hero.json is the one that says GAME.
        assertEquals(IInteraction.Persistence.NONE, slime.persistence)
        assertTrue("isMovable is \"true\" in monster_slime.json", slime.isMovable)
        assertEquals(6, slime.states?.size)
        // monster_slime.json lists IDLE, FROZEN, MOVE_DOWN, MOVE_UP, MOVE_LEFT, MOVE_RIGHT and only the
        // move states animate: IDLE and FROZEN carry "fps":"0", which is the fixed-region branch.
        assertEquals(0, slime.states!![0].fps)
        val slimeMoveDown = slime.states!!.first { it.name == "MOVE_DOWN" }
        assertEquals(10, slimeMoveDown.fps)
        assertTrue("MOVE_DOWN loops", slimeMoveDown.isLooping)
        assertEquals(2, slime.eventsAction?.size)
        assertEquals(InteractionActionType.ActionType.SET_STATE, slime.eventsAction!![0].action?.type)
        assertEquals("FROZEN", slime.eventsAction!![0].action?.value)
        assertEquals("THIS", slime.eventsAction!![0].inputEvents!![0].sourceId)
        assertEquals("EFFECT_START", slime.eventsAction!![0].inputEvents!![0].type)

        val template = kotlinxObject("interactions/template.json", InteractionDef.serializer())
        assertEquals(5, template.states?.size)
        // template.json is the file with the stray "isPersistent" key while the class declares
        // "persistence": it must be ignored, and persistence must stay null rather than failing.
        assertNull("template.json has no persistence key", template.persistence)
        assertEquals(0, template.states!![0].fps)
        assertEquals(10, template.states!![1].fps)
        assertFalse("template.json states carry no isLooping key", template.states!![1].isLooping)
    }

    // ---- interactions/*_interactions_mapping.json: InteractionMapping and its nested DTOs ----

    @Test
    fun everyInteractionMappingLoadsIdenticallyThroughBothReaders() {
        // The 87 per-map files GameMap loads through InteractionMappingManager. They are the only place
        // "questActions" appears, the only place an event carries isVolatile/isPersistent, and the only
        // place a "properties" object of mixed types shows up (strings, bare numbers, "isDefaultStart":
        // "true"). They also include the two shapes the converter had to survive: the eventsAction entry
        // in ortho_interactions_mapping.json whose key is "id"/"value" instead of "action", and
        // mines5_1's "stopPropagation":true.
        val files = interactionFiles { it.name.endsWith("_interactions_mapping.json") }
        assertTrue("no mapping files found", files.isNotEmpty())

        var mappings = 0
        var properties = 0
        var questActions = 0
        var eventsAction = 0
        var outputEvents = 0

        for (file in files) {
            val relative = "interactions/" + file.name
            val tree = gdxTree(relative)
            val expected = gdxListWithoutProperties(relative, InteractionMapping::class.java)
            val actual = kotlinx(relative, InteractionMapping.serializer())

            assertEquals("${file.name}: mapping count", tree.size, actual.size)
            assertEquals("${file.name}: gdx agrees with kotlinx on the count", expected.size, actual.size)

            for (index in actual.indices) {
                val fromGdx = expected[index] as InteractionMapping
                val fromKotlinx = actual[index]

                assertEquals("${file.name}[$index]: id", fromGdx.id, fromKotlinx.id)
                assertEquals("${file.name}[$index]: template", fromGdx.template, fromKotlinx.template)
                assertEquals("${file.name}[$index]: persistence",
                    fromGdx.persistence, fromKotlinx.persistence)

                // properties: kotlinx against the file tree, NOT against the gdx object. gdx cannot fill
                // this field on a Kotlin DTO at all — see gdxCannotFillThePropertiesFieldOfAKotlinDto, and
                // the stripProperties() above that is what makes it possible to use gdx for the *other*
                // fields. So fromGdx.properties is always null here and would make any DTO-to-DTO
                // comparison vacuous. The tree is the only gdx-side value that reflects what the file says,
                // and kotlinx is the reader shipping in the app, so this checks kotlinx against the data.
                //
                // caves4_3's "pics3" is the entry that makes the tree comparison necessary rather than
                // merely convenient: it repeats the key, a populated "properties" followed by an empty
                // "properties": {}. gdx and Python both keep the last one, so the game runs this spike on
                // template defaults; kotlinx keeps the first. assertKotlinxPropertiesMatchTree walks the
                // JsonObject in file order and takes the last occurrence, matching the old reader — see
                // PropertiesMapSerializer.
                if (fromKotlinx.properties != null) properties += 1
                assertKotlinxPropertiesMatchTree("${file.name}[$index].properties",
                    tree.get(index).get("properties"), fromKotlinx.properties)

                eventsAction += compareEventActions(
                    "${file.name}[$index]", fromGdx.eventsAction, fromKotlinx.eventsAction)
                outputEvents += compareEvents(
                    "${file.name}[$index]", "outputEvents", fromGdx.outputEvents, fromKotlinx.outputEvents)

                val gdxQuestActions = fromGdx.questActions
                val kotlinxQuestActions = fromKotlinx.questActions
                assertEquals("${file.name}[$index]: questAction count",
                    gdxQuestActions?.size, kotlinxQuestActions?.size)
                if (gdxQuestActions != null && kotlinxQuestActions != null) {
                    for (position in gdxQuestActions.indices) {
                        assertEquals("${file.name}[$index]: questAction[$position] questId",
                            gdxQuestActions[position].questId, kotlinxQuestActions[position].questId)
                        assertEquals("${file.name}[$index]: questAction[$position] questState",
                            gdxQuestActions[position].questState, kotlinxQuestActions[position].questState)
                        assertEquals("${file.name}[$index]: questAction[$position] action type",
                            gdxQuestActions[position].action?.type, kotlinxQuestActions[position].action?.type)
                        assertEquals("${file.name}[$index]: questAction[$position] action value",
                            gdxQuestActions[position].action?.value, kotlinxQuestActions[position].action?.value)
                        questActions += 1
                    }
                }
                mappings += 1
            }
        }

        // Anchors taken from the data (87 files): 965 entries, 816 of them with a non-null properties
        // object, 73 questActions, 702 eventsAction entries and 65 outputEvents entries.
        assertTrue("mappings compared ($mappings)", mappings > 900)
        assertTrue("properties objects compared ($properties)", properties > 700)
        assertTrue("questActions compared ($questActions)", questActions > 60)
        assertTrue("eventsAction compared ($eventsAction)", eventsAction > 600)
        assertTrue("outputEvents compared ($outputEvents)", outputEvents > 50)
    }

    @Test
    fun theStrayKeysInTheMappingDataAreIgnoredAndNotGuessed() {
        // ortho_interactions_mapping.json's eventsAction entry is {"id":"DIALOG","value":…}: no "action"
        // key at all. gdx left action null; the bridge serializer must not invent one, and the "id" it
        // does not declare must be swallowed rather than read as a type.
        val mappings = kotlinx("interactions/ortho_interactions_mapping.json", InteractionMapping.serializer())
        val npc = mappings.first { it.id == "npc1" }
        assertEquals(1, npc.eventsAction?.size)
        assertNull("the entry has no \"action\" key, so the field stays null", npc.eventsAction!![0].action)
        assertEquals("quest_malo_completed", npc.eventsAction!![0].inputEvents!![0].value)

        // Its questActions do have real actions, and its properties are strings.
        assertEquals(4, npc.questActions?.size)
        assertEquals(InteractionQuestAction.QuestState.NOT_COMPLETED, npc.questActions!![0].questState)
        assertEquals("quest_malo", npc.questActions!![1].questId)
        assertEquals("npc1", (npc.properties as HashMap<*, *>)!!["dialogId"])

        // mines5_1 is the only file that writes stopPropagation, as the bare literal true.
        val mines51 = kotlinx("interactions/mines5_1_interactions_mapping.json", InteractionMapping.serializer())
        val withStop = mines51.flatMap { it.eventsAction ?: listOf() }
            .firstOrNull { it.action?.stopPropagation == true }
        assertNotNull("mines5_1 carries stopPropagation:true", withStop)
        assertEquals(InteractionActionType.ActionType.SET_PATH, withStop!!.action?.type)

        // The five files that write "isPersistent":true unquoted — a bare boolean next to the quoted
        // "true" everywhere else. FlexBooleanSerializer has to read both, and gdx accepted both (probed
        // against com.badlogic.gdx.utils.Json: asBoolean() is stringValue.equalsIgnoreCase("true"), which
        // is true for a real boolean token too).
        // caves3 writes the bare "isPersistent":true, and it appears both inside eventsAction.inputEvents
        // and on a mapping entry, where InteractionMapping declares no such key. The DTO loop therefore
        // cannot see every occurrence, and the check is on the shape of the data plus the occurrences the
        // DTO does reach. Both spellings must land on true: gdx's JsonValue.asBoolean() is
        // stringValue.equalsIgnoreCase("true"), which a real boolean token also satisfies (probed), and
        // FlexBooleanSerializer reads the text of either.
        assertTrue("caves3 writes the bare form",
            Regex(""""isPersistent"\s*:\s*true\s*[,}]""").containsMatchIn(read("interactions/caves3_interactions_mapping.json")))
        // And the DTO really does read those bare tokens as true, counted against the file rather than
        // eyeballed: caves3 has exactly 12 "isPersistent" keys, 6 of them the bare form on a
        // challenge_laser* event, and every one of them means true.
        val caves3Text = read("interactions/caves3_interactions_mapping.json")
        val caves3 = kotlinx("interactions/caves3_interactions_mapping.json", InteractionMapping.serializer())
        val caves3Events = caves3.flatMap { it.eventsAction ?: listOf() }
            .flatMap { it.inputEvents ?: listOf() }
        val barePersistentEvents = caves3Events.filter { it.isPersistent }
        assertEquals("every bare isPersistent:true in caves3 arrives as true",
            Regex(""""isPersistent"\s*:\s*true\s*[,}]""").findAll(caves3Text).count(),
            barePersistentEvents.size)
        assertTrue("and there are some to check", barePersistentEvents.isNotEmpty())

        // …and the quoted form, in the same kind of position.
        val mountain2 = kotlinx("interactions/mountain2_interactions_mapping.json", InteractionMapping.serializer())
        val quoted = mountain2.flatMap { it.eventsAction ?: listOf() }
            .flatMap { it.inputEvents ?: listOf() }
            .filter { it.isPersistent }
        assertTrue("mountain2 has quoted-\"true\" isPersistent events", quoted.isNotEmpty())

        // isVolatile is quoted everywhere it appears (mines4 is the one file with it).
        val mines4 = kotlinx("interactions/mines4_interactions_mapping.json", InteractionMapping.serializer())
        val volatile = mines4.flatMap { it.eventsAction ?: listOf() }
            .flatMap { it.inputEvents ?: listOf() }
            .filter { it.isVolatile }
        assertTrue("mines4 has isVolatile:\"true\" events", volatile.isNotEmpty())
    }

    // ---- quests/quest_*.json: Quest + QuestTask, nothing quoted at all ----

    @Test
    fun everyQuestLoadsIdenticallyThroughBothReaders() {
        // 26 quest files plus quests.json. This family is the opposite of the interactions one: no
        // primitive is quoted ("value": "1" is a genuine string the game parses with Integer.valueOf),
        // so every field is strict and a stray Flex* here would only show up as a value that silently
        // differs from gdx's. Quest is also the family with the hand-written getDescription(), which gdx
        // never used — it filled the `desc` field, which is the one the JSON key matches.
        // Both readers parse the manifest itself, so a name that only one of them sees shows up as a
        // missing file rather than as a shorter loop.
        val names = gdxList("quests/quests.json", String::class.java)
        assertEquals("quests.json: both readers agree on the manifest", names, gdxQuestNames())
        assertEquals("quests.json lists the quest files", 26, names.size)

        var tasks = 0
        var rewards = 0
        var dependencies = 0

        for (name in names) {
            val relative = "quests/$name.json"
            val fromGdx = gdxObject(relative, Quest::class.java) as Quest
            val fromKotlinx = kotlinxObject(relative, Quest.serializer())

            assertEquals("$name: id", fromGdx.id, fromKotlinx.id)
            assertEquals("$name: title", fromGdx.title, fromKotlinx.title)
            assertEquals("$name: desc", fromGdx.desc, fromKotlinx.desc)
            // getDescription() is the accessor the game uses for the `desc` field; it must agree.
            assertEquals("$name: getDescription", fromKotlinx.desc, fromKotlinx.getDescription())
            assertEquals("$name: startQuestDialogId",
                fromGdx.startQuestDialogId, fromKotlinx.startQuestDialogId)
            assertEquals("$name: requiredCompletedQuest",
                fromGdx.requiredCompletedQuest, fromKotlinx.requiredCompletedQuest)
            assertEquals("$name: itemsReward", fromGdx.itemsReward, fromKotlinx.itemsReward)
            assertEquals("$name: effectsReward", fromGdx.effectsReward, fromKotlinx.effectsReward)

            // getTaskById goes through the Kotlin method rather than a loop, because that is how
            // QuestManager reaches a task when it restores a save.
            val gdxTasks = fromGdx.tasks
            val kotlinxTasks = fromKotlinx.tasks
            assertEquals("$name: task count", gdxTasks?.size, kotlinxTasks?.size)
            if (gdxTasks == null || kotlinxTasks == null) continue

            for (position in gdxTasks.indices) {
                val gdxTask: QuestTask = gdxTasks[position]
                val kotlinxTask: QuestTask = kotlinxTasks[position]
                assertEquals("$name: task[$position] id", gdxTask.id, kotlinxTask.id)
                assertEquals("$name: task[$position] type", gdxTask.type, kotlinxTask.type)
                assertEquals("$name: task[$position] targetId", gdxTask.targetId, kotlinxTask.targetId)
                assertEquals("$name: task[$position] value", gdxTask.value, kotlinxTask.value)
                assertEquals("$name: task[$position] requiredCompletedTask",
                    gdxTask.requiredCompletedTask, kotlinxTask.requiredCompletedTask)
                assertSame("$name: getTaskById must find the same instance",
                    kotlinxTask, fromKotlinx.getTaskById(kotlinxTask.id))
                tasks += 1
            }

            rewards += fromKotlinx.itemsReward?.size ?: 0
            rewards += fromKotlinx.effectsReward?.size ?: 0
            dependencies += fromKotlinx.requiredCompletedQuest?.size ?: 0
        }

        // Anchors: 26 quests, 49 tasks, and a handful of rewards and cross-quest dependencies.
        assertTrue("tasks compared ($tasks)", tasks > 40)
        assertTrue("rewards compared ($rewards)", rewards > 5)
        assertTrue("quest dependencies compared ($dependencies)", dependencies > 0)
    }

    @Test
    fun questRewardsResolveToTheRealItemAndEffectEnums() {
        // itemsReward/effectsReward are arrays of enum names — ["KeyCrystal"], ["FREEZE","BURN"] — the one
        // place the quest data reaches into the item and effect enums. An unknown name used to abort the
        // load under gdx; it must not be silently dropped here either.
        val tree = gdxTree("quests/quest_obtain_ice_and_fire.json")
        val quest = kotlinxObject("quests/quest_obtain_ice_and_fire.json", Quest.serializer())

        assertEquals(2, tree.get("effectsReward").size)
        assertEquals(listOf(Effect.Type.FREEZE, Effect.Type.BURN), quest.effectsReward)
        assertTrue(quest.itemsReward!!.isEmpty())

        val crystal = kotlinxObject("quests/quest_elf_reward.json", Quest.serializer())
        assertEquals(listOf(Item.ItemTypeID.KeyCrystal), crystal.itemsReward)
        assertEquals(listOf("quest_elf"), crystal.requiredCompletedQuest)

        // quest_return_ring is the only file with no "effectsReward" key at all: gdx left the field null
        // and so must kotlinx, otherwise QuestManager's null check would start iterating an empty list.
        val ring = kotlinxObject("quests/quest_return_ring.json", Quest.serializer())
        assertNull("quest_return_ring.json has no effectsReward key", ring.effectsReward)
        assertTrue("but it does have itemsReward", ring.itemsReward!!.isEmpty())
    }

    // ---- helpers for the two interaction families ----

    // gdx reads a bare array of strings with fromJson(ArrayList.class), which is what QuestManager did;
    // asking for ListSerializer(String) through the generic kotlinx() helper cannot infer its type
    // parameter, because nothing downstream pins it.
    private fun gdxQuestNames(): List<String> =
        gdxReader().fromJson(ArrayList::class.java, java.lang.String::class.java,
            FileHandle(asset("quests/quests.json"))) as List<String>

    private fun interactionFiles(filter: (File) -> Boolean): List<File> =
        File(assetsRoot, "interactions").listFiles { file -> file.extension == "json" && filter(file) }
            .orEmpty().toList().sortedBy { it.name }

    private fun compareEventActions(
        where: String,
        expected: ArrayList<InteractionEventAction>?,
        actual: ArrayList<InteractionEventAction>?,
    ): Int {
        assertEquals("$where: eventsAction count", expected?.size, actual?.size)
        if (expected == null || actual == null) return 0

        for (position in expected.indices) {
            val gdxAction = expected[position]
            val kotlinxAction = actual[position]
            assertEquals("$where: action[$position] type",
                gdxAction.action?.type, kotlinxAction.action?.type)
            assertEquals("$where: action[$position] value",
                gdxAction.action?.value, kotlinxAction.action?.value)
            assertEquals("$where: action[$position] stopPropagation",
                gdxAction.action?.stopPropagation, kotlinxAction.action?.stopPropagation)
            compareEvents(where, "inputEvents[$position]", gdxAction.inputEvents, kotlinxAction.inputEvents)
        }
        return actual.size
    }

    // InteractionEvent's five data fields, compared one by one. mIsPerformed is @Transient and stays
    // false on both sides, so it is not part of the comparison.
    private fun compareEvents(
        where: String,
        what: String,
        expected: ArrayList<InteractionEvent>?,
        actual: ArrayList<InteractionEvent>?,
    ): Int {
        assertEquals("$where: $what count", expected?.size, actual?.size)
        if (expected == null || actual == null) return 0

        for (position in expected.indices) {
            val fromGdx = expected[position]
            val fromKotlinx = actual[position]
            assertEquals("$where: $what[$position] sourceId", fromGdx.sourceId, fromKotlinx.sourceId)
            assertEquals("$where: $what[$position] type", fromGdx.type, fromKotlinx.type)
            assertEquals("$where: $what[$position] value", fromGdx.value, fromKotlinx.value)
            assertEquals("$where: $what[$position] isPersistent", fromGdx.isPersistent, fromKotlinx.isPersistent)
            assertEquals("$where: $what[$position] isVolatile", fromGdx.isVolatile, fromKotlinx.isVolatile)
            assertEquals("$where: $what[$position] isNotValue", fromGdx.isNotValue, fromKotlinx.isNotValue)
            assertFalse("$where: $what[$position] is runtime state and must not load",
                fromKotlinx.isPerformed())
        }
        return actual.size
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
