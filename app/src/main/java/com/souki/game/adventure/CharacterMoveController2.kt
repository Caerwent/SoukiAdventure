package com.souki.game.adventure

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.OrthographicCamera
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

// Superseded by CharacterMoveController5 (the live one) and by controllers 3/4. Nothing constructs it,
// but it is kept: the project is being converted, not pruned. Structurally it is controller 3 on raw
// touch events instead of gestures — same per-obstacle overlaps()/segmentIntersectShape() loop, no
// predictive checkMove.
class CharacterMoveController2(private val camera: OrthographicCamera) : InputAdapter() {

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

    // cm: declared ComponentMapper.getFor(...) but the loop below reads
    // entity.getComponent(...) directly, so the mapper was never used (Java and Kotlin alike).
    @Suppress("unused")
    private var cm: ComponentMapper<CollisionObstacleComponent> =
        ComponentMapper.getFor(CollisionObstacleComponent::class.java)

    // ImmutableArray (gdx), as the Java had it: this controller does not go through checkMove, so it
    // iterates the ashley result directly rather than flattening to a Kotlin Array.
    private var entities: ImmutableArray<Entity>? = null

    // getPath() keeps the Java name rather than a `path` property (see controllers 5 and InteractionHero).
    fun getPath(): PathHero? = path

    fun setMap(aMap: GameMap?) {
        mMap = aMap
    }

    override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean {
        if (mPointer != pointer)
            return false
        if (!isActive)
            return false
        camera.unproject(mCursorPoint.set(x.toFloat(), y.toFloat(), 0f))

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
                    // getComponent can return null; the Java dereferenced collision.mType straight
                    // away, so an entity in this family without the component threw. !! keeps that.
                    val collision = entity.getComponent(CollisionObstacleComponent::class.java)!!
                    if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                        (collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0
                    ) {
                        // collision.mShape is nullable; the Java passed it to overlaps()/segmentIntersectShape
                        // which dereference it. !! marks the same spot that always threw on a shapeless
                        // obstacle.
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

    override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        if (mPointer != -1 && mPointer != pointer) {
            return false
        }
        mPointer = pointer
        entities = EntityEngine.getInstance()!!
            .getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())

        camera.unproject(mCursorPoint.set(x.toFloat(), y.toFloat(), 0f))

        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null &&
            map.getPlayer()!!.getHero().getShapeRendering()!!.getBounds().contains(mCursorPoint.x, mCursorPoint.y)
        ) {
            val hero = map.getPlayer()!!.getHero()
            path?.destroy()
            path = PathHero()
            hero.setVelocity(0f, 0f)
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

    override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean {
        if (mPointer != pointer)
            return false
        last.set(-1f, -1f, -1f)
        val map = mMap
        if (map != null && map.getPlayer() != null && map.getPlayer()!!.getHero() != null && isActive) {
            isActive = false
            map.getPlayer()!!.getHero().setPath(path)
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
        }
        return false
    }
}
