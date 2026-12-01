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
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.screens.GameScreen

/**
 * Created by vincent on 01/07/2016.
 */

// Controller 3's gesture loop, but the per-obstacle test is ShapeUtils.poygoneCollide with a swept
// velocity (computeVelocityForDisplacement) instead of the plain overlaps()+segmentIntersectShape pair.
// Not constructed by anything (GameScreen uses controller 5).
class CharacterMoveController4(private val camera: OrthographicCamera) : GestureDetector.GestureAdapter() {

    private val mCursorPoint = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    private var mPathSpot: Shape<*>? = null
    private var mPointer = -1

    private var mLastPoint = Vector2()

    // mTmp1/mTmp2 belong to the overlaps()+segmentIntersectShape loop of controllers 2/3; this class
    // went to poygoneCollide instead and never reads them. Unused in the Java too. Kept + suppressed.
    @Suppress("unused")
    private var mTmp1 = Vector2()

    @Suppress("unused")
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

            var hasCollision = false
            val mov = Vector2(delta.x, delta.y)
            val vel = Vector2()
            PathMap.computeVelocityForDisplacement(vel, delta.x.toDouble(), delta.y.toDouble(), PathHero.HERO_VELOCITY)

            // collision data
            val nColl = Vector2()
            val tColl = ShapeUtils.MutableFloat(1f)
            val spot = mPathSpot!!
            val entities = entities
            if (entities != null && entities.size() > 0) {
                for (entity in entities) {
                    val collision = entity.getComponent(CollisionObstacleComponent::class.java)!!
                    if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                        (collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0
                    ) {
                        // collision.mShape!! — poygoneCollide takes a non-null Shape<*>, and the Java's
                        // dereference inside it is where a shapeless obstacle used to throw.
                        if (ShapeUtils.poygoneCollide(spot, collision.mShape!!, vel, nColl, tColl)) {
                            if (tColl.value < 0) {
                                // separation
                                // m_xPosition[0] -= Ncoll * (tcoll * 1.01f);
                                hasCollision = true
                                nColl.setLength(-tColl.value * 1.1f)
                                mLastPoint.set(mLastPoint.x + nColl.x, mLastPoint.y + nColl.y)
                                path!!.addPoint(mLastPoint.x, mLastPoint.y)
                                spot.setX(mLastPoint.x)
                                spot.setY(mLastPoint.y)
                                break
                            } else if (tColl.value > 0) {
                                vel.set(vel.x * tColl.value, vel.y * tColl.value)
                                if (mov.len2() >= vel.len2()) {
                                    // stop before collision
                                    vel.setLength(vel.len() * 0.9f)
                                    mLastPoint.set(mLastPoint.x + vel.x, mLastPoint.y + vel.y)
                                    path!!.addPoint(mLastPoint.x, mLastPoint.y)
                                    spot.setX(mLastPoint.x)
                                    spot.setY(mLastPoint.y)
                                    hasCollision = true
                                    break
                                }
                            }
                        }
                    }
                }
            }
            if (!hasCollision) {
                mLastPoint.set(mLastPoint.x + delta.x, mLastPoint.y + delta.y)
                path!!.addPoint(mLastPoint.x, mLastPoint.y)
                spot.setX(mLastPoint.x)
                spot.setY(mLastPoint.y)
            }
        }
        return true
    }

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
            // PathHero(offset) — the hero's half-width, so the swept spot is centred on the body. The
            // Java commented out the "+ heroShapeHalfWidth" on addPoint/set (the offset plays that role).
            path = PathHero(hero.getShapeRendering()!!.getWidth() / 2)
            hero.setPath(null)
            val bobPos = hero.getPosition()
            path!!.addPoint(bobPos.x, bobPos.y)
            mPathSpot = hero.getShapeCollision()!!.clone()
            mPathSpot!!.setX(bobPos.x)
            mPathSpot!!.setY(bobPos.y)
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(mPathSpot)
            last.set(mCursorPoint)
            mLastPoint.set(bobPos.x, bobPos.y)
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
            path = null
            (MyGame.getInstance().getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
        }
        return false
    }
}
