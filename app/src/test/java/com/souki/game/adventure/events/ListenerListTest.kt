package com.souki.game.adventure.events

import org.junit.Assert.assertEquals
import org.junit.Test

// Proves the three properties EventDispatcher relies on since wave 10 replaced its seven
// synchronized ArrayList trios: add is idempotent, forEach iterates a snapshot (a listener removing
// itself mid-iteration neither crashes the walk nor is skipped by the current one), and remove of an
// unknown listener is a no-op.
class ListenerListTest {

    @Test
    fun addSameListenerTwiceStoresItOnce() {
        val list = ListenerList<String>()
        list.add("a")
        list.add("a")
        assertEquals(1, list.size)
    }

    @Test
    fun listenerRemovingItselfDuringForEachDoesNotCrashAndIsGoneNextTime() {
        val list = ListenerList<String>()
        val seen = mutableListOf<String>()
        list.add("a")
        list.add("b")
        list.forEach { l ->
            seen.add(l)
            if (l == "a") list.remove("a")
        }
        assertEquals(listOf("a", "b"), seen) // snapshot: no ConcurrentModificationException, "b" still reached

        seen.clear()
        list.forEach { seen.add(it) }
        assertEquals(listOf("b"), seen) // the removal took effect for the next dispatch
    }

    @Test
    fun removeUnknownListenerChangesNothing() {
        val list = ListenerList<String>()
        list.add("a")
        list.remove("zzz")
        assertEquals(1, list.size)
    }
}
