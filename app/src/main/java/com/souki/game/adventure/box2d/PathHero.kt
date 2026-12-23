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
    // Redeclared with its own value (0.01f), shadowing PathMap.CHECK_RADIUS (0.05f) exactly as the
    // original did. The two CHECK_RADIUS values are distinct and callers qualify them by class name
    // (PathHero.CHECK_RADIUS vs PathMap.CHECK_RADIUS), so neither can be folded into the other.
    companion object {
        val CHECK_RADIUS: Float = 0.01f

        val HERO_VELOCITY: Float = 3f
    }

    // Module-visible rather than private: nothing outside the package needs them today, but the
    // package-wide visibility is deliberate.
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
        // EntityEngine.getInstance() is nullable through teardown, hence the safe call.
        EntityEngine.getInstance()?.addEntity(entity)
    }

    constructor(aPath: PathMap) : super("path_hero") {
        // Kotlin cannot read the protected supertype members through *another* instance, so the copy
        // goes through package-private views of the very same fields.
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
