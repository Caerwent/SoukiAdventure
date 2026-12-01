package com.souki.game.adventure

import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.math.Plane
import com.badlogic.gdx.math.Vector3

/**
 * Created by vincent on 28/06/2016.
 */

class IsoCamController(private val camera: Camera) : InputAdapter() {

    // xzPlane and intersection belonged to the ray-pick version of touchDragged, which the Java had
    // already commented out. They are kept exactly as the Java kept them — unused, but visible — and
    // the suppression is what the Java's own comment block was doing.
    @Suppress("unused")
    private val xzPlane = Plane(Vector3(0f, 1f, 0f), 0f)

    @Suppress("unused")
    private val intersection = Vector3()

    private val curr = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean {
        /* Ray pickRay = camera.getPickRay(x, y);
         Intersector.intersectRayPlane(pickRay, xzPlane, curr);
         if (!(last.x == -1 && last.y == -1 && last.z == -1)) {
             pickRay = camera.getPickRay(last.x, last.y);
             Intersector.intersectRayPlane(pickRay, xzPlane, delta);
             delta.sub(curr);
             camera.position.add(delta.x, delta.y, 0);
         }
         last.set(x, y, 0);*/
        camera.unproject(curr.set(x.toFloat(), y.toFloat(), 0f))

        if (!(last.x == -1f && last.y == -1f && last.z == -1f)) {
            camera.unproject(delta.set(last.x, last.y, 0f))
            delta.sub(curr)
            camera.position.add(delta.x, delta.y, 0f)
        }
        last.set(x.toFloat(), y.toFloat(), 0f)
        return true
    }

    override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        last.set(-1f, -1f, -1f)
        return false
    }
}
