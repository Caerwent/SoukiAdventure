package com.souki.game.adventure.dialogs

import kotlinx.serialization.Serializable

// One block of a conversation: who is talking, and the lines they say in order.
//
// Both fields are @JvmField: DialogTable and InteractionChest read them directly (dialogStep.speaker,
// getDialogs().get(0).phrases.set(0, msg)), and they are still Java. phrases stays an ArrayList because
// those callers assign and mutate it as a java.util.ArrayList.
@Serializable
class GameDialogStep {

    @JvmField
    var speaker: String? = null

    @JvmField
    var phrases: ArrayList<String>? = null

    fun clone(): GameDialogStep {
        val clone = GameDialogStep()
        clone.speaker = speaker
        phrases?.let { source -> clone.phrases = ArrayList(source) }
        return clone
    }
}
