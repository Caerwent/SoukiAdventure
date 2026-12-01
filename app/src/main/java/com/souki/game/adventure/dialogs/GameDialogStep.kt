package com.souki.game.adventure.dialogs

import kotlinx.serialization.Serializable

// One block of a conversation: who is talking, and the lines they say in order.
//
// The property names are the JSON keys kotlinx writes, so they must not be renamed. phrases stays an
// ArrayList because its callers mutate it as a java.util.ArrayList and kotlinx has a dedicated
// serializer for that type.
@Serializable
class GameDialogStep {

    var speaker: String? = null

    var phrases: ArrayList<String>? = null

    fun clone(): GameDialogStep {
        val clone = GameDialogStep()
        clone.speaker = speaker
        phrases?.let { source -> clone.phrases = ArrayList(source) }
        return clone
    }
}
