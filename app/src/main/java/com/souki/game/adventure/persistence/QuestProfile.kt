package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// A quest's saved progress: whether it was started, whether it finished, and the state of each task.
//
// Written to save.json, so every property name here is an on-disk key and must never be renamed. The
// annotation never influenced which key kotlinx wrote (measured); QuestManager reaches these through the
// accessors (`questProfile.isActivated`, `questProfile.tasks`, `taskProfile.id`).
@Serializable
class QuestProfile {

    var isActivated: Boolean = false

    var isCompleted: Boolean = false

    var tasks: ArrayList<QuestTaskProfile> = ArrayList()
}
