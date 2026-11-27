package com.souki.game.adventure.serialization

import com.badlogic.gdx.files.FileHandle
import kotlinx.serialization.json.Json

// The Json instance used to read the game content in assets/data/ (interactions/, quests/,
// dialogs/, effects/, items/).
//
// Each option below replaces a specific thing com.badlogic.gdx.utils.Json was configured to do, and
// the existing data depends on it:
//
// - ignoreUnknownKeys replaces Json.setIgnoreUnknownFields(true). The data carries keys no class
//   declares: template.json has "isPersistent" while InteractionDef declares "persistence". Without
//   this, every interaction file throws on its first unclaimed key.
// - isLenient is required by data/items/item_combinaisons.json, which is not valid JSON: it writes
//   bare words, "item1":LanternOn. gdx's parser accepted them.
// - coerceInputValues maps a JSON null onto the property default when the property is not nullable,
//   instead of throwing.
// - allowTrailingComma is required by four interaction files (caves2_interactions_mapping, malo,
//   mines4_interactions_mapping, obstacle_firebarrel) which end an array or object with "," before the
//   closing bracket. gdx tolerated it.
//
// Two more shapes in this data are NOT solvable by any Json option, and were confirmed by reading the
// files rather than assumed:
//
// - a missing comma between two array/object elements: dialogs/dialogs.json line 994, and
//   interactions/mines6_interactions_mapping.json, elves_forest7_interactions_mapping.json.
// - an unquoted key: interactions/malo.json, obstacle_firebarrel.json (and data/skins/ui.json, which
//   libGDX itself parses and we never touch).
//
// gdx's parser skipped punctuation it did not expect and so read all of these. kotlinx cannot, and
// neither leniency nor any other flag forgives a missing comma. Those files are repaired as data, so
// that the game's own parser is a normal one — see GdxJsonParityTest, which fails if a file regresses.
//
// Quoted primitives ("fps": "0", "isClickable": "false") are handled by the Flex* serializers in
// FlexibleSerializers.kt, not by an option here: no Json setting turns a string into a number.
val GameJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    allowTrailingComma = true
}

// Reads a libGDX asset as text. The factories used to hand a FileHandle straight to gdx's Json, which
// read it itself; kotlinx needs the characters, so the handle is decoded here instead.
//
// UTF-8 explicitly, because the data carries accented French text and gdx's reader used UTF-8 too.
fun FileHandle.readUtf8(): String = readString("UTF-8")
