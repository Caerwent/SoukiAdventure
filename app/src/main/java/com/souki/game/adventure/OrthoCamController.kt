package com.souki.game.adventure

import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Vector3
import ktx.math.minusAssign

/**
 * Created by vincent on 14/06/2016.
 */

class OrthoCamController(private val camera: OrthographicCamera) : InputAdapter() {

    private val curr = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean {
        camera.unproject(curr.set(x.toFloat(), y.toFloat(), 0f))
        if (!(last.x == -1f && last.y == -1f && last.z == -1f)) {
            camera.unproject(delta.set(last.x, last.y, 0f))
            delta -= curr
            camera.position.add(delta.x, delta.y, 0f)
        }
        last.set(x.toFloat(), y.toFloat(), 0f)
        return false
    }

    override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        last.set(-1f, -1f, -1f)
        return false
    }
}
