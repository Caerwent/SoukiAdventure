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

import java.util.ArrayList

/**
 * Created by vincent on 12/01/2017.
 */

class EventDispatcher : IDialogListener, IItemListener, IQuestListener, IPlayerListener, ISystemEventListener, IGameEventListener, IInteractionEventListener {
    // The listener lists stay ArrayList rather than MutableList, and are private vals: nothing outside
    // ever read them (all access goes through the add/remove/onXxx methods).
    private val mGameEventsListeners = ArrayList<IGameEventListener>()
    private val mDialogListeners = ArrayList<IDialogListener>()
    private val mItemListeners = ArrayList<IItemListener>()
    private val mQuestListeners = ArrayList<IQuestListener>()
    private val mPlayerListeners = ArrayList<IPlayerListener>()
    private val mSystemEventListeners = ArrayList<ISystemEventListener>()
    private val mInteractionEventListeners = ArrayList<IInteractionEventListener>()
    private val mEventsQueue = ArrayList<InteractionEvent>()

    // Kotlin only emits the warning because the commented-out processInteractionEvent() below is the
    // only other reader; the queue is kept exactly as it was in Java.
    override fun onGameEvent(aGameEvent: String?) {
        synchronized(mGameEventsListeners) {
            var listeners = arrayOfNulls<IGameEventListener>(mGameEventsListeners.size)
            listeners = mGameEventsListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onGameEvent(aGameEvent)
            }
        }
    }

    fun addGameEventListener(aListener: IGameEventListener) {
        synchronized(mGameEventsListeners) {
            if (!mGameEventsListeners.contains(aListener)) {
                mGameEventsListeners.add(aListener)
            }
        }
    }

    fun removeGameEventListener(aListener: IGameEventListener) {
        synchronized(mGameEventsListeners) {
            if (mGameEventsListeners.contains(aListener)) {
                mGameEventsListeners.remove(aListener)
            }
        }
    }

    fun addDialogListener(aListener: IDialogListener) {
        synchronized(mDialogListeners) {
            if (!mDialogListeners.contains(aListener)) {
                mDialogListeners.add(aListener)
            }
        }
    }

    fun removeDialogListener(aListener: IDialogListener) {
        synchronized(mDialogListeners) {
            if (mDialogListeners.contains(aListener)) {
                mDialogListeners.remove(aListener)
            }
        }
    }

    override fun onStartDialog(aDialog: GameDialog?) {
        synchronized(mDialogListeners) {
            var listeners = arrayOfNulls<IDialogListener>(mDialogListeners.size)
            listeners = mDialogListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onStartDialog(aDialog)
            }
        }
    }

    override fun onStopDialog(aDialog: GameDialog?) {
        synchronized(mDialogListeners) {
            var listeners = arrayOfNulls<IDialogListener>(mDialogListeners.size)
            listeners = mDialogListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onStopDialog(aDialog)
            }
        }
    }

    fun addItemListener(aListener: IItemListener) {
        synchronized(mItemListeners) {
            if (!mItemListeners.contains(aListener)) {
                mItemListeners.add(aListener)
            }
        }
    }

    fun removeItemListener(aListener: IItemListener) {
        synchronized(mItemListeners) {
            if (mItemListeners.contains(aListener)) {
                mItemListeners.remove(aListener)
            }
        }
    }

    override fun onItemFound(aItem: Item?) {
        synchronized(mItemListeners) {
            var listeners = arrayOfNulls<IItemListener>(mItemListeners.size)
            listeners = mItemListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onItemFound(aItem)
            }
        }
    }

    override fun onItemLost(aItem: Item?) {
        synchronized(mItemListeners) {
            var listeners = arrayOfNulls<IItemListener>(mItemListeners.size)
            listeners = mItemListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onItemLost(aItem)
            }
        }
    }

    fun addQuestListener(aListener: IQuestListener) {
        synchronized(mQuestListeners) {
            if (!mQuestListeners.contains(aListener)) {
                mQuestListeners.add(aListener)
            }
        }
    }

    fun removeQuestListener(aListener: IQuestListener) {
        synchronized(mQuestListeners) {
            if (mQuestListeners.contains(aListener)) {
                mQuestListeners.remove(aListener)
            }
        }
    }

    override fun onQuestActivated(aQuest: Quest?) {
        synchronized(mQuestListeners) {
            var listeners = arrayOfNulls<IQuestListener>(mQuestListeners.size)
            listeners = mQuestListeners.toArray(listeners)

            for (listener in listeners) {
                listener?.onQuestActivated(aQuest)
            }
        }
    }

    override fun onQuestCompleted(aQuest: Quest?) {
        synchronized(mQuestListeners) {
            var listeners = arrayOfNulls<IQuestListener>(mQuestListeners.size)
            listeners = mQuestListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onQuestCompleted(aQuest)
            }
        }
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {
        synchronized(mQuestListeners) {
            var listeners = arrayOfNulls<IQuestListener>(mQuestListeners.size)
            listeners = mQuestListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onQuestTaskCompleted(aQuest, aTask)
            }
        }
    }

    fun addPlayerListener(aListener: IPlayerListener) {
        synchronized(mPlayerListeners) {
            if (!mPlayerListeners.contains(aListener)) {
                mPlayerListeners.add(aListener)
            }
        }
    }

    fun removePlayerListener(aListener: IPlayerListener) {
        synchronized(mPlayerListeners) {
            if (mPlayerListeners.contains(aListener)) {
                mPlayerListeners.remove(aListener)
            }
        }
    }

    override fun onInventoryChanged(aPlayer: Player?) {
        synchronized(mPlayerListeners) {
            var listeners = arrayOfNulls<IPlayerListener>(mPlayerListeners.size)
            listeners = mPlayerListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onInventoryChanged(aPlayer)
            }
        }
    }

    fun addSystemEventListener(aListener: ISystemEventListener) {
        synchronized(mSystemEventListeners) {
            if (!mSystemEventListeners.contains(aListener)) {
                mSystemEventListeners.add(aListener)
            }
        }
    }

    fun removeSystemEventListener(aListener: ISystemEventListener) {
        synchronized(mSystemEventListeners) {
            if (mSystemEventListeners.contains(aListener)) {
                mSystemEventListeners.remove(aListener)
            }
        }
    }

    override fun onNewMapRequested(aMapId: String?, aTownPortalInfo: MapTownPortalInfo?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onNewMapRequested(aMapId, aTownPortalInfo)
            }
        }
    }

    override fun onMapReloadRequested(aMapId: String?, aFromMapId: String?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onMapReloadRequested(aMapId, aFromMapId)
            }
        }
    }

    override fun onMapLoaded(aMap: GameMap?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onMapLoaded(aMap)
            }
        }
    }

    override fun onMapUnloaded(aMapName: String?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onMapUnloaded(aMapName)
            }
        }
    }

    override fun onNewSelectedEffect(aEffectType: Effect.Type?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onNewSelectedEffect(aEffectType)
            }
        }
    }

    override fun onEffectFound(aEffectType: Effect.Type?) {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onEffectFound(aEffectType)
            }
        }
    }

    override fun onNewHelpPage() {
        synchronized(mSystemEventListeners) {
            var listeners = arrayOfNulls<ISystemEventListener>(mSystemEventListeners.size)
            listeners = mSystemEventListeners.toArray(listeners)
            for (listener in listeners) {
                listener?.onNewHelpPage()
            }
        }
    }

    fun addInteractionEventListener(aListener: IInteractionEventListener) {
        synchronized(mInteractionEventListeners) {
            if (!mInteractionEventListeners.contains(aListener)) {
                mInteractionEventListeners.add(aListener)
            }
        }
    }

    fun removeInteractionEventListener(aListener: IInteractionEventListener) {
        synchronized(mInteractionEventListeners) {
            if (mInteractionEventListeners.contains(aListener)) {
                mInteractionEventListeners.remove(aListener)
            }
        }
    }

    override fun onInteractionEvent(aEvent: InteractionEvent?) {
      /*  synchronized (mEventsQueue) {
            //Gdx.app.debug("DEBUG","--- onInteractionEvent --------");
            mEventsQueue.add(aEvent);
        }*/
        synchronized(mInteractionEventListeners) {

            var listeners = arrayOfNulls<IInteractionEventListener>(mInteractionEventListeners.size)
            listeners = mInteractionEventListeners.toArray(listeners)

            for (listener in listeners) {
                listener?.onInteractionEvent(aEvent)

            }

        }


    }
/*
    public void processInteractionEvent()
    {

        synchronized (mInteractionEventListeners) {
            synchronized (mEventsQueue) {
               // Gdx.app.debug("DEBUG","--- processInteractionEvent --------");
                InteractionEvent[] eventsQueue = new InteractionEvent[mEventsQueue.size()];
                eventsQueue = mEventsQueue.toArray(eventsQueue);
                IInteractionEventListener[] listeners = new IInteractionEventListener[mInteractionEventListeners.size()];
                listeners = mInteractionEventListeners.toArray(listeners);
                for (InteractionEvent event : eventsQueue) {

                    for (IInteractionEventListener listener : listeners) {
                        listener.onInteractionEvent(event);

                    }
                    mEventsQueue.remove(event);
                }
            }
        }
    }*/

    companion object {
        private var _instance: EventDispatcher? = null

        // A function rather than a property, so the name stays getInstance() for the ~30 callers that all
        // go through it (they were Java when this was written; they are Kotlin now, but a `val instance`
        // would still rename the call to `.instance`, so the function is the shape every caller wants).
        // The lazy "create on first use" is kept as it was, constructor public included — the Java class
        // never locked the singleton either.
        @JvmStatic
        fun getInstance(): EventDispatcher {
            var instance = _instance
            if (instance == null) {
                instance = EventDispatcher()
                _instance = instance
            }

            return instance
        }
    }
}
