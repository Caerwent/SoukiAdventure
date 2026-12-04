package com.souki.game.adventure.events

// A registration list with the three guarantees EventDispatcher needs: add is idempotent, remove of
// an unknown listener is a no-op, and forEach walks a snapshot, so a listener that registers or
// unregisters itself while being notified never disturbs the walk in progress. Replaces, wave 10,
// the per-event-type ArrayList + synchronized + toArray trios the Java left behind — the game runs
// single-threaded on the render thread, so no locking is involved.
internal class ListenerList<T> {

    private val listeners = mutableListOf<T>()

    val size: Int get() = listeners.size

    fun add(listener: T) {
        if (listener !in listeners) {
            listeners.add(listener)
        }
    }

    fun remove(listener: T) {
        listeners.remove(listener)
    }

    inline fun forEach(action: (T) -> Unit) {
        listeners.toList().forEach(action)
    }
}
