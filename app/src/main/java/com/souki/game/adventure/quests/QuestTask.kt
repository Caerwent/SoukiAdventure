package com.souki.game.adventure.quests

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Created by vincent on 12/01/2017.
 */

// One objective of a quest, from the "tasks" array of data/quests/quest_*.json.
//
// The Java class kept everything protected behind getters, and gdx filled the *fields* by name, so the
// getters were the only way in. Naming a Kotlin property after the JSON key makes the compiler generate
// getId()/getType()/getTargetId()/getValue()/getRequiredCompletedTask() and setId()/setCompleted(), which
// is exactly the signature QuestManager and MainMenuScreen already called from Java — both are Kotlin
// now, so the accessors stay for readability only, not for compatibility. No getter is written by hand,
// and none should be added.
//
// mIsCompleted is a runtime flag: the files carry no such key, so it is @Transient with a default. It
// is exposed as the property `isCompleted` with its isCompleted()/setCompleted() accessors kept under
// their Java names.
//
// No primitive in these files is quoted — "value": "1" is a real JSON string and QuestManager parses it
// with Integer.valueOf — so no Flex* serializer is used anywhere in this family.
@Serializable
class QuestTask {

    enum class TypeTask {
        FIND_ITEM,
        RETURN_ITEM,
        FIND_AREA,
        DIALOG
    }

    @Transient
    private var mIsCompleted: Boolean = false

    var id: String? = null

    var type: TypeTask? = null

    var targetId: String? = null

    var value: String? = null

    var requiredCompletedTask: ArrayList<String>? = null

    fun isCompleted(): Boolean = mIsCompleted

    fun setCompleted(completed: Boolean) {
        mIsCompleted = completed
    }
}
