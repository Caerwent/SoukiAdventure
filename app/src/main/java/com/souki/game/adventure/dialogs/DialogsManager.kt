package com.souki.game.adventure.dialogs

import com.badlogic.gdx.Gdx
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8
import kotlinx.serialization.builtins.ListSerializer

// Owns every conversation in the game, loaded once from data/dialogs/dialogs.json.
//
// The strings in that file are keys, not text: each speaker and each phrase is run through
// AssetsUtility so the same dialog reads in French or English depending on the language in
// settings.json. The lookup happens once at load rather than at draw time, which is why the phrases
// are overwritten in place.
class DialogsManager private constructor() {

    // Insertion order matters: gdx held these in an OrderedMap.
    private val mDialogs: LinkedHashMap<String, GameDialog> = LinkedHashMap()

    companion object {
        private const val DIALOGS_LIST = "data/dialogs/dialogs.json"

        private var _instance: DialogsManager? = null

        @JvmStatic
        fun getInstance(): DialogsManager {
            return _instance ?: DialogsManager().also { _instance = it }
        }
    }

    init {
        // The file is one array and no class stands for the array itself, which is why gdx read it as
        // ArrayList.class and pulled each GameDialog out of its JsonValue node. kotlinx spells the same
        // shape out as a ListSerializer over the element type.
        val dialogs = GameJson.decodeFromString(
            ListSerializer(GameDialog.serializer()),
            Gdx.files.internal(DIALOGS_LIST).readUtf8()
        )

        for (dialog in dialogs) {
            dialog.dialogs?.let { steps ->
                for (step in steps) {
                    step.speaker = AssetsUtility.getString(step.speaker)
                    step.phrases?.let { phrases ->
                        for (index in phrases.indices) {
                            // !! : the Java wrote the possibly-null return of getString straight into a
                            // String[], which is legal there and poisoned the dialog for later (the
                            // Label would throw). Kotlin knows phrases holds non-null Strings, so the
                            // same case now fails here instead — same data, louder, one step earlier.
                            // No dialog file has an empty phrase, so neither path is reachable in practice.
                            phrases[index] = AssetsUtility.getString(phrases[index])!!
                        }
                    }
                }
            }
            dialog.id?.let { id -> mDialogs.put(id, dialog) }
        }
    }

    fun getDialog(id: String?): GameDialog? {
        if (id == null) return null
        return mDialogs[id]
    }
}
