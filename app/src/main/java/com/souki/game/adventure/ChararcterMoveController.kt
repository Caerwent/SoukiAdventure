package com.souki.game.adventure

import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PolygonShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.map.GameMap

/**
 * Created by vincent on 01/07/2016.
 */

// The first touch-drag controller, and the only one of the five that is not a GestureDetector: it
// drags the finger over the map and appends points to the hero's path. GameScreen instantiates
// CharacterMoveController5, so nothing constructs this class — it is kept because the project is being
// converted, not pruned, and because it is the only one that does the "slide along an axis" fallback
// below. (The misspelled name is the Java's; renaming it is wave 9.)
class ChararcterMoveController(private val camera: OrthographicCamera) : InputAdapter() {

    private val mCursorPoint = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    // The two circles are only ever moved and read back into mTouchSpotPoint / mPathSpotPoint, which is
    // why the Java reads .x and .y off them rather than the accessors.
    private var mPathSpot = Circle(0f, 0f, 0f)
    private var mTouchSpot = Circle(0f, 0f, 0f)

    private var mLastPoint = Vector2()
    private var mTouchSpotPoint = Vector2()
    private var mPathSpotPoint = Vector2()

    private var path: PathHero? = null

    // private: `public boolean isActive` in the Java, but read only inside this class (the other four
    // controllers are the same story). setMap() is the only outside door to this controller's state.
    private var isActive = false

    private var mMap: GameMap? = null

    // setMap is the one public entry the game uses (GameScreen calls it on the live controller); here it
    // also sizes the two spots off the hero's collision bounds. The Java dereferenced the whole chain
    // with no guards, so a map without a hero threw — the !! marks the same three hops.
    fun setMap(aMap: GameMap?) {
        mMap = aMap
        val hero = aMap!!.getPlayer()!!.getHero()
        val collision = hero.getShapeCollision()!!
        val radius = Math.max(collision.getWidth(), collision.getHeight()) / 2
        mPathSpot = Circle(0f, 0f, radius)
        mTouchSpot = Circle(0f, 0f, radius)
    }

    override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean {
        if (!isActive)
            return false
        camera.unproject(mCursorPoint.set(x.toFloat(), y.toFloat(), 0f))

        val map = mMap
        if (map != null && !(last.x == -1f && last.y == -1f && last.z == -1f)) {
            camera.unproject(delta.set(last.x, last.y, 0f))
            delta.sub(mCursorPoint)

            if (Math.sqrt((delta.x * delta.x + delta.y * delta.y).toDouble()) < 0.1)
                return true

            var nextPoint: Vector2? = null
            var tmpNextPoint: Vector2? = null

            mTouchSpotPoint.set(mCursorPoint.x, mCursorPoint.y)
            mTouchSpot.setPosition(mTouchSpotPoint.x, mTouchSpotPoint.y)
            mPathSpot.setPosition(mLastPoint.x - delta.x, mLastPoint.y - delta.y)
            mPathSpotPoint.set(mPathSpot.x, mPathSpot.y)
            val intersection = Vector2()

            val collisions = map.getBodiesCollision()
            if (collisions.size > 0) {
                // The Java had a single `for (Shape shape : collisions)` with two `break`s in the else
                // branch. Each break exits that loop and control falls straight to the tmpNextPoint /
                // nextPoint merge below the loop, which is exactly what a Kotlin `break` does here. No
                // label and no flag are needed: there is only one loop.
                for (shape in collisions) {
                    if (shape.getType() != Shape.Type.POLYGON)
                        continue
                    // !! / cast: the Java cast (PolygonShape) with no check, after testing the type.
                    val poly = (shape as PolygonShape).getShape()

                    // search for the nearest polygon segment on last point and touch point segment
                    if (!Intersector.intersectSegmentPolygon(mLastPoint, mTouchSpotPoint, poly) &&
                        !ShapeUtils.overlaps(poly, mTouchSpot)
                    ) {
                        tmpNextPoint = mTouchSpotPoint
                    } else if (!ShapeUtils.overlaps(poly, mPathSpot)) {
                        tmpNextPoint = mPathSpotPoint
                    } else {
                        tmpNextPoint = null

                        intersection.set(mTouchSpotPoint.x, mLastPoint.y)
                        if (!Intersector.intersectSegmentPolygon(mLastPoint, intersection, poly)) {
                            nextPoint = intersection
                            break
                        }

                        intersection.set(mLastPoint.x, mTouchSpotPoint.y)
                        if (!Intersector.intersectSegmentPolygon(mLastPoint, intersection, poly)) {
                            nextPoint = intersection
                            break
                        }
                    }
                }
                if (nextPoint == null && tmpNextPoint != null)
                    nextPoint = tmpNextPoint
            } else {
                nextPoint = mTouchSpotPoint
            }

            if (nextPoint != null) {
                if (nextPoint.dst2(mLastPoint) > PathHero.CHECK_RADIUS) {
                    path!!.addPoint(nextPoint.x, nextPoint.y)
                    mLastPoint.set(nextPoint)
                }
            }
        }
        last.set(x.toFloat(), y.toFloat(), 0f)
        return true
    }

    override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        camera.unproject(mCursorPoint.set(x.toFloat(), y.toFloat(), 0f))
        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null &&
            map.getPlayer()!!.getHero().getShapeCollision()!!.getBounds().contains(mCursorPoint.x, mCursorPoint.y)
        ) {
            path?.destroy()
            val hero = map.getPlayer()!!.getHero()
            path = PathHero()
            val bobPos = hero.getPosition()
            path!!.addPoint(bobPos.x, bobPos.y)
            mLastPoint.set(mCursorPoint.x, mCursorPoint.y)
            mTouchSpotPoint.set(mCursorPoint.x, mCursorPoint.y)
            mPathSpot.setPosition(mCursorPoint.x, mCursorPoint.y)
            mTouchSpot.setPosition(mCursorPoint.x, mCursorPoint.y)
            isActive = true
        }
        return false
    }

    override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        last.set(-1f, -1f, -1f)
        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null && isActive) {
            isActive = false
            map.getPlayer()!!.getHero().setPath(path)
        }
        return false
    }
}
