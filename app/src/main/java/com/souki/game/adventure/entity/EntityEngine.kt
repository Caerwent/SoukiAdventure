package com.souki.game.adventure.entity

import com.badlogic.ashley.core.Engine

/**
 * Created by vincent on 07/07/2016.
 */

object EntityEngine {

    // Stays a backing field rather than `var instance: Engine?`: Java callers compare
    // `EntityEngine.getInstance() != null`, which needs a function that can return null. A Kotlin
    // property would hand them getInstance()/setInstance() and a non-null type.
    private var s_engine: Engine? = null

    @JvmStatic
    fun createInstance() {
        s_engine = Engine()
    }

    @JvmStatic
    fun getInstance(): Engine? {
        return s_engine
    }

    @JvmStatic
    fun destroyInstance() {
        if (s_engine != null) {
            s_engine!!.removeAllEntities()
            s_engine = null
        }
    }
}
