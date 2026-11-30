package com.souki.game.adventure.dialogs

import kotlinx.serialization.Serializable

// One block of a conversation: who is talking, and the lines they say in order.
//
// Both fields stayed @JvmField: DialogTable and InteractionChest read them directly (dialogStep.speaker,
// getDialogs().get(0).phrases.set(0, msg)). Both callers are Kotlin now — InteractionChest since wave 6c,
// DialogTable since wave 7 — so the annotation no longer guards a Java field access. It stays for wave 9
// to drop together with a re-check that kotlinx still writes "speaker"/"phrases" without it.
// phrases stays an ArrayList because those callers mutate it as a java.util.ArrayList and kotlinx has a
// dedicated serializer for that type.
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
