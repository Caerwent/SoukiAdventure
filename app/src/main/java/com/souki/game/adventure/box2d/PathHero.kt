package com.souki.game.adventure.box2d


import com.badlogic.ashley.core.Entity
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.PathComponent

/**
 * Created by vincent on 20/07/2016.
 */

class PathHero : PathMap {
    // Redeclared in Java with its own value (0.01f) and read as a static field by the
    // CharacterMoveControllers, hence `const val` + @JvmField. PathMap.CHECK_RADIUS (0.05f) is a static
    // of the superclass too and stays untouched — same shadowing as in Java.
    companion object {
        @JvmField
        val CHECK_RADIUS: Float = 0.01f

        @JvmField
        val HERO_VELOCITY: Float = 3f
    }

    // package-private in Java, and no Java caller outside the package touches them.
    var entity: Entity? = null
    var mOffset: Float = 0f

    constructor() : this(0f)

    constructor(aOffset: Float) : super("path_hero") {
        mOffset = aOffset
        setLoop(false)
        setRevert(false)
        setVelocityCte(HERO_VELOCITY)
        entity = Entity()
        entity!!.add(PathComponent(this))
        // EntityEngine.getInstance() is nullable on the Kotlin side (the Java callers null-check it).
        EntityEngine.getInstance()?.addEntity(entity)
    }

    constructor(aPath: PathMap) : super("path_hero") {
        // Kotlin cannot read the protected supertype members through *another* instance the way the
        // Java subclass did, so the copy goes through package-private views of the very same fields.
        positions = aPath.positionsForCopy
        mVelocity = aPath.velocityForCopy
        currentPointIndex = aPath.currentPointIndexForCopy
        nextPointIndex = aPath.nextPointIndexForCopy
        mIsCompleted = aPath.completedForCopy

        isRevert = aPath.revertForCopy
        isLoop = aPath.loopForCopy
        lastTime = aPath.lastTimeForCopy

        entity = null
    }

    fun destroy() {
        val engine = EntityEngine.getInstance()
        if (entity != null && engine != null) {
            engine.removeEntity(entity)
            entity = null
        }
    }

    fun render(renderer: ShapeRenderer) {
        for (i in currentPointIndex until positions.size - 1) {
            val pointStart = positions.get(i)
            val pointEnd = positions.get(i + 1)
            renderer.line(pointStart.x + mOffset, pointStart.y, 0f, pointEnd.x + mOffset, pointEnd.y, 0f, Color.YELLOW, Color.YELLOW)
        }
    }
}
