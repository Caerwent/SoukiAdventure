package com.souki.game.adventure

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.screens.GameScreen

/**
 * Created by vincent on 01/07/2016.
 */

// Controller 2's loop moved onto GestureDetector pan()/tap() instead of touchDragged()/touchDown().
// Not constructed by anything (GameScreen uses controller 5). Same per-obstacle collision loop as 2; no
// predictive checkMove.
class CharacterMoveController3(private val camera: OrthographicCamera) : GestureDetector.GestureAdapter() {

    private val mCursorPoint = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    private var mPathSpot: Shape<*>? = null
    private var mPointer = -1

    private var mLastPoint = Vector2()
    private var mTmp1 = Vector2()
    private var mTmp2 = Vector2()
    private var path: PathHero? = null
    private var isActive = false
    private var mMap: GameMap? = null

    @Suppress("unused")
    private var cm: ComponentMapper<CollisionObstacleComponent> =
        ComponentMapper.getFor(CollisionObstacleComponent::class.java)

    private var entities: ImmutableArray<Entity>? = null

    fun getPath(): PathHero? = path

    fun setMap(aMap: GameMap?) {
        mMap = aMap
    }

    override fun pan(x: Float, y: Float, deltaX: Float, deltaY: Float): Boolean {
        if (!isActive)
            return false
        camera.unproject(mCursorPoint.set(x, y, 0f))

        val map = mMap
        if (map != null && !(last.x == -1f && last.y == -1f && last.z == -1f) &&
            !(last.x == mCursorPoint.x && last.y == mCursorPoint.y)
        ) {
            delta.set(mCursorPoint)
            delta.sub(last)

            if (delta.x * delta.x + delta.y * delta.y < PathHero.CHECK_RADIUS)
                return true

            //si delta.y > 0,5 touchDragged par dichotomie sur le segment delta

            last.set(mCursorPoint)
            val spot = mPathSpot!!
            mTmp1.set(spot.getX(), spot.getY())
            spot.setX(spot.getX() + delta.x)
            spot.setY(spot.getY() + delta.y)
            var hasCollision = false

            val entities = entities
            if (entities != null && entities.size() > 0) {
                for (entity in entities) {
                    val collision = entity.getComponent(CollisionObstacleComponent::class.java)!!
                    if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                        (collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0
                    ) {
                        if (ShapeUtils.overlaps(spot, collision.mShape)) {
                            hasCollision = true
                            break
                        } else {
                            mTmp2.set(spot.getX(), spot.getY())
                            hasCollision = ShapeUtils.segmentIntersectShape(mTmp1, mTmp2, collision.mShape!!)
                            if (hasCollision) {
                                break
                            }
                        }
                    }
                }
            }
            if (!hasCollision) {
                mLastPoint.set(mLastPoint.x + delta.x, mLastPoint.y + delta.y)
                path!!.addPoint(mLastPoint.x, mLastPoint.y)
            } else {
                spot.setX(spot.getX() - delta.x)
                spot.setY(spot.getY() - delta.y)
            }
        }
        return true
    }

    // tap: the Java had no @Override, but GestureListener declares it abstract and GestureAdapter's
    // empty body is what this overrides — so override it does (see controller 5's note).
    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        camera.unproject(mCursorPoint.set(x, y, 0f))

        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null &&
            map.getPlayer()!!.getHero().getShapeRendering()!!.getBounds().contains(mCursorPoint.x, mCursorPoint.y)
        ) {
            path?.destroy()
            path = PathHero()
            map.getPlayer()!!.getHero().setPath(null)
            isActive = false
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
            return true
        }
        return false
    }

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean {
        if (mPointer != -1 && mPointer != pointer) {
            return false
        }
        mPointer = pointer
        entities = EntityEngine.getInstance()!!
            .getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())

        camera.unproject(mCursorPoint.set(x, y, 0f))

        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null &&
            map.getPlayer()!!.getHero().getShapeRendering()!!.getBounds().contains(mCursorPoint.x, mCursorPoint.y)
        ) {
            val hero = map.getPlayer()!!.getHero()
            path?.destroy()
            path = PathHero()
            hero.setPath(null)
            val bobPos = hero.getPosition()
            val heroShapeHalfWidth = hero.getShapeRendering()!!.getWidth() / 2
            path!!.addPoint(bobPos.x + heroShapeHalfWidth, bobPos.y)
            mPathSpot = hero.getShapeCollision()!!.clone()
            mPathSpot!!.setX(bobPos.x)
            mPathSpot!!.setY(bobPos.y)
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(mPathSpot)
            last.set(mCursorPoint)
            mLastPoint.set(bobPos.x + heroShapeHalfWidth, bobPos.y)
            isActive = true
        }
        return false
    }

    override fun panStop(x: Float, y: Float, pointer: Int, button: Int): Boolean {
        if (mPointer != pointer)
            return false
        last.set(-1f, -1f, -1f)
        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null && isActive) {
            isActive = false
            map.getPlayer()!!.getHero().setPath(path)
            // The Java nulled path here (unlike controller 2's touchUp, which left it); reproduced.
            path = null
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
        }
        return false
    }
}
