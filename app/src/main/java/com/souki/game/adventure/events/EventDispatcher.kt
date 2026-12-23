package com.souki.game.adventure.events

import com.souki.game.adventure.dialogs.GameDialog
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.interactions.InteractionEvent
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.player.Player
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestTask

/**
 * Created by vincent on 12/01/2017.
 */

// The hub every game event flows through: it holds one ListenerList per event family and implements
// the listener interfaces itself, so any subsystem that talks to the dispatcher directly can also be
// one of its listeners.
//
// Each event family is one ListenerList, so every fire is a single forEach over a snapshot. Nothing is
// synchronized: nothing in app/src/main ever runs off the render thread (no Thread/Executor/postRunnable
// anywhere), so there is nothing to guard. Events dispatch straight to the listeners, with no queue.
//
// It is an object because there is only ever one shared hub, created on first touch.
//
// The onXxx parameters are nullable: each implementation decides for itself which of those nulls are
// real.
object EventDispatcher : IDialogListener, IItemListener, IQuestListener, IPlayerListener, ISystemEventListener, IGameEventListener, IInteractionEventListener {

    private val gameEventsListeners = ListenerList<IGameEventListener>()
    private val dialogListeners = ListenerList<IDialogListener>()
    private val itemListeners = ListenerList<IItemListener>()
    private val questListeners = ListenerList<IQuestListener>()
    private val playerListeners = ListenerList<IPlayerListener>()
    private val systemEventListeners = ListenerList<ISystemEventListener>()
    private val interactionEventListeners = ListenerList<IInteractionEventListener>()

    override fun onGameEvent(aGameEvent: String?) {
        gameEventsListeners.forEach { it.onGameEvent(aGameEvent) }
    }

    fun addGameEventListener(aListener: IGameEventListener) = gameEventsListeners.add(aListener)

    fun removeGameEventListener(aListener: IGameEventListener) = gameEventsListeners.remove(aListener)

    fun addDialogListener(aListener: IDialogListener) = dialogListeners.add(aListener)

    fun removeDialogListener(aListener: IDialogListener) = dialogListeners.remove(aListener)

    override fun onStartDialog(aDialog: GameDialog?) {
        dialogListeners.forEach { it.onStartDialog(aDialog) }
    }

    override fun onStopDialog(aDialog: GameDialog?) {
        dialogListeners.forEach { it.onStopDialog(aDialog) }
    }

    fun addItemListener(aListener: IItemListener) = itemListeners.add(aListener)

    fun removeItemListener(aListener: IItemListener) = itemListeners.remove(aListener)

    override fun onItemFound(aItem: Item?) {
        itemListeners.forEach { it.onItemFound(aItem) }
    }

    override fun onItemLost(aItem: Item?) {
        itemListeners.forEach { it.onItemLost(aItem) }
    }

    fun addQuestListener(aListener: IQuestListener) = questListeners.add(aListener)

    fun removeQuestListener(aListener: IQuestListener) = questListeners.remove(aListener)

    override fun onQuestActivated(aQuest: Quest?) {
        questListeners.forEach { it.onQuestActivated(aQuest) }
    }

    override fun onQuestCompleted(aQuest: Quest?) {
        questListeners.forEach { it.onQuestCompleted(aQuest) }
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {
        questListeners.forEach { it.onQuestTaskCompleted(aQuest, aTask) }
    }

    fun addPlayerListener(aListener: IPlayerListener) = playerListeners.add(aListener)

    fun removePlayerListener(aListener: IPlayerListener) = playerListeners.remove(aListener)

    override fun onInventoryChanged(aPlayer: Player?) {
        playerListeners.forEach { it.onInventoryChanged(aPlayer) }
    }

    fun addSystemEventListener(aListener: ISystemEventListener) = systemEventListeners.add(aListener)

    fun removeSystemEventListener(aListener: ISystemEventListener) = systemEventListeners.remove(aListener)

    override fun onNewMapRequested(aMapId: String?, aTownPortalInfo: MapTownPortalInfo?) {
        systemEventListeners.forEach { it.onNewMapRequested(aMapId, aTownPortalInfo) }
    }

    override fun onMapReloadRequested(aMapId: String?, aFromMapId: String?) {
        systemEventListeners.forEach { it.onMapReloadRequested(aMapId, aFromMapId) }
    }

    override fun onMapLoaded(aMap: GameMap) {
        systemEventListeners.forEach { it.onMapLoaded(aMap) }
    }

    override fun onMapUnloaded(aMapName: String?) {
        systemEventListeners.forEach { it.onMapUnloaded(aMapName) }
    }

    override fun onNewSelectedEffect(aEffectType: Effect.Type?) {
        systemEventListeners.forEach { it.onNewSelectedEffect(aEffectType) }
    }

    override fun onEffectFound(aEffectType: Effect.Type?) {
        systemEventListeners.forEach { it.onEffectFound(aEffectType) }
    }

    override fun onNewHelpPage() {
        systemEventListeners.forEach { it.onNewHelpPage() }
    }

    fun addInteractionEventListener(aListener: IInteractionEventListener) = interactionEventListeners.add(aListener)

    fun removeInteractionEventListener(aListener: IInteractionEventListener) = interactionEventListeners.remove(aListener)

    override fun onInteractionEvent(aEvent: InteractionEvent?) {
        interactionEventListeners.forEach { it.onInteractionEvent(aEvent) }
    }
}
