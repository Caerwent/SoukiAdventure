package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.IInteractionActivateBehavior
import com.souki.game.adventure.interactions.Interaction
import com.souki.game.adventure.interactions.InteractionActionType
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A patrol that walks back and forth on one axis: it picks a velocity from its orientation and reverses
// it on every hit, with no path data involved at all.
//
// It is an IInteractionActivateBehavior, so a PUSH_* activator treats it as something that can press a
// switch.
class InteractionWalker(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap), IInteractionActivateBehavior {

    enum class Orientation {
        NONE,
        VERTICAL,
        HORIZONTAL
    }

    protected var mIsDestroyed: Boolean = false

    protected var mIsAutoStart: Boolean = false
    protected var mOrientation: Orientation = Orientation.NONE

    init {
        mType = IInteraction.Type.MONSTER

        // Both values are quoted strings in the mapping files ("autoStart": "true", "orientation":
        // "VERTICAL"), which is why they go through valueOf/valueOf-on-String rather than a cast.
        if (mProperties.containsKey("autoStart")) {
            mIsAutoStart = java.lang.Boolean.valueOf(mProperties["autoStart"] as String)
        }
        if (mProperties.containsKey("orientation")) {
            mOrientation = Orientation.valueOf(mProperties["orientation"] as String)
        }

        // A vertical patrol collides with the lower half of its sprite, a horizontal one with the
        // middle: the factor divides the rendered height to get the collision band.
        mCollisionHeightFactor = if (mOrientation == Orientation.VERTICAL) 2 else 4
        initialize(x, y, aMapping)
    }

    fun restoreFromSessionPersistence() {
        val isDestroyed = GameSession.getInstance()
            .get<SessionValue.BoolValue>(mMap?.mapName, mId, KEY_IS_DESTROYED)?.value
        if (isDestroyed != null && isDestroyed) {
            mIsDestroyed = true
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
        } else {
            mIsDestroyed = false
        }
    }

    fun saveInSessionPersistence() {
        GameSession.getInstance()
            .put(mMap!!.mapName, mId!!, KEY_IS_DESTROYED, SessionValue.BoolValue(mIsDestroyed))
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        if (!res && aAction != null && InteractionActionType.ActionType.REMOVED == aAction.type) {
            mIsDestroyed = true
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.WAKEUP == aAction.type) {
            if (!isMovable()) {
                setMovable(true)
                setVelocityForNonPathMovement()
            }
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.SLEEP == aAction.type) {
            setMovable(false)
            return true
        }
        return res
    }

    protected fun setVelocityForNonPathMovement() {
        val velocity = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            val vel = Vector2()
            PathMap.computeVelocityForDisplacement(
                vel,
                (if (mOrientation == Orientation.HORIZONTAL) 1 else 0).toDouble(),
                (if (mOrientation == Orientation.VERTICAL) 1 else 0).toDouble(),
                PathHero.HERO_VELOCITY
            )
            setVelocity(vel)
        }
    }

    override fun startToInteract() {
        super.startToInteract()
        if (mIsAutoStart) {
            setMovable(true)
            setVelocityForNonPathMovement()
        }
    }

    // Solid against everything it can meet — the reversal below is what keeps it in its corridor.
    // Not an override: Interaction has no such method, so this is the walker's own, exactly as in the
    // Java (no @Override there either). The base classes that do declare it are InteractionFollowPath
    // and InteractionFollowPlayer.
    fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        (aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            ((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0) ||
            ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0)

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                val velocity = this.getComponent(VelocityComponent::class.java)
                if (velocity != null) {
                    setVelocity(-1 * velocity.x, -1 * velocity.y) // change direction
                }
            }
        }
        return ret
    }

    companion object {
        private const val KEY_IS_DESTROYED = "is_destroyed"
    }
}
