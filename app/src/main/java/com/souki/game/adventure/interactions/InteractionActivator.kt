package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A switch: stepped on (PUSH_*), touched or walked into (NORMAL), it moves to its second state and
// emits the events bound to it. PUSH_* modes make it a non-obstacle you can push, and stop it from
// reacting to the hero's interaction shape; NORMAL does the opposite.
//
// The bitwise tests keep their explicit `toInt()`: CollisionObstacleComponent.type and the constants are
// Kotlin `Byte`s, and Kotlin has no implicit widening to Int the way Java's numeric promotion did.
class InteractionActivator(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap,
    aMode: MODE
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    enum class MODE {
        NORMAL,
        PUSH_PULL,
        PUSH_ONLY
    }

    // protected as in the Java, although nothing outside this class reads them today. None of them is
    // serialised: InteractionActivator is not a @Serializable class, so these runtime fields never reach
    // JSON either way.
    protected var mMode = MODE.NORMAL

    protected var mDelay: Float = 0f

    protected var mDelayTime: Float = 0f

    protected var mDelayRunning: Boolean = false

    // Pushed/pushed-and-pulled activators sit on the ground plane and must not block the hero, so they
    // are not an obstacle and their collision is a single tile tall.
    init {
        mMode = aMode
        if (mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) {
            collisionHeightFactor = 1
            collisionType = CollisionObstacleComponent.MAPINTERACTION_NOT_OBSTACLE
        }
        type = IInteraction.Type.ACTIVATOR
        // "delay" is a real number in the newer mapping files ("delay": 3.0) and a quoted string in the
        // older ones ("delay":"2"), both arriving through PropertiesMapSerializer as a Float or a
        // String. The Java cast to Float unconditionally, so a quoted delay threw there too; the
        // translation keeps the cast rather than quietly becoming tolerant.
        if (properties.containsKey("delay")) {
            mDelay = (properties["delay"] as Float)
        }
        initialize(x, y, aMapping)
    }

    // The state name, not the InteractionState object — see the note in InteractionTrigger and in
    // GameSession about what the Java stored here versus what it read back.
    override fun restoreFromPersistence(aGameSession: GameSession) {
        val state = aGameSession.get<SessionValue.StringValue>(map.mapName, id, KEY_STATE)?.value
        if (state != null) {
            currentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        // Written straight through, as the Java did with `currentState` (an object, not a name). A
        // stateless interaction stores a null leaf rather than taking the GLThread down with it.
        aGameSession.put(map.mapName, id, KEY_STATE, SessionValue.StringValue(currentState?.name))
        return aGameSession
    }

    override fun update(dt: Float) {
        super.update(dt)
        if (mDelayRunning) {
            mDelayTime += dt
            if (mDelayTime >= mDelay) {
                mDelayRunning = false
                mDelayTime = 0f
                setState(InteractionState.STATE_IDLE)
            }
        }
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        // The hero always pushes; another interaction pushes only if it declares the activation
        // behaviour, which is what keeps a slime from pressing every switch it walks over.
        if (ret &&
            (
                (aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0 ||
                    ((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0 &&
                        aEntity.mHandler is IInteractionActivateBehavior)
                ) &&
            (mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL)
        ) {
            // A push-pull switch being pushed again cancels its pending return-to-idle timer.
            if (mMode == MODE.PUSH_PULL && mDelay > 0) {
                mDelayTime = 0f
                mDelayRunning = false
            }
            setState(STATE_ACTIVATED)
            return true
        }
        return ret
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        val ret = super.onCollisionObstacleStop(aEntity)

        if (ret &&
            (
                (aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0 ||
                    ((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0 &&
                        aEntity.mHandler is IInteractionActivateBehavior)
                ) &&
            mMode == MODE.PUSH_PULL
        ) {
            // Only when nothing else is on the switch any more.
            if (collisionsObstacle.size <= 0) {
                if (mDelay > 0) {
                    //Gdx.app.debug("DEBUG", "onCollisionObstacleStop start delay");
                    mDelayTime = 0f
                    mDelayRunning = true
                } else {
                    setState(InteractionState.STATE_IDLE)
                }
            }
            return true
        }
        return ret
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        !(mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) &&
            aEntity.mInteraction.type == IInteraction.Type.HERO

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (!(mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) && !isClickable) {
            toggleActivation()
        }
    }

    override fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (!(mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) && !isClickable) {
            toggleActivation()
        }
    }

    // A push switch has no touch affordance at all; a NORMAL one reacts wherever its interaction shape
    // is. shapeInteraction is unguarded, as in the Java.
    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        !(mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) &&
            shapeInteraction.getBounds().contains(x, y)

    override fun onTouchInteraction() {
        toggleActivation()
    }

    override val zIndex: Int get() = if (mMode == MODE.PUSH_ONLY || mMode == MODE.PUSH_PULL) 0 else super.zIndex

    // The two states of a switch are simply its first and second declared states, whichever they are
    // named in the template.
    protected fun toggleActivation() {
        // A template with fewer than two states has nothing to toggle — the Java reached states[1]
        // and threw for that; the activator templates in data/ all declare both.
        val states = def.states ?: return
        val first = states.getOrNull(0) ?: return
        val second = states.getOrNull(1) ?: return
        if (currentState?.name == first.name) {
            setState(second.name)
        } else {
            setState(first.name)
        }
    }

    companion object {
        // const val keeps both a real static field for Java callers and a plain constant in Kotlin.
        const val STATE_ACTIVATED = "ACTIVATED"

        private const val KEY_STATE = "state"
    }
}
