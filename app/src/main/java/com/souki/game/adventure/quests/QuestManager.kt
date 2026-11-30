package com.souki.game.adventure.quests

import com.badlogic.gdx.Gdx
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.dialogs.DialogsManager
import com.souki.game.adventure.dialogs.GameDialog
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IItemListener
import com.souki.game.adventure.events.IPlayerListener
import com.souki.game.adventure.events.IQuestListener
import com.souki.game.adventure.interactions.InteractionNPC
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.persistence.QuestProfile
import com.souki.game.adventure.player.Player
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Created by vincent on 13/01/2017.
 */

// Owns every quest, loads them once from data/quests/quests.json, and drives task completion off the
// item / dialog / NPC events the game emits.
//
// The three listeners keep their `override` signatures: EventDispatcher declares its parameters as
// nullable (Quest?, QuestTask?, Item?, Player?) because it forwards to a listener list, and the Java
// callers (Interaction, GameMap, MainHUD, DialogTable, InteractionNPC) pass what they already passed.
//
// Where the Java version reached inside a quest without a guard — aQuest.id.compareTo(...),
// dependenciyQuest.isCompleted(), aQuest.getTasks() — the translation keeps the same unguarded
// expression rather than silently becoming null-safe; see the notes at each site.
class QuestManager private constructor() : IItemListener, IQuestListener, IPlayerListener {

    private val mQuests = HashMap<String?, Quest>()

    private val mLivingQuests = HashMap<String?, Quest>()
    private val mCompletedQuests = HashMap<String?, Quest>()

    private var mCurrentPlayer: Player? = null

    companion object {
        private const val QUEST_LIST = "data/quests/quests.json"

        private var _instance: QuestManager? = null

        @JvmStatic
        fun getInstance(): QuestManager {
            return _instance ?: QuestManager().also { _instance = it }
        }
    }

    init {
        // quests.json is a bare array of file basenames, which is the one shape gdx read with
        // fromJson(ArrayList.class) and no class stood for. kotlinx spells it as a ListSerializer.
        val list = GameJson.decodeFromString(
            ListSerializer(String.serializer()),
            Gdx.files.internal(QUEST_LIST).readUtf8()
        )
        for (questFileName in list) {
            val theQuest = GameJson.decodeFromString(
                Quest.serializer(),
                Gdx.files.internal("data/quests/$questFileName.json").readUtf8()
            )
            // convert strings. `title` is read and written as a property now: Quest is Kotlin, so
            // getTitle()/setTitle() only exist as the JVM accessors of that property and Kotlin callers
            // have to go through the property itself. getDescription() stays a call — it is a real
            // function, because the property behind it is named `desc`.
            theQuest.title = AssetsUtility.getString(theQuest.title)
            theQuest.setDescription(AssetsUtility.getString(theQuest.getDescription()))
            mQuests.put(theQuest.id, theQuest)
        }

        restoreQuestsFromProfile()
        EventDispatcher.getInstance().addItemListener(this)
        EventDispatcher.getInstance().addQuestListener(this)
        EventDispatcher.getInstance().addPlayerListener(this)
    }

    fun restoreQuestsFromProfile() {
        mLivingQuests.clear()
        mCompletedQuests.clear()
        for (entry in mQuests.keys) {
            val questProfile: QuestProfile? = Profile.getInstance().getQuestProfile(entry!!)
            val theQuest: Quest? = mQuests[entry]
            if (questProfile != null && theQuest != null) {
                for (taskProfile in questProfile.tasks) {
                    val theTask = theQuest.getTaskById(taskProfile.id)
                    if (theTask != null) {
                        theTask.setCompleted(taskProfile.isCompleted)
                    }
                }
                theQuest.setActivated(questProfile.isActivated)
                theQuest.setCompleted(questProfile.isCompleted)
                if (theQuest.isCompleted()) {
                    mCompletedQuests.put(theQuest.id, theQuest)
                } else if (theQuest.isActivated()) {
                    mLivingQuests.put(theQuest.id, theQuest)
                }
            }
        }
    }

    fun getQuestFromId(aId: String?): Quest? {
        return mQuests[aId]
    }

    fun getLivingQuestFromId(aId: String?): Quest? {
        return mLivingQuests[aId]
    }

    fun onDialogEnd(aDialog: GameDialog?) {
        // Snapshot into an array first, as the Java version did, so completing a task below cannot
        // disturb the iteration over the map that is about to change.
        val quests = mLivingQuests.values.toTypedArray()
        for (i in quests.indices) {
            if (quests[i].isActivated() && !quests[i].isCompleted()) {
                for (task in quests[i].tasks!!) {
                    if (!task.isCompleted()) {
                        if (task.type == QuestTask.TypeTask.DIALOG) {
                            if (task.targetId != null && task.targetId == aDialog?.id) {
                                if (quests[i].isTaskDependenciesCompleted(task)) {
                                    task.setCompleted(true)
                                    //Gdx.app.debug("QestManager", "onDialogEnd quest " + quests[i].getId() + " task " + task.getType() + " completed " + task.getId());
                                    //check if quest is completed
                                    quests[i].computeCompleted()
                                    if (quests[i].isCompleted()) {
                                        internalQuestcompleted(quests[i])
                                    }
                                    EventDispatcher.getInstance().onQuestTaskCompleted(quests[i], task)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun onNPC(aNPC: InteractionNPC?) {
        val quests = mLivingQuests.values.toTypedArray()
        for (i in quests.indices) {
            if (quests[i].isActivated() && !quests[i].isCompleted()) {
                for (task in quests[i].tasks!!) {
                    if (!task.isCompleted()) {
                        // getId() and not `.id`: Interaction is Kotlin now, and a hand-written getId()
                        // in a Kotlin class is a plain function — the synthetic property syntax only
                        // exists for Java getters.
                        if (task.targetId != null && task.targetId == aNPC?.getId()) {
                            if (task.type == QuestTask.TypeTask.RETURN_ITEM) {
                                // check items not already be found before talking with npj
                                checkItemFoundTask(quests[i])
                                if (quests[i].isTaskDependenciesCompleted(task)) {
                                    task.setCompleted(true)
                                    //Gdx.app.debug("QestManager", "onNPC quest " + quests[i].getId() + " task " + task.getType() + " completed " + task.getId());

                                    quests[i].computeCompleted()
                                    if (quests[i].isCompleted()) {
                                        internalQuestcompleted(quests[i])
                                    }
                                    EventDispatcher.getInstance().onQuestTaskCompleted(quests[i], task)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onItemFound(aItem: Item?) {
        val currentPlayer = mCurrentPlayer ?: return
        val quests = mLivingQuests.values.toTypedArray()
        for (i in quests.indices) {
            if (quests[i].isActivated() && !quests[i].isCompleted()) {
                for (task in quests[i].tasks!!) {
                    if (!task.isCompleted()) {
                        if (task.targetId != null && task.targetId == aItem?.getItemTypeID()?.name) {
                            if (task.type == QuestTask.TypeTask.FIND_ITEM) {
                                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                                var nbItemInInventory = foundItems.size
                                if (nbItemInInventory <= 0) {
                                    nbItemInInventory =
                                        if (task.targetId == aItem?.getItemTypeID()?.name) 1 else 0
                                }
                                var nbItem = 1
                                if (task.value != null) {
                                    nbItem = Integer.valueOf(task.value)
                                }
                                if (nbItemInInventory >= nbItem) {
                                    if (quests[i].isTaskDependenciesCompleted(task)) {
                                        task.setCompleted(true)
                                        //Gdx.app.debug("QestManager", "onItemFound quest " + quests[i].getId() + " task " + task.getType() + " completed " + task.getId());

                                        quests[i].computeCompleted()
                                        if (quests[i].isCompleted()) {
                                            internalQuestcompleted(quests[i])
                                        }
                                        EventDispatcher.getInstance().onQuestTaskCompleted(quests[i], task)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun checkItemFoundTask(aQuest: Quest) {
        val currentPlayer = mCurrentPlayer ?: return
        for (task in aQuest.tasks!!) {
            if (!task.isCompleted() && task.type == QuestTask.TypeTask.FIND_ITEM) {
                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                var nbItem = 1
                if (task.value != null) {
                    nbItem = Integer.valueOf(task.value)
                }
                if (foundItems.size >= nbItem) {
                    if (aQuest.isTaskDependenciesCompleted(task)) {
                        task.setCompleted(true)
                        Profile.getInstance().updateQuestProfile(aQuest.id!!, aQuest)
                    }
                }
            }
        }
    }

    private fun updateItemsFromFoundTask(aQuest: Quest) {
        val currentPlayer = mCurrentPlayer ?: return
        for (task in aQuest.tasks!!) {
            if (task.isCompleted() && task.type == QuestTask.TypeTask.FIND_ITEM) {
                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                for (i in 0 until foundItems.size) {
                    EventDispatcher.getInstance().onItemLost(foundItems.get(i))
                }
            }
        }
    }

    override fun onItemLost(aItem: Item?) {
    }

    override fun onQuestActivated(aQuest: Quest?) {
        // The Java version dereferenced aQuest straight away; a null dispatch threw there and still does.
        val quest = aQuest!!
        if (!mLivingQuests.containsKey(quest.id)) {
            mLivingQuests.put(quest.id, quest)
            if (quest.startQuestDialogId != null) {
                EventDispatcher.getInstance().onStartDialog(
                    DialogsManager.getInstance().getDialog(quest.startQuestDialogId)
                )
            }
        }
        Profile.getInstance().updateQuestProfile(quest.id!!, quest)
    }

    fun activateQuestIfAllDependenciesCompleted(aQuest: Quest) {
        var isAllDependenciesCompleted = true

        if (aQuest.requiredCompletedQuest != null) {
            for (requiredId in aQuest.requiredCompletedQuest!!) {
                val dependenciyQuest = mQuests[requiredId]
                // Unguarded, as it was: a requiredCompletedQuest naming an id that quests.json does not
                // list throws here rather than being skipped.
                if (!dependenciyQuest!!.isCompleted()) {
                    isAllDependenciesCompleted = false
                    break
                }
            }
        }
        if (isAllDependenciesCompleted) {
            aQuest.setActivated(true)
            EventDispatcher.getInstance().onQuestActivated(aQuest)
        }
    }

    private fun internalQuestcompleted(aQuest: Quest) {
        //Gdx.app.debug("QestManager", "quest completed " + aQuest.getId());

        if (aQuest.id!!.compareTo(MyGame.QUEST_FINAL_ID) == 0) {
            Profile.getInstance().gameMode = Profile.GAME_MODE.MODE_FINAL
        }
        updateItemsFromFoundTask(aQuest)
        if (aQuest.itemsReward != null) {
            for (itemID in aQuest.itemsReward!!) {
                EventDispatcher.getInstance().onItemFound(ItemFactory.getInstance().getInventoryItem(itemID))
            }
        }
        if (aQuest.effectsReward != null) {
            for (effectType in aQuest.effectsReward!!) {
                EventDispatcher.getInstance().onEffectFound(effectType)
            }
        }
        EventDispatcher.getInstance().onGameEvent(aQuest.id)

        for (quest in mQuests.values) {
            if (!mLivingQuests.containsKey(quest.id) &&
                !mCompletedQuests.containsKey(quest.id) &&
                quest.requiredCompletedQuest != null &&
                quest.requiredCompletedQuest!!.size > 0
            ) {
                activateQuestIfAllDependenciesCompleted(quest)
            }
        }

        EventDispatcher.getInstance().onQuestCompleted(aQuest)
        if (mLivingQuests.containsKey(aQuest.id)) {
            mLivingQuests.remove(aQuest.id)
        }
        if (!mCompletedQuests.containsKey(aQuest.id)) {
            mCompletedQuests.put(aQuest.id!!, aQuest)
        }
        aQuest.setActivated(false)
        Profile.getInstance().updateQuestProfile(aQuest.id!!, aQuest)
    }

    override fun onQuestCompleted(aQuest: Quest?) {
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {
    }

    override fun onInventoryChanged(aPlayer: Player?) {
        mCurrentPlayer = aPlayer
    }
}
