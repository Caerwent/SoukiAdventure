package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// One task of a quest, and whether it has been done.
@Serializable
class QuestTaskProfile {

    @JvmField
    var id: String? = null

    @JvmField
    var isCompleted: Boolean = false
}
