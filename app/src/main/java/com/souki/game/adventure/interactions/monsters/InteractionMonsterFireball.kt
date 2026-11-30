package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.Interaction
import com.souki.game.adventure.interactions.InteractionActionType
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionHero
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionState
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A projectile: fired by an InteractionMonsterFireballGenerator, it flies in a straight line, explodes
// with a BURN effect on the first obstacle, and burns the hero if it touches him.
//
// Orientation carries the velocity sign of each direction, which is why UP is +1 and BOTTOM is -1: the
// two axes are filled independently by setVelocityForNonPathMovement.
class InteractionMonsterFireball(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    enum class Orientation(private val mVelocitySign: Double) {
        NONE(0.0),
        LEFT(-1.0),
        RIGHT(1.0),
        UP(1.0),
        BOTTOM(-1.0);

        // @JvmField does not apply to an enum entry's accessor; the generator below is Kotlin now, so a
        // Kotlin property is enough. The Java name of the field was the public `velocity`.
        val velocity: Double
            get() = mVelocitySign
    }

    protected var mIsDestroyed: Boolean = false
    protected var mSpeedFactor: Float = 0f
    protected var mIsAutoStart: Boolean = false
    protected var mOrientation: Orientation = Orientation.NONE

    init {
        mType = IInteraction.Type.MONSTER

        if (mProperties.containsKey("speedFactor")) {
            mSpeedFactor = java.lang.Float.valueOf(mProperties["speedFactor"] as String)
        }
        if (mProperties.containsKey("autoStart")) {
            mIsAutoStart = java.lang.Boolean.valueOf(mProperties["autoStart"] as String)
        }
        if (mProperties.containsKey("orientation")) {
            mOrientation = Orientation.valueOf(mProperties["orientation"] as String)
        }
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
        return res
    }

    protected fun setVelocityForNonPathMovement() {
        val velocity = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            val vel = Vector2()
            PathMap.computeVelocityForDisplacement(
                vel,
                (if (mOrientation == Orientation.LEFT || mOrientation == Orientation.RIGHT) mOrientation.velocity else 0.0),
                (if (mOrientation == Orientation.UP || mOrientation == Orientation.BOTTOM) mOrientation.velocity else 0.0),
                PathHero.HERO_VELOCITY * mSpeedFactor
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

    // The generator that fired it is transparent, but only while it has not exploded: a fireball passes
    // its launcher and hits everything else.
    // Not an override: Interaction declares no such method, as in the Java (no @Override there).
    @Suppress("StringEquality")
    fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean {
        if ((aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            (aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0
        ) {
            val handler = aEntity.mHandler
            // !== deliberately, not !=: the Java compared the state name with `!=`, i.e. by *reference*
            // against the STATE_EXPLODE literal. The name comes from the JSON and is never that interned
            // object, so the Java test was always true and a fireball always passed through its launcher.
            // Reproduced rather than "fixed" — same debt as the ShapeUtils translations of wave 5.
            if (handler is InteractionMonsterFireballGenerator &&
                handler.getCurrentState()!!.name !== InteractionState.STATE_EXPLODE
            ) {
                return false
            }
            return true
        }
        return false
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                if (isMovable()) {
                    setMovable(false)
                    setState(InteractionState.STATE_EXPLODE)
                    // targetDuration -1: the burn lasts exactly as long as the explode state plays.
                    val effectAction = Effect()
                    effectAction.id = Effect.Type.BURN
                    effectAction.targetDuration = -1f
                    effectAction.targetState = InteractionState.STATE_EXPLODE
                    mEffectAction = effectAction
                }
                return true
            }
        }
        return ret
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        aEntity.mInteraction is InteractionHero

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (aEntity.mHandler != null && mCurrentState!!.name != InteractionState.STATE_EXPLODE && isMovable()) {
            val map = mMap!!
            EventDispatcher.getInstance().onMapReloadRequested(map.mapName, map.getFromMapId())
        }
    }

    companion object {
        private const val KEY_IS_DESTROYED = "is_destroyed"
    }
}
