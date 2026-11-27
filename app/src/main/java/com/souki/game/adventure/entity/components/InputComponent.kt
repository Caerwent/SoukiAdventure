package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.gdx.input.GestureDetector

/**
 * Created by vincent on 12/01/2017.
 */

class InputComponent(protected val mInputProcessor: GestureDetector.GestureListener?) : Component {

    fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        val processor = mInputProcessor
        if (processor != null) {
            return processor.tap(x, y, count, button)
        } else return false
    }

}
