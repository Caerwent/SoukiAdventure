package com.souki.game.adventure.dialogs

import kotlinx.serialization.Serializable

// A conversation, keyed by id in DialogsManager and played by DialogTable one GameDialogStep at a time.
//
// The properties carry the JSON names; the getId()/getDialogs() accessors Kotlin generates from them
// are what the consumers (DialogTable, QuestManager, InteractionChest) use, so no hand-written getter
// is needed, and none should be added: gdx resolved JSON keys against *field* names, so a field named
// mId next to a getId() method left the field null. See Chest.
//
// dialogs is an ArrayList rather than a MutableList because the type is pinned by the serialized form
// and by callers that assign the list around; MutableList<X> erases to java.util.List in signatures.
@Serializable
class GameDialog {

    var id: String? = null

    var dialogs: ArrayList<GameDialogStep>? = null

    fun clone(): GameDialog {
        val dialog = GameDialog()
        dialog.id = id
        val steps = dialogs
        if (steps != null) {
            val copy = ArrayList<GameDialogStep>(steps.size)
            for (step in steps) {
                copy.add(step.clone())
            }
            dialog.dialogs = copy
        }
        return dialog
    }
}
