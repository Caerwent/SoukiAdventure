package com.souki.game.adventure.quests

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Created by vincent on 12/01/2017.
 */

// One objective of a quest, from the "tasks" array of data/quests/quest_*.json.
//
// Properties carry the JSON keys, and gdx-style serialization fills them by name, so the compiler
// generates getId()/getType()/getTargetId()/getValue()/getRequiredCompletedTask() and setId()/
// setCompleted() for QuestManager and MainMenuScreen, which call them through the property or the
// accessor. No getter is written by hand, and none should be added.
//
// mIsCompleted is a runtime flag: the files carry no such key, so it is @Transient with a default. It
// is exposed as the property `isCompleted`, whose JVM accessors are isCompleted()/setCompleted().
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
