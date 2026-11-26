package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// One value stored in the per-run GameSession.
//
// The session map used to be Map<String, Object> and every reader cast the result back:
//     Boolean isDestroyed = (Boolean) GameSession.getInstance().getSessionDataForMapAndEntity(...)
//     int[][] puzzleState = (int[][]) aGameSession.getSessionDataForMapAndEntity(...)
// com.badlogic.gdx.utils.Json preserved the leaf type by writing its JVM class name and calling
// Class.forName on the way back. kotlinx.serialization cannot serialise an Any at all, so the set of
// possible values has to be closed. What the 24 real call sites actually store is exactly these: a
// flag, a counter, a string, the sliding-puzzle grid, and an explicit null.
//
// Being sealed also means the casts can go away once the call sites migrate: get<BoolValue>(...)
// returns a BoolValue or null, so a wrong expectation becomes a compile error instead of a
// ClassCastException at map load.
@Serializable
sealed interface SessionValue {

    @Serializable
    data class BoolValue(val value: Boolean) : SessionValue

    @Serializable
    data class IntValue(val value: Int) : SessionValue

    @Serializable
    data class StringValue(val value: String) : SessionValue

    // The sliding puzzle board, previously persisted as a raw int[][].
    @Serializable
    data class GridValue(val rows: List<List<Int>>) : SessionValue {

        constructor(grid: Array<IntArray>) : this(grid.map { row -> row.toList() })

        fun toGrid(): Array<IntArray> = Array(rows.size) { r ->
            IntArray(rows[r].size) { c -> rows[r][c] }
        }
    }

    // A value the code explicitly stored as null. gdx wrote JSON null and read it back as null, and
    // the callers rely on that to tell "stored as null" from "never stored".
    @Serializable
    object NullValue : SessionValue
}

// The value a Java caller expects back from getSessionDataForMapAndEntity.
internal fun SessionValue.toJavaValue(): Any? = when (this) {
    is SessionValue.BoolValue -> value
    is SessionValue.IntValue -> value
    is SessionValue.StringValue -> value
    is SessionValue.GridValue -> toGrid()
    is SessionValue.NullValue -> null
}

// The storage form of a value a Java caller passed to putSessionDataForMapAndEntity, or null when the
// type is not one the game has ever stored. The caller decides what to do with that.
internal fun Any?.toSessionValue(): SessionValue? = when (this) {
    null -> SessionValue.NullValue
    is Boolean -> SessionValue.BoolValue(this)
    is Int -> SessionValue.IntValue(this)
    is String -> SessionValue.StringValue(this)
    // Java int[][] arrives as Array<IntArray>; only that exact shape is a grid.
    is Array<*> -> if (size == 0 || all { it is IntArray }) {
        SessionValue.GridValue(Array(size) { r -> (this[r] as IntArray) })
    } else {
        null
    }

    else -> null
}
