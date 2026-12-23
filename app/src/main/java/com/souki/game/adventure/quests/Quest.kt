package com.souki.game.adventure.quests

import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.items.Item
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Created by vincent on 12/01/2017.
 */

// A quest, read from data/quests/quest_*.json by QuestManager.
//
// The properties carry the JSON names — title, desc, id, tasks… — because gdx-style resolution goes
// against the field name, and the compiler generates getTitle()/getTasks()/getItemsReward()… from them
// for the callers that use the accessor form (MainMenuScreen, MainHUD, Interaction, GameMap) while
// Profile.kt reads `aQuest.tasks` as a property. No getter is written by hand for a field that carries
// its JSON name: a field named mTitle next to a getTitle() would load null without any error. See Chest.
//
// `desc` is the JSON key, so the property is `desc` and getDescription()/setDescription() are declared
// by hand below. That is legal only because the property is *not* spelled `description`; naming it
// that would collide with the accessors.
//
// mIsActivated and mIsCompleted are runtime progress, never in the files, so they are @Transient with a
// default. isActivated()/setActivated()/isCompleted()/setCompleted() are the accessor names callers use.
//
// tasks is an ArrayList: kotlinx has a dedicated ArrayListSerializer for it, and switching to
// MutableList would touch the save format for no gain.
@Serializable
class Quest {

    @Transient
    private var mIsActivated: Boolean = false

    @Transient
    private var mIsCompleted: Boolean = false

    var title: String? = null

    var desc: String? = null

    var id: String? = null

    var requiredCompletedQuest: ArrayList<String>? = null

    var tasks: ArrayList<QuestTask>? = null

    var startQuestDialogId: String? = null

    var itemsReward: ArrayList<Item.ItemTypeID>? = null

    var effectsReward: ArrayList<Effect.Type>? = null

    // No setTitle(): the `title` property already generates setTitle(String)/getTitle() on the JVM, so
    // declaring it again is a platform declaration clash. getDescription()/setDescription() are the
    // opposite case — the property is `desc`, so no accessor of that name is generated and the pair has
    // to stay for QuestManager, MainMenuScreen and the other callers that use it.
    fun getDescription(): String? = desc

    fun setDescription(aDesc: String?) {
        desc = aDesc
    }

    fun setActivated(activated: Boolean) {
        mIsActivated = activated
    }

    fun isActivated(): Boolean = mIsActivated

    fun setCompleted(completed: Boolean) {
        mIsCompleted = completed
    }

    fun isCompleted(): Boolean = mIsCompleted

    fun getTaskById(aTaskId: String?): QuestTask? {
        val tasks = tasks ?: return null
        if (aTaskId == null) return null
        for (task in tasks) {
            if (task.id == aTaskId) {
                return task
            }
        }
        return null
    }

    // The !! is deliberate: a quest file with no "tasks" key is broken content, so this throws rather
    // than silently reporting the quest as complete.
    fun computeCompleted() {
        for (task in tasks!!) {
            if (!task.isCompleted()) {
                mIsCompleted = false
                return
            }
        }
        mIsCompleted = true
    }

    fun isTaskDependenciesCompleted(task: QuestTask): Boolean {
        val tasks = this.tasks
        val requiredCompletedTask = task.requiredCompletedTask

        if (requiredCompletedTask != null) {
            for (taskId in requiredCompletedTask) {
                for (taskDenpendency in tasks!!) {
                    if (taskDenpendency.id == taskId && !taskDenpendency.isCompleted()) {
                        return false
                    }
                }
            }
            return true
        } else {
            return false
        }
    }
}
