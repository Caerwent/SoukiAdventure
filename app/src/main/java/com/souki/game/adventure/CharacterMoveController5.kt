package com.souki.game.adventure

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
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

// The live controller: GameScreen builds a CharacterMoveController5 and wires it into a GestureDetector
// (GameScreen L.159-160). It uses the predictive ShapeUtils.checkMove rather than controller 4's
// per-obstacle poygoneCollide.
class CharacterMoveController5(private val camera: OrthographicCamera) : GestureDetector.GestureAdapter() {

    private val mCursorPoint = Vector3()
    private val last = Vector3(-1f, -1f, -1f)
    private val delta = Vector3()

    // The moving copy of the hero's collision shape, cloned on touchDown and slid by pan(). Shape is
    // generic; the Java used the raw type, so the Kotlin is Shape<*>.
    private var mPathSpot: Shape<*>? = null
    private var mPointer = -1

    private var mLastPoint = Vector2()

    @Suppress("unused")
    private var mTmp1 = Vector2()

    @Suppress("unused")
    private var mTmp2 = Vector2()

    private var path: PathHero? = null

    private var isActive = false

    private var mMap: GameMap? = null

    // cm was ComponentMapper.getFor(...) in the Java but the entities are read through
    // entity.getComponent(...) directly, so the mapper was never used. Kept + suppressed.
    @Suppress("unused")
    private var cm: ComponentMapper<CollisionObstacleComponent> =
        ComponentMapper.getFor(CollisionObstacleComponent::class.java)

    // kotlin.Array<Entity>, not gdx Array: ShapeUtils.checkMove takes an Array<Entity>?, and ashley's
    // ImmutableArray.toArray(Class) hands back a real Entity[] (which *is* a kotlin.Array). The Java did
    // getEntitiesFor(...).toArray(Entity.class) for the same reason. No gdx Array import here on purpose:
    // it would shadow kotlin.Array and break this declaration.
    private var entities: Array<Entity>? = null

    // getPath() keeps the Java method name, not a `path` property: GameScreen calls
    // bobController.getPath() (GameScreen L.278), and a property named path would put a second getPath()
    // on the class next to the private field's accessor. Mirrors the InteractionHero note.
    fun getPath(): PathHero? = path

    fun setMap(aMap: GameMap) {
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

            last.set(mCursorPoint)

            val posFinale = Vector2()
            // No spot shape means the drag UI was never armed; returning true is what the too-close
            // branch above does, and the Java's mPathSpot!!/path!! were NPEs for that state.
            val spot = mPathSpot ?: return true
            val posTarget = Vector2(spot.getX() + delta.x, spot.getY() + delta.y)
            // The Java passed null for aShapeToIgnore and dereferenced posFinale after; checkMove always
            // writes posFinale before returning true, so the reads below are safe.
            if (ShapeUtils.checkMove(entities, spot, posTarget, null, posFinale, 5)) {
                spot.setX(posFinale.x)
                spot.setY(posFinale.y)
                mLastPoint.set(posFinale.x, posFinale.y)
                path?.addPoint(mLastPoint.x, mLastPoint.y)
            }
        }
        return true
    }

    // tap has no default in the GestureListener interface, so it is an override (the Java @Override'd
    // pan/touchDown/panStop and left tap unannotated, but the interface method still had to be
    // implemented — GestureAdapter provides the empty body this overrides).
    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        camera.unproject(mCursorPoint.set(x, y, 0f))

        val map = mMap
        // getPlayer() is the only genuinely nullable link now — getHero() became a non-null method in
        // wave 8, so the Java's hero null test is gone and the hero comes from the player local.
        val player = map?.getPlayer()
        if (player != null && player.getHero().shapeRendering.getBounds().contains(mCursorPoint.x, mCursorPoint.y)) {
            path?.destroy()
            path = PathHero()
            player.getHero().setPath(null)
            isActive = false
            (MyGame.instance.getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
            return true
        }
        return false
    }

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean {
        if (mPointer != -1 && mPointer != pointer) {
            return false
        }
        mPointer = pointer
        // Wave 6 ruling: getInstance() stays nullable through teardown; no engine simply means no
        // obstacle snapshot for this gesture.
        entities = EntityEngine.getInstance()
            ?.getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
            ?.toArray(Entity::class.java)

        camera.unproject(mCursorPoint.set(x, y, 0f))

        val map = mMap
        val player = map?.getPlayer()
        if (player != null && player.getHero().shapeRendering.getBounds().contains(mCursorPoint.x, mCursorPoint.y)) {
            path?.destroy()
            val hero = player.getHero()
            // The path and the spot are built in locals first: they become the fields and the values
            // handed to the screen, so the path!!/mPathSpot!! re-reads of the Java are one pass each.
            val newPath = PathHero(hero.shapeRendering.getWidth() / 2)
            path = newPath
            hero.setPath(null)
            val bobPos = hero.getPosition()
            newPath.addPoint(bobPos.x, bobPos.y)
            val spot = hero.shapeCollision.clone()
            mPathSpot = spot
            spot.setX(bobPos.x)
            spot.setY(bobPos.y)
            (MyGame.instance.getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(spot)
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
        val player = map?.getPlayer()
        if (player != null && isActive) {
            isActive = false
            player.getHero().setPath(path)
            path = null
            (MyGame.instance.getScreenType(MyGame.ScreenType.MainGame) as GameScreen).setSpotShape(null)
        }
        return false
    }
}
