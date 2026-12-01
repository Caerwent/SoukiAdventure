package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// One value stored in the per-run GameSession.
//
// The session map used to be Map<String, Object> and every reader cast the result back:
//     Boolean isDestroyed = (Boolean) GameSession.getInstance().getSessionDataForMapAndEntity(...)
//     int[][] puzzleState = (int[][]) aGameSession.getSessionDataForMapAndEntity(...)
// com.badlogic.gdx.utils.Json preserved the leaf type by writing its JVM class name and calling
// Class.forName on the way back. kotlinx.serialization cannot serialise an Any at all, so the set of
// possible values has to be closed. What every call site in the game actually stores is exactly these:
// a flag, a counter, a string, the sliding-puzzle grid, and an explicit null.
//
// Being sealed also means the casts are gone: get<BoolValue>(...) returns a BoolValue or null, so a
// wrong expectation is a compile error instead of a ClassCastException at map load.
@Serializable
sealed interface SessionValue {

    // The two primitives take a nullable boxed value. Every writer in the game passed the Java a
    // primitive, so the boxing was never visible — but wrapping the leaf types in a constructor that
    // demanded a non-null value pushed the null check away from `put`, where it is free, onto the call
    // site, where it became a `!!`. That `!!` is what crashed the GLThread on map unload. `Integer` was
    // already nullable here for the same reason.
    @Serializable
    data class BoolValue(val value: Boolean?) : SessionValue

    @Serializable
    data class IntValue(val value: Int?) : SessionValue

    @Serializable
    data class StringValue(val value: String?) : SessionValue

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

