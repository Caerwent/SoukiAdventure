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
// dependenciyQuest.isCompleted(), aQuest.getTasks() — wave 10 replaced the dereference with a local
// and a skip: an id-less or task-less quest file is a data bug, and skipping the affected save/loop
// says so without crashing the run. The one dereference kept loud is the unknown quest id in
// activateQuestIfAllDependenciesCompleted, where guessing would hide a wiring mistake.
object QuestManager : IItemListener, IQuestListener, IPlayerListener {

    private val mQuests = HashMap<String?, Quest>()

    private val mLivingQuests = HashMap<String?, Quest>()
    private val mCompletedQuests = HashMap<String?, Quest>()

    private var mCurrentPlayer: Player? = null

    private const val QUEST_LIST = "data/quests/quests.json"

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
        EventDispatcher.addItemListener(this)
        EventDispatcher.addQuestListener(this)
        EventDispatcher.addPlayerListener(this)
    }

    fun restoreQuestsFromProfile() {
        mLivingQuests.clear()
        mCompletedQuests.clear()
        for (entry in mQuests.keys) {
            // A null key could only come from an id-less quest file; the id-less file is the data bug
            // the Java's entry!! would have crashed on, and skipping it says the same thing quietly.
            val questProfile: QuestProfile? = Profile.getInstance().getQuestProfile(entry ?: continue)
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
                // A quest whose file has no "tasks" list (the Java's tasks!! NPE) simply has no task
                // to complete on this event.
                val tasks = quests[i].tasks ?: continue
                for (task in tasks) {
                    if (!task.isCompleted()) {
                        if (task.type == QuestTask.TypeTask.DIALOG) {
                            if (task.targetId != null && task.targetId == aDialog?.id) {
                                if (quests[i].isTaskDependenciesCompleted(task)) {
                                    task.setCompleted(true)
                                    //Gdx.app.debug("QestManager", "onDialogEnd quest " + quests[i].id + " task " + task.getType() + " completed " + task.id);
                                    //check if quest is completed
                                    quests[i].computeCompleted()
                                    if (quests[i].isCompleted()) {
                                        internalQuestcompleted(quests[i])
                                    }
                                    EventDispatcher.onQuestTaskCompleted(quests[i], task)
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
                // A quest whose file has no "tasks" list (the Java's tasks!! NPE) simply has no task
                // to complete on this event.
                val tasks = quests[i].tasks ?: continue
                for (task in tasks) {
                    if (!task.isCompleted()) {
                        // aNPC?.id: the interaction declares `val id` since wave 10, so the
                        // hand-written getId() this comment used to demand no longer exists.
                        if (task.targetId != null && task.targetId == aNPC?.id) {
                            if (task.type == QuestTask.TypeTask.RETURN_ITEM) {
                                // check items not already be found before talking with npj
                                checkItemFoundTask(quests[i])
                                if (quests[i].isTaskDependenciesCompleted(task)) {
                                    task.setCompleted(true)
                                    //Gdx.app.debug("QestManager", "onNPC quest " + quests[i].id + " task " + task.getType() + " completed " + task.id);

                                    quests[i].computeCompleted()
                                    if (quests[i].isCompleted()) {
                                        internalQuestcompleted(quests[i])
                                    }
                                    EventDispatcher.onQuestTaskCompleted(quests[i], task)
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
                // A quest whose file has no "tasks" list (the Java's tasks!! NPE) simply has no task
                // to complete on this event.
                val tasks = quests[i].tasks ?: continue
                for (task in tasks) {
                    if (!task.isCompleted()) {
                        if (task.targetId != null && task.targetId == aItem?.itemTypeID?.name) {
                            if (task.type == QuestTask.TypeTask.FIND_ITEM) {
                                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                                var nbItemInInventory = foundItems.size
                                if (nbItemInInventory <= 0) {
                                    nbItemInInventory =
                                        if (task.targetId == aItem?.itemTypeID?.name) 1 else 0
                                }
                                // A local for the threshold: QuestTask.value is a public var in another
                                // package, so the null test alone does not smart-cast it.
                                val taskValue = task.value
                                var nbItem = if (taskValue != null) Integer.valueOf(taskValue) else 1
                                if (nbItemInInventory >= nbItem) {
                                    if (quests[i].isTaskDependenciesCompleted(task)) {
                                        task.setCompleted(true)
                                        //Gdx.app.debug("QestManager", "onItemFound quest " + quests[i].id + " task " + task.getType() + " completed " + task.id);

                                        quests[i].computeCompleted()
                                        if (quests[i].isCompleted()) {
                                            internalQuestcompleted(quests[i])
                                        }
                                        EventDispatcher.onQuestTaskCompleted(quests[i], task)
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
        // Same skip as the event handlers above: no task list, nothing to do.
        val tasks = aQuest.tasks ?: return
        // The id is read before any task is touched: the Java died on id!! after already completing
        // one, which left that task done in memory and absent from the save until the next load.
        val questId = aQuest.id ?: return
        for (task in tasks) {
            if (!task.isCompleted() && task.type == QuestTask.TypeTask.FIND_ITEM) {
                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                // Same local as in onItemFound.
                val taskValue = task.value
                var nbItem = if (taskValue != null) Integer.valueOf(taskValue) else 1
                if (foundItems.size >= nbItem) {
                    if (aQuest.isTaskDependenciesCompleted(task)) {
                        task.setCompleted(true)
                        Profile.getInstance().updateQuestProfile(questId, aQuest)
                    }
                }
            }
        }
    }

    private fun updateItemsFromFoundTask(aQuest: Quest) {
        val currentPlayer = mCurrentPlayer ?: return
        // Same skip as the event handlers above: no task list, nothing to do.
        val tasks = aQuest.tasks ?: return
        for (task in tasks) {
            if (task.isCompleted() && task.type == QuestTask.TypeTask.FIND_ITEM) {
                val foundItems = currentPlayer.getItemsInventoryById(task.targetId)
                for (i in 0 until foundItems.size) {
                    EventDispatcher.onItemLost(foundItems.get(i))
                }
            }
        }
    }

    override fun onItemLost(aItem: Item?) {
    }

    override fun onQuestActivated(aQuest: Quest?) {
        // EventDispatcher only forwards a real quest; `?: return` replaces the Java's immediate
        // dereference (the NPE) with the same no-op the other listeners are.
        val quest = aQuest ?: return
        if (!mLivingQuests.containsKey(quest.id)) {
            mLivingQuests.put(quest.id, quest)
            if (quest.startQuestDialogId != null) {
                EventDispatcher.onStartDialog(
                    DialogsManager.getDialog(quest.startQuestDialogId)
                )
            }
        }
        // updateQuestProfile keys the save on the id; an id-less quest has nothing to save under.
        quest.id?.let { Profile.getInstance().updateQuestProfile(it, quest) }
    }

    fun activateQuestIfAllDependenciesCompleted(aQuest: Quest) {
        var isAllDependenciesCompleted = true

        // A local for the guarded list: a public var across packages cannot be smart-cast, which is
        // what the `!!` after the null test was papering over. An empty list means "no dependencies",
        // exactly what the Java's null branch meant.
        val required = aQuest.requiredCompletedQuest ?: ArrayList()
        for (requiredId in required) {
            val dependenciyQuest = mQuests[requiredId]
            // Unguarded, as it was: a requiredCompletedQuest naming an id that quests.json does not
            // list throws here rather than being skipped.
            if (!dependenciyQuest!!.isCompleted()) {
                isAllDependenciesCompleted = false
                break
            }
        }
        if (isAllDependenciesCompleted) {
            aQuest.setActivated(true)
            EventDispatcher.onQuestActivated(aQuest)
        }
    }

    private fun internalQuestcompleted(aQuest: Quest) {
        //Gdx.app.debug("QestManager", "quest completed " + aQuest.id);

        if (aQuest.id == MyGame.QUEST_FINAL_ID) {
            Profile.getInstance().gameMode = Profile.GAME_MODE.MODE_FINAL
        }
        updateItemsFromFoundTask(aQuest)
        // The reward lists are locals for the same smart-cast reason as in
        // activateQuestIfAllDependenciesCompleted; absent lists reward nothing.
        val itemsReward = aQuest.itemsReward ?: ArrayList()
        for (itemID in itemsReward) {
            EventDispatcher.onItemFound(ItemFactory.getInventoryItem(itemID))
        }
        val effectsReward = aQuest.effectsReward ?: ArrayList()
        for (effectType in effectsReward) {
            EventDispatcher.onEffectFound(effectType)
        }
        EventDispatcher.onGameEvent(aQuest.id)

        for (quest in mQuests.values) {
            if (!mLivingQuests.containsKey(quest.id) &&
                !mCompletedQuests.containsKey(quest.id) &&
                !quest.requiredCompletedQuest.isNullOrEmpty()
            ) {
                activateQuestIfAllDependenciesCompleted(quest)
            }
        }

        EventDispatcher.onQuestCompleted(aQuest)
        if (mLivingQuests.containsKey(aQuest.id)) {
            mLivingQuests.remove(aQuest.id)
        }
        if (!mCompletedQuests.containsKey(aQuest.id)) {
            mCompletedQuests.put(aQuest.id, aQuest)
        }
        aQuest.setActivated(false)
        // updateQuestProfile keys the save on the id; an id-less quest is already in the maps above,
        // it just has nothing to save under (the Java's id!! was an NPE for that).
        aQuest.id?.let { Profile.getInstance().updateQuestProfile(it, aQuest) }
    }

    override fun onQuestCompleted(aQuest: Quest?) {
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {
    }

    override fun onInventoryChanged(aPlayer: Player?) {
        mCurrentPlayer = aPlayer
    }
}
