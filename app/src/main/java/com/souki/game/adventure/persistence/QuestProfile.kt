package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// A quest's saved progress: whether it was started, whether it finished, and the state of each task.
//
// Read as fields by QuestManager (`questProfile.isActivated`, `questProfile.tasks`, `taskProfile.id`),
// so they are exposed as @JvmField.
@Serializable
class QuestProfile {

    @JvmField
    var isActivated: Boolean = false

    @JvmField
    var isCompleted: Boolean = false

    @JvmField
    var tasks: ArrayList<QuestTaskProfile> = ArrayList()
}
