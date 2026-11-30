package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A barrier or a gate: it is an obstacle while closed and something else entirely while open — either
// still an obstacle (a barrier you can see through), nothing at all (a door you walk through), or an
// obstacle on a different height band. The four properties below pick which of those it is, and
// onStateChanged() rewires the entity's collision component whenever it flips.
class InteractionObstacle(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    protected var mIsDestroyed: Boolean = false
    protected var mIsOpen: Boolean = false
    protected var mCollisionObstacleComponent: CollisionObstacleComponent? = null
    protected var mClosedBoundsAsObstacle: Boolean = false
    protected var mOpenBoundsAsObstacle: Boolean = false
    protected var mOpenZIndex: Int = 1
    protected var mKillableWhenClosed: Boolean = false
    protected var mHasCollisionWhenOpen: Boolean = false
    protected var mSetStateOnCollision: String? = null
    protected var mDefaultCollisionHeightFactor: Int = 0

    init {
        mType = IInteraction.Type.OBSTACLE

        // closedBoundsAsObstacle : true if collision when closed should be manage as obstacle and not as interaction obstacle
        // killableWhenClosed : restart map if hero has collision with bounds when obstacle becomes closed
        // hasCollisionWhenOpen : true if obstacle collision is managed even when obstacle is open (usefull for barrier)
        // openBoundsAsObstacle : true if collision when open should be manage as obstacle and not as interaction obstacle
        // openZIndex : if 0, hero is always be drawn over the open obstacle
        //
        // The four flags are quoted strings in the data ("hasCollisionWhenOpen":"true"), read with
        // parseBoolean and then tested, which is why the Java wrote `containsKey(...) && parseBoolean(...)`
        // and why a bare `false` left in the data reads as false just the same.
        if (mProperties.containsKey("closedBoundsAsObstacle") &&
            java.lang.Boolean.parseBoolean(mProperties["closedBoundsAsObstacle"] as String)
        ) {
            mClosedBoundsAsObstacle = true
        }
        if (mProperties.containsKey("killableWhenClosed") &&
            java.lang.Boolean.parseBoolean(mProperties["killableWhenClosed"] as String)
        ) {
            mKillableWhenClosed = true
        }
        if (mProperties.containsKey("hasCollisionWhenOpen") &&
            java.lang.Boolean.parseBoolean(mProperties["hasCollisionWhenOpen"] as String)
        ) {
            mHasCollisionWhenOpen = true
        }
        if (mProperties.containsKey("openBoundsAsObstacle") &&
            java.lang.Boolean.parseBoolean(mProperties["openBoundsAsObstacle"] as String)
        ) {
            mOpenBoundsAsObstacle = true
        }
        mOpenZIndex = if (mProperties.containsKey("openZIndex")) {
            (mProperties["openZIndex"] as Float).toInt()
        } else {
            super.getZIndex()
        }
        if (mProperties.containsKey("setStateOnCollision")) {
            mSetStateOnCollision = mProperties["setStateOnCollision"] as String?
        }

        mDefaultCollisionHeightFactor = mCollisionHeightFactor
        initialize(x, y, aMapping)
    }

    override fun startToInteract() {
        super.startToInteract()
        mCollisionObstacleComponent = getComponent(CollisionObstacleComponent::class.java)
        mIsOpen = mCurrentState != null && mCurrentState!!.name == InteractionState.STATE_OPEN
        onStateChanged()
    }

    // An open gate with openZIndex 0 is drawn behind the hero, which is what makes a raised portcullis
    // look raised.
    override fun getZIndex(): Int = if (mIsOpen) mOpenZIndex else super.getZIndex()

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val isOpen = aGameSession.get<SessionValue.BoolValue>(mMap?.mapName, mId, KEY_IS_OPEN)?.value
        if (isOpen != null && isOpen) {
            mIsOpen = true
            val state = aGameSession.get<SessionValue.StringValue>(
                mMap?.mapName, mId, KEY_OPEN_STATE
            )?.value
            if (state != null) {
                mCurrentState = getState(state)
            }
        } else {
            mIsOpen = mCurrentState != null && mCurrentState!!.name == InteractionState.STATE_OPEN
        }
        val isDestroyed = GameSession.getInstance()
            .get<SessionValue.BoolValue>(mMap?.mapName, mId, KEY_IS_DESTROYED)?.value
        mIsDestroyed = isDestroyed != null && isDestroyed
    }

    // is_destroyed always goes to the run's GameSession, is_open/open_state to whichever store the
    // template's persistence names — the two lines with different receivers are the Java's.
    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        val map = mMap!!
        val id = mId!!
        GameSession.getInstance()
            .put(map.mapName, id, KEY_IS_DESTROYED, SessionValue.BoolValue(mIsDestroyed))
        aGameSession.put(map.mapName, id, KEY_IS_OPEN, SessionValue.BoolValue(mIsOpen))
        aGameSession.put(
            map.mapName, id, KEY_OPEN_STATE, SessionValue.StringValue(mCurrentState!!.name!!)
        )
        return aGameSession
    }

    // Note that OPEN and CLOSE report themselves as handled even when nothing moved, unlike the base
    // class's actions: stateChanged is set first and `res` is overwritten with it at the end.
    override fun doAction(aAction: InteractionActionType?): Boolean {
        var res = super.doAction(aAction)
        var stateChanged = false
        when (aAction?.type) {
            InteractionActionType.ActionType.OPEN -> {
                //Gdx.app.debug("DEBUG", "doAction type=" + aAction.type + " id=" + mId);

                mIsOpen = true
                stateChanged = true
            }

            InteractionActionType.ActionType.CLOSE -> {
                //Gdx.app.debug("DEBUG", "doAction type=" + aAction.type + " id=" + mId);

                mIsOpen = false
                stateChanged = true
            }

            InteractionActionType.ActionType.REMOVED -> {
                //Gdx.app.debug("DEBUG", "doAction type=" + aAction.type + " id=" + mId);

                mIsDestroyed = true
                stateChanged = true
            }

            else -> Unit
        }
        if (stateChanged) {
            onStateChanged()
            res = stateChanged
        }

        return res
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        // Gdx.app.debug("DEBUG", "onCollisionObstacleStart id=" + getId() + " aEntity=" + aEntity.mName + " ret=" + ret);

        // A closed killable barrier kills the hero on real contact only — aIsPrediction is precisely the
        // hypothetical contact the path checker asks about, and must not reload the map.
        if (ret && (aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0 &&
            !mIsOpen && mKillableWhenClosed && !aIsPrediction &&
            aEntity.mHandler != null && aEntity.mHandler === mMap!!.getPlayer()!!.getHero()
        ) {
            val map = mMap!!
            EventDispatcher.getInstance().onMapReloadRequested(map.mapName, map.getFromMapId())
            return false
        }

        return ret
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        mIsOpen && aEntity.mInteraction!!.getType() == IInteraction.Type.HERO

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        super.onStartCollisionInteraction(aEntity)
        if (mSetStateOnCollision != null && getState(mSetStateOnCollision) != null) {
            setState(mSetStateOnCollision)
        }
    }

    // The one place the obstacle's collision component is added or taken away, called on every
    // open/close/destroy. mCollisionObstacleComponent is kept once built so the same component — and the
    // listeners already registered against it — comes back when the obstacle closes again.
    protected fun onStateChanged() {
        if (mIsDestroyed) {
            //Gdx.app.debug("DEBUG", "remove obstacle " + getId());
            mMap!!.getInteractions().removeValue(this, true)
            destroy()
            return
        }

        if (mIsOpen) {
            if (mHasCollisionWhenOpen) {
                mCollisionHeightFactor = if (mOpenBoundsAsObstacle) 1 else mDefaultCollisionHeightFactor
                if (getComponent(CollisionObstacleComponent::class.java) == null) {
                    addReusableCollisionComponent()
                }
            } else {
                //Gdx.app.debug("DEBUG", "remove obstacle when open" + getId());
                // Whoever is currently touching the barrier has to be told it is gone, or they stay stuck
                // against an obstacle that no longer exists.
                for (otherCollisionObstacleComponent in mCollisionsObstacle) {
                    otherCollisionObstacleComponent.mHandler?.onCollisionObstacleStop(
                        getComponent(CollisionObstacleComponent::class.java)
                    )
                }
                mCollisionsObstacle.clear()
                remove(CollisionObstacleComponent::class.java)
            }
        } else {
            mCollisionHeightFactor = if (mClosedBoundsAsObstacle) 1 else mDefaultCollisionHeightFactor
            if (getComponent(CollisionObstacleComponent::class.java) == null) {
                //Gdx.app.debug("DEBUG", "add obstacle when close" + getId());
                addReusableCollisionComponent()
            }
        }
    }

    // The two branches of the Java were the same five lines, including the case where the component is
    // still null (an invisible obstacle): add(null) threw there too.
    private fun addReusableCollisionComponent() {
        if (mCollisionObstacleComponent == null && isRendable()) {
            mCollisionObstacleComponent = CollisionObstacleComponent(
                mCollisionType, getShapeCollision(), mId, this, this
            )
        }
        add(mCollisionObstacleComponent)
    }

    companion object {
        private const val KEY_IS_OPEN = "is_open"
        private const val KEY_OPEN_STATE = "open_state"
        private const val KEY_IS_DESTROYED = "is_destroyed"
    }
}
