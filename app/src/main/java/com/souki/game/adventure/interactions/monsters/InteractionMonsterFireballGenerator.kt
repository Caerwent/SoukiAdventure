package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.Interaction
import com.souki.game.adventure.interactions.InteractionActionType
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionFactory
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionState
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A turret: while its state is ACTIVATED it spawns one InteractionMonsterFireball every `delay`
// seconds, in the direction it was given. Each fireball gets its own generated mapping, so the launcher
// never has to know how many it has already fired.
class InteractionMonsterFireballGenerator(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    protected var mSpeedFactor: Float = 0f
    protected var mDelay: Float = 1f
    protected var mLastLaunchedTime: Float = 0f
    protected var mOrientation: InteractionMonsterFireball.Orientation =
        InteractionMonsterFireball.Orientation.NONE

    protected var mNbFireballLaunched: Int = 0

    init {
        mType = IInteraction.Type.MONSTER

        // Note that here `delay` is read with Float.valueOf on a String, whereas InteractionActivator
        // casts it to Float: the two families of mapping files really do write the key differently
        // ("delay":"2" for the fireball generators of caves3/caves4, "delay": 3.0 for the activators of
        // elves_forest7/forest4). Each site keeps its own reading.
        if (mProperties.containsKey("speedFactor")) {
            mSpeedFactor = java.lang.Float.valueOf(mProperties["speedFactor"] as String)
        }
        if (mProperties.containsKey("delay")) {
            mDelay = java.lang.Float.valueOf(mProperties["delay"] as String)
        }
        if (mProperties.containsKey("orientation")) {
            mOrientation = InteractionMonsterFireball.Orientation.valueOf(
                mProperties["orientation"] as String
            )
        }
        initialize(x, y, aMapping)
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        super.restoreFromPersistence(aGameSession)
        val state = aGameSession.get<SessionValue.StringValue>(mMap?.mapName, mId, KEY_STATE)?.value
        if (state != null) {
            mCurrentState = getState(state)
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        super.saveInPersistence(aGameSession)
        // `?.` not `!!`: a generator with no `startState` stores a null leaf instead of crashing unload.
        aGameSession.put(mMap!!.mapName, mId!!, KEY_STATE, SessionValue.StringValue(mCurrentState?.name))

        return aGameSession
    }

    override fun doAction(aAction: InteractionActionType?): Boolean {
        val res = super.doAction(aAction)
        if (!res && aAction != null && InteractionActionType.ActionType.WAKEUP == aAction.type) {
            //Gdx.app.debug("DEBUG", "doAction type=" + aAction.type + " id=" + mId);

            setState(InteractionState.STATE_ACTIVATED)
            return true
        }
        if (!res && aAction != null && InteractionActionType.ActionType.SLEEP == aAction.type) {
            //Gdx.app.debug("DEBUG", "doAction type=" + aAction.type + " id=" + mId);

            setState(InteractionState.STATE_IDLE)
            return true
        }
        return res
    }

    override fun update(dt: Float) {
        super.update(dt)
        if (InteractionState.STATE_ACTIVATED.compareTo(mCurrentState!!.name!!) == 0) {
            mLastLaunchedTime += dt
            if (mLastLaunchedTime >= mDelay) {
                launchFireball()
            }
        } else {
            mLastLaunchedTime = 0f
        }
    }

    // The fireball is a real interaction of the map, built from the same factory the map load uses, from
    // a mapping written by hand here. Its id is suffixed with the shot counter so two shots of the same
    // launcher never share session data.
    protected fun launchFireball() {
        mLastLaunchedTime = 0f
        mNbFireballLaunched++
        val mapping = InteractionMapping()
        mapping.persistence = IInteraction.Persistence.NONE
        mapping.id = getId() + "_" + mNbFireballLaunched
        mapping.template = "monster_fireball.json"
        val properties = HashMap<String, Any?>()
        // The values keep the exact shapes the Java put in the raw HashMap — speedFactor and autoStart as
        // Strings (the fireball reads them with valueOf), hasLight as a Boolean and lightRadius as a
        // Float (Interaction's constructor casts those two).
        properties["speedFactor"] = "" + mSpeedFactor
        properties["orientation"] = mOrientation.name
        properties["hasLight"] = true
        properties["lightColor"] = "#f6af16"
        properties["lightRadius"] = 1f
        properties["autoStart"] = "true"
        mapping.properties = properties

        val interaction = InteractionFactory.getInstance()
            .createInteractionInstance(getX(), getY(), mapping, null, mMap)
            as InteractionMonsterFireball?
        if (interaction != null) {
            interaction.setCamera(mCamera)
            mMap!!.getInteractions().add(interaction)
            interaction.setPosition(
                getX() + getShapeRendering()!!.getWidth() / 2 - interaction.getShapeRendering()!!.getWidth() / 2,
                getY() + getShapeRendering()!!.getHeight() / 2 - interaction.getShapeRendering()!!.getHeight() / 2
            )
            interaction.startToInteract()
        }
    }

    companion object {
        private const val KEY_STATE = "state"
    }
}
