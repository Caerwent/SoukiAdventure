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
// The Java class kept these protected behind getters and gdx filled the fields by name, so the getters
// were the only way in. The Kotlin properties take the JSON names — title, desc, id, tasks… — which makes
// the compiler generate getTitle()/getTasks()/getItemsReward()… for the callers that were Java when this
// was converted (MainMenuScreen, MainHUD — Kotlin since wave 7 — Interaction, GameMap) while Profile.kt
// keeps reading `aQuest.tasks` as a property. No getter
// is written by hand for a field that carries its JSON name: gdx resolved a JSON key against the field
// name, so a field named mTitle next to a getTitle() loaded null without any error. See Chest.
//
// `desc` is the JSON key, and the old accessor was getDescription(). A property cannot be named after
// the accessor without giving up the key, so `desc` keeps the key and getDescription()/
// setDescription() are declared by hand below. That is legal here only because the property is *not*
// spelled `description`; naming it that would collide.
//
// mIsActivated and mIsCompleted are runtime progress, never in the files, so they are @Transient with a
// default and keep their isActivated()/setActivated()/isCompleted()/setCompleted() names for Java.
//
// tasks is an ArrayList because MainMenuScreen iterated `quest.getTasks()` as a java.util.ArrayList and
// QuestManager does the same. MainMenuScreen is Kotlin since wave 7, so ArrayList is no longer required
// by a Java caller — it stays because kotlinx has a dedicated ArrayListSerializer for it and switching
// types would touch the save format for no gain.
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

    // No setTitle(): the `title` property already generates setTitle(String)/getTitle() on the JVM, which
    // is the signature QuestManager used, and declaring it again is a platform declaration clash.
    // getDescription()/setDescription() are the opposite case — the property is `desc`, so no accessor of
    // that name exists and the old pair has to stay for QuestManager and the Java callers.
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

    // The Java version iterated tasks unguarded, so a quest file with no "tasks" key threw an NPE here.
    // Translated literally: same behaviour, same exception, no added guard.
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
