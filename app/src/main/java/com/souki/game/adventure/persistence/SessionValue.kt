package com.souki.game.adventure.persistence

import kotlinx.serialization.Serializable

// One value stored in the per-run GameSession.
//
// kotlinx.serialization cannot serialise an `Any`, so the set of possible values has to be closed.
// The game stores exactly these: a flag, a counter, a string, a grid, and an explicit null.
//
// Being sealed means readers carry no casts: get<BoolValue>(...) returns a BoolValue or null, so a
// wrong expectation is a compile error instead of a ClassCastException at map load.
@Serializable
sealed interface SessionValue {

    // The two primitives take a nullable boxed value on purpose: the null check belongs in `put`, where
    // it is free, rather than in a constructor that demands a non-null value — that would push the check
    // onto every call site as a `!!`, which is exactly what once crashed the GLThread on map unload.
    @Serializable
    data class BoolValue(val value: Boolean?) : SessionValue

    @Serializable
    data class IntValue(val value: Int?) : SessionValue

    @Serializable
    data class StringValue(val value: String?) : SessionValue

    // The sliding puzzle board.
    @Serializable
    data class GridValue(val rows: List<List<Int>>) : SessionValue {

        constructor(grid: Array<IntArray>) : this(grid.map { row -> row.toList() })

        fun toGrid(): Array<IntArray> = Array(rows.size) { r ->
            IntArray(rows[r].size) { c -> rows[r][c] }
        }
    }

    // A value the code explicitly stored as null. Serializing null callers rely on it to tell "stored
    // as null" from "never stored".
    @Serializable
    object NullValue : SessionValue
}

