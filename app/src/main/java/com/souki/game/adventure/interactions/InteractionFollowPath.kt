package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.map.GameMap

// Moves along a named path of the map, with an optional delay before it starts, an optional stop when
// something blocks it, and the SET_PATH / SET_PATH_REVERSE actions that reroute it at runtime. Ghosts,
// monsters and moving platforms all come from here.
//
// The `properties` reads keep their exact casts: these keys are quoted strings in the mapping files
// ("autoStart": "true", "looping": "false") so they arrive as Strings through PropertiesMapSerializer,
// which is why the Java used Boolean.valueOf((String) …) instead of a cast to Boolean.
open class InteractionFollowPath(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    // protected properties: every subclass is Kotlin, so Kotlin can reach them through the accessors.
    protected var mPath: PathMap? = null
    protected var mIsAutoStart: Boolean = false
    protected var mIsInterruptedByObstacle: Boolean = false
    protected var mIsStopOnObstacle: Boolean = false

    init {
        // The path properties are only looked for as a group: no "pathId" means autoStart, looping and
        // loopingReversing are ignored, exactly as the nested ifs of the Java did.
        if (properties.containsKey("pathId")) {
            val path = aMap.getPaths()[properties["pathId"] as String]
            mPath = path
            if (properties.containsKey("autoStart")) {
                mIsAutoStart = java.lang.Boolean.valueOf(properties["autoStart"] as String)
            }
            // !! on the path: the Java dereferenced mPath here, so a "pathId" naming no path of the map
            // was an NPE out of the constructor at the same point.
            if (properties.containsKey("looping")) {
                path!!.setLoop(java.lang.Boolean.valueOf(properties["looping"] as String))
            }
            if (properties.containsKey("loopingReversing")) {
                path!!.setLoopReversing(java.lang.Boolean.valueOf(properties["loopingReversing"] as String))
            }
        }
        if (properties.containsKey("stopOnObstacle")) {
            mIsStopOnObstacle = java.lang.Boolean.valueOf(properties["stopOnObstacle"] as String)
        }
        initialize(x, y, aMapping)
    }

    // An entity walking a path stays in the state its velocity gave it; there is no idle to fall back to.
    override fun setEndMoveState() {
        // stay on last state
    }

    override fun update(dt: Float) {
        super.update(dt)
        val velocity = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            val path = mPath
            if (path != null && path.hasNextPoint()) {
                val transform = this.getComponent(TransformComponent::class.java)
                val pos2D = Vector2(transform.position.x, transform.position.y)
                setVelocity(path.getVelocityForPosAndTime(pos2D, dt, id))
            } else {
                setMovable(false)
            }
        }
    }

    // Resumes from the point of the path nearest to where the entity is now, rather than from its first.
    protected fun setNearestPathPoint() {
        val transform = this.getComponent(TransformComponent::class.java)
        val path = mPath
        if (transform != null && path != null) {
            val pos2D = Vector2(transform.position.x, transform.position.y)
            path.setNearestPoint(pos2D)
        }
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        if (!res && aAction != null && InteractionActionType.ActionType.WAKEUP == aAction.type) {
            if (mPath != null) {
                setMovable(true)
            }
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.SLEEP == aAction.type) {
            if (mPath != null) {
                setMovable(false)
            }
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.SET_PATH == aAction.type) {
            // A SET_PATH value naming no path of the map ends the action there: the Java's newPath!!
            // threw at this very point, so neither the walk restart below nor the START_PATH event ever
            // happened. Running them anyway would send the entity back over the old path and announce a
            // START_PATH for a polyline no map answers to.
            val newPath = map.getPaths()[aAction.value] ?: return true
            if (mPath !== newPath) {
                mPath = newPath
                newPath.setCompleted(false)
                setNearestPathPoint()
                applyLoopProperties(newPath)
            }
            val path = mPath
            if (path != null) {
                path.setRevert(false)
                setMovable(true)
                val event =
                    InteractionEvent(id, InteractionEvent.EventType.START_PATH.name, aAction.value)
                EventDispatcher.onInteractionEvent(event)
            }
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.SET_PATH_REVERSE == aAction.type) {
            // Same dead end as the SET_PATH branch: an unknown path stops before the walk restart.
            val newPath = map.getPaths()[aAction.value] ?: return true
            if (mPath !== newPath) {
                mPath = newPath
                applyLoopProperties(newPath)
            }
            val path = mPath
            if (path != null) {
                path.setRevert(true)

                path.setCompleted(false)
                setNearestPathPoint()

                // Walk back to the start and stop there, instead of looping.
                path.setRevert(!path.isRevert())
                setMovable(true)
                val event =
                    InteractionEvent(id, InteractionEvent.EventType.START_PATH.name, aAction.value)
                EventDispatcher.onInteractionEvent(event)
            }
            return true
        }

        return res
    }

    // The looping properties of the template are re-applied on every reroute, which is also what the
    // Java did in both SET_PATH branches. The path is non-null since wave 10: the only caller passes
    // the reroute target it has just checked.
    private fun applyLoopProperties(path: PathMap) {
        if (properties.containsKey("looping")) {
            path.setLoop(java.lang.Boolean.valueOf(properties["looping"] as String))
        }
        if (properties.containsKey("loopingReversing")) {
            path.setLoopReversing(java.lang.Boolean.valueOf(properties["loopingReversing"] as String))
        }
    }

    override fun startToInteract() {
        super.startToInteract()
        if (mPath != null && mIsAutoStart) {
            setMovable(true)
        }
    }

    open fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        (aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            (aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                // Only a path that was actually walking has to resume when the obstacle leaves.
                if (isMovable) {
                    mIsInterruptedByObstacle = true
                }
                setMovable(false)
                return true
            }
        }
        return ret
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        val ret = super.onCollisionObstacleStop(aEntity)
        if (ret && collisionsObstacle.size <= 0 && mIsInterruptedByObstacle && mPath != null) {
            mIsInterruptedByObstacle = false
            if (!mIsStopOnObstacle) {
                setMovable(true)
            }
        }
        return ret
    }
}
