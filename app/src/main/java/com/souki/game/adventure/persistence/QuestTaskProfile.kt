package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// One task of a quest, and whether it has been done.
//
// Written to save.json, so `id` and `isCompleted` are on-disk keys and must not be renamed. The
// annotation never influenced which key kotlinx wrote (measured).
@Serializable
class QuestTaskProfile {

    var id: String? = null

    var isCompleted: Boolean = false
}
