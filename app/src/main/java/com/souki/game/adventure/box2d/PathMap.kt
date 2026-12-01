package com.souki.game.adventure.box2d

import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.interactions.InteractionEvent

/**
 * Created by vincent on 03/02/2017.
 */

open class PathMap {
    // protected: PathHero's `PathHero(PathMap)` copy-constructor reads them as fields, which Kotlin
    // allows from a subclass in the same module.
    protected var positions: ArrayList<Vector2>
    protected var mVelocity = Vector2()
    protected var currentPointIndex: Int = 0
    protected var nextPointIndex: Int = 0
    protected var mIsCompleted = false
    protected var mId: String?

    // @JvmField is load-bearing here: a Boolean property named isRevert/isLoop/isLoopReversing generates
    // isRevert()/setRevert(Z)-style accessors, which collide with the explicit methods declared below —
    // and, because PathHero inherits them, with PathHero's own too. Verified with a real compile.
    @JvmField
    protected var isRevert = false

    @JvmField
    protected var isLoop = false

    @JvmField
    protected var isLoopReversing = false

    protected var lastTime: Float = 0f

    // CHECK_RADIUS is in the companion object below and the instance code reads it qualified as
    // `PathMap.CHECK_RADIUS`, which is what keeps it apart from PathHero's own 0.01f.

    // Public because InteractionMovable writes it directly.
    var mVelocityCte: Float = 2f
        set(aVelocity) {
            field = aVelocity
        }

    // Views of the protected state above, for PathHero's copy constructor: Kotlin — unlike Java —
    // does not let a subclass touch protected supertype members through another instance. They are
    // `internal`, so nothing outside this module (and no Java caller) can reach them.
    internal val positionsForCopy: ArrayList<Vector2>
        get() = positions
    internal val velocityForCopy: Vector2
        get() = mVelocity
    internal val currentPointIndexForCopy: Int
        get() = currentPointIndex
    internal val nextPointIndexForCopy: Int
        get() = nextPointIndex
    internal val completedForCopy: Boolean
        get() = mIsCompleted
    internal val revertForCopy: Boolean
        get() = isRevert
    internal val loopForCopy: Boolean
        get() = isLoop
    internal val lastTimeForCopy: Float
        get() = lastTime

    constructor(aId: String?) {
        mId = aId
        positions = ArrayList<Vector2>()
    }

    fun addPoint(x: Float, y: Float) {
        positions.add(Vector2(x, y))
    }

    fun reset() {
        currentPointIndex = 0
        nextPointIndex = getNextPoint()
        mIsCompleted = false
    }

    fun setVelocityCte(aVelocity: Float) {
        mVelocityCte = aVelocity
    }

    fun isLoop(): Boolean {
        return isLoop
    }

    fun setLoop(loop: Boolean) {
        isLoop = loop
    }

    fun isLoopReversing(): Boolean {
        return isLoopReversing
    }

    fun setLoopReversing(loop: Boolean) {
        isLoopReversing = loop
    }

    fun isRevert(): Boolean {
        return isRevert
    }

    fun setRevert(revert: Boolean) {
        isRevert = revert
    }

    fun isCompleted(): Boolean {
        return mIsCompleted
    }

    fun setCompleted(aIsCompleted: Boolean) {
        this.mIsCompleted = aIsCompleted
    }

    fun getCurrentPoint(): Vector2 {
        return positions.get(currentPointIndex)
    }

    fun getVelocityForPosAndTime(bodyPosition: Vector2, dT: Float, aSourceId: String?): Vector2 {
        lastTime += dT
        val nextPointPosition = positions.get(nextPointIndex)
        val d = nextPointPosition.dst2(bodyPosition)
        var hasLooped = false
        if (d < PathMap.CHECK_RADIUS) {
            currentPointIndex = nextPointIndex
            lastTime = 0f
            if (hasNextPoint()) {
                if (hasFinishPath()) {
                    val event = InteractionEvent(aSourceId, InteractionEvent.EventType.END_PATH.name, mId)
                    EventDispatcher.getInstance().onInteractionEvent(event)
                    hasLooped = true
                }
                nextPointIndex = getNextPoint()
                mIsCompleted = false
            } else {
                mIsCompleted = true
                mVelocity.set(0f, 0f)
                val event = InteractionEvent(aSourceId, InteractionEvent.EventType.END_PATH.name, mId)
                EventDispatcher.getInstance().onInteractionEvent(event)
            }

        }
        if (!mIsCompleted) {
            computeVelocity(bodyPosition, dT)
            if (hasLooped) {
                val event = InteractionEvent(aSourceId, InteractionEvent.EventType.START_PATH.name, mId)
                EventDispatcher.getInstance().onInteractionEvent(event)
            }
        }
        return mVelocity
    }

    protected fun hasFinishPath(): Boolean {
        return if (isRevert) {
            currentPointIndex <= 0
        } else {
            currentPointIndex >= positions.size - 1
        }
    }

    fun hasNextPoint(): Boolean {
        if (isLoop || isLoopReversing)
            return true

        return if (isRevert) {
            currentPointIndex > 0
        } else {
            currentPointIndex < positions.size - 1
        }


    }

    fun setNearestPoint(bodyPosition: Vector2) {
        var nearestIndex = -1
        var minD = java.lang.Float.MAX_VALUE
        for (i in 0 until positions.size) {
            val nextPointPosition = positions.get(i)
            val d = nextPointPosition.dst2(bodyPosition)
            if (d < minD) {
                nearestIndex = i
                minD = d
            }
        }
        if (nearestIndex >= 0) {
            currentPointIndex = nearestIndex
            nextPointIndex = nearestIndex
        }

    }

    fun getNextPoint(): Int {
        if (isRevert) {
            if (currentPointIndex <= 0) {
                if (isLoop)
                    return positions.size - 1
                else if (isLoopReversing) {
                    isRevert = false
                    return currentPointIndex + 1
                } else return -1
            } else {
                return currentPointIndex - 1
            }
        } else {
            if (currentPointIndex < positions.size - 1) {
                return currentPointIndex + 1
            } else {
                if (isLoop)
                    return 0
                else if (isLoopReversing) {
                    isRevert = true
                    return positions.size - 1
                } else
                    return -1
            }

        }

    }

    fun computeVelocity(aCurrentPosition: Vector2, dT: Float) {

        val nextPosition = positions.get(nextPointIndex)
        val dx = (nextPosition.x - aCurrentPosition.x).toDouble()
        val dy = (nextPosition.y - aCurrentPosition.y).toDouble()

        PathMap.computeVelocityForDisplacement(mVelocity, dx, dy, mVelocityCte)


    }

    companion object {

        // Reached as `PathMap.CHECK_RADIUS` and deliberately distinct from the 0.01f that PathHero
        // redeclares in its own companion.
        val CHECK_RADIUS: Float = 0.05f

        // @JvmStatic so the function is reachable as PathMap.computeVelocityForDisplacement(…). When it
        // was written, six Java files called it that way; those callers are Kotlin now (wave 8), and a
        // Kotlin companion function is spelled the same from outside, so @JvmStatic is no longer
        // load-bearing (dropping it is wave 9). It is NOT merely cosmetic for the line below: the call
        // above is explicitly qualified `PathMap.` so it resolves to this static and not to the instance
        // method computeVelocity(…), which would otherwise inherit it and cause a static/instance clash —
        // mirroring Java, where the instance method calls the static in the same class.
        @JvmStatic
        fun computeVelocityForDisplacement(aVelocity: Vector2, dx: Double, dy: Double, aVelocityCte: Float) {
            val D = Math.sqrt(dx * dx + dy * dy)

            if (D == 0.0) {
                aVelocity.set(0f, 0f)
            } else {
                var angle = Math.acos(dx / D)
                angle = angle * (if (dy < 0) -1.0 else 1.0)

                val vx = Math.cos(angle) * aVelocityCte.toDouble()
                val vy = Math.sin(angle) * aVelocityCte.toDouble()

                aVelocity.set(vx.toFloat(), vy.toFloat())
            }
        }
    }
}
