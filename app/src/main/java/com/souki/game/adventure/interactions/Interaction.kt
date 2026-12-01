package com.souki.game.adventure.interactions

import com.badlogic.ashley.core.Entity
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.audio.AudioEvent
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.box2d.CircleShape
import com.souki.game.adventure.box2d.PolygonShape
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.ICollisionInteractionHandler
import com.souki.game.adventure.entity.components.ICollisionObstacleHandler
import com.souki.game.adventure.entity.components.InputComponent
import com.souki.game.adventure.entity.components.InteractionComponent
import com.souki.game.adventure.entity.components.LightComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.entity.components.VisualComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IInteractionEventListener
import com.souki.game.adventure.events.IQuestListener
import com.souki.game.adventure.gui.challenge.ChallengeLaser
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.persistence.SessionValue
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.quests.QuestTask

/**
 * Created by vincent on 08/02/2017.
 */

// The behaviour behind every object of a map's "interactions" layer: a portal, a chest, an NPC, a
// monster, a barrier. It is an Ashley entity, a collision handler on both the obstacle and the
// interaction side, a gesture listener, and a listener of its own events and of the quests it cares
// about. Its behaviour comes from data — an InteractionDef template merged with the InteractionMapping
// of that particular object — and it plays the named states of that template.
//
// // CONVERTED AS A BASE CLASS — see the notes below before touching a signature.
//
// Why the protected members stayed @JvmField fields rather than becoming Kotlin properties: they were
// converted in wave 6b, when the 22 subclasses were still Java and *assigned* several of them —
// `mType = Type.CHEST`, `mCollisionType = CollisionObstacleComponent.HERO`,
// `mShapeCollision = new CircleShape()`, `mCurrentState = getState(state)`,
// `mCollisionHeightFactor = 1`, `mInteractionBorderSize = 0`. From Java a protected Kotlin property is
// only reachable through its private backing field, so a property would have stopped all of those
// compiling. Wave 6c converted every one of those subclasses to Kotlin, so the constraint is gone — but
// the fields are left as they are: the `m` names are what the (now Kotlin) subclasses read, and a
// wholesale rename of the base class's protected API is wave 9 work, not a translation.
//
// The same rule is why getX/getY/getId/getType/getPersistence/getAtlasFilename/getState/… stay
// functions: they override IInteraction or are called as methods by the subclasses, and a Kotlin
// property named after one of them would put two members with the same JVM name on the class.
//
// The constructor does real work (it registers the entity on the engine and builds its shapes), so it
// reads its arguments directly instead of declaring them as constructor properties — a property whose
// initialiser reads another property still being initialised is exactly the trap this conversion has
// been avoiding. `mType` stays unassigned here, as in the Java: it is null until a subclass sets it.
open class Interaction(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Entity(), ICollisionObstacleHandler, ICollisionInteractionHandler, IInteraction,
    GestureDetector.GestureListener, IInteractionEventListener, IQuestListener {

    @JvmField
    protected var mId: String? = null

    @JvmField
    protected var mType: IInteraction.Type? = null

    // @JvmField: InteractionPortal and InteractionNPC read mDef.isRendable / mDef.isClickable from
    // another package, which Java can only do against a real field.
    @JvmField
    protected var mDef: InteractionDef

    @JvmField
    protected var mIsMovable: Boolean = false

    // elapsed time in the current state
    @JvmField
    protected var mStateTime: Float = 0f

    protected var mIsRended: Boolean = false

    // current animation frame
    @JvmField
    protected var mCurrentFrame: TextureAtlas.AtlasRegion? = null

    @JvmField
    protected var mCurrentState: InteractionState? = null

    @JvmField
    protected val mCollisionsObstacle: Array<CollisionObstacleComponent> = Array()

    @JvmField
    protected val mCollisionsInteraction: Array<CollisionInteractionComponent> = Array()

    @JvmField
    protected val mCollisionsEffect: Array<CollisionEffectComponent> = Array()

    @JvmField
    protected var mCollisionType: Byte = CollisionObstacleComponent.MAPINTERACTION

    @JvmField
    protected var mShapeCollision: Shape<*>? = null

    @JvmField
    protected var mCollisionHeightFactor: Int = 8

    @JvmField
    protected var mInteractionBorderSize: Float = 0.1F

    @JvmField
    protected var mShapeInteraction: Shape<*>? = null

    @JvmField
    protected var mShapeRendering: Shape<*>? = null

    protected val mVertices = FloatArray(8)

    protected var mZIndex: Int = 1

    @JvmField
    protected var mCamera: Camera? = null

    @JvmField
    var mEventsAction: ArrayList<InteractionEventAction>?

    @JvmField
    var mOutputEvents: ArrayList<InteractionEvent>?

    @JvmField
    var mQuestsActions: ArrayList<InteractionQuestAction>?

    // The Tiled object's own properties, kept for the subclasses (InteractionPortal reads them); the
    // base class stores it and never reads it, exactly as the Java did.
    @Suppress("unused")
    protected val mMapProperties: MapProperties?

    @JvmField
    protected var mProperties: HashMap<String, Any?>

    @JvmField
    protected val mMap: GameMap?

    @JvmField
    protected var mPersistence: IInteraction.Persistence?

    // The effect launched *by* this interaction (the portal swirl), and the one received *from* another
    // one (the burn applied by a fireball). Two different lifetimes, two fields, as in the Java.
    @JvmField
    protected var mEffectLaunched: Effect? = null

    protected var mEffectLaunchedTime: Float = 0f

    @JvmField
    protected var mZoneLaunchedEffect: CircleShape? = null

    @JvmField
    protected var mEffectAction: Effect? = null

    protected var mEffectActionTime: Float = 0f

    protected var mShouldNotfyStartState: Boolean = false

    // Typo kept: ChallengeInputCode, ChallengeLaser and ChallengePortalCheckpoint call
    // getAtlasFilename() in Java, and the property cannot be named `atlasFilename` because the
    // generated getter would collide with the hand-written one.
    protected var mAtlasFilename: String? = null

    fun getAtlasFilename(): String? = mAtlasFilename

    override fun setCamera(aCamera: Camera?) {
        mCamera = aCamera
    }

    init {
        mId = aMapping.id
        mDef = aDef
        mPersistence = aDef.persistence
        if (aMapping.persistence != null) {
            mPersistence = aMapping.persistence
        }
        // The template's events are shared by every instance of that kind, so the ones naming THIS as
        // source are rewritten to this object's id in place — which is why the "check again" below
        // exists: a mapping can add another action that repeats the same event.
        mEventsAction = aDef.eventsAction ?: ArrayList()
        resolveThisSourceIds(mEventsAction)

        mOutputEvents = aDef.outputEvents ?: ArrayList()

        mProperties = aDef.properties ?: HashMap()
        if (aMapping.properties != null) {
            mProperties.putAll(aMapping.properties!!)
        }
        if (aMapping.eventsAction != null) {
            resolveThisSourceIds(aMapping.eventsAction)
            mEventsAction!!.addAll(aMapping.eventsAction!!)
        }
        if (aMapping.outputEvents != null) {
            mOutputEvents!!.addAll(aMapping.outputEvents!!)
        }
        mQuestsActions = aMapping.questActions
        mMap = aMap
        mMapProperties = aProperties

        EntityEngine.getInstance()?.addEntity(this)

        add(TransformComponent())
        if (mProperties.containsKey("ZIndex")) {
            mZIndex = (mProperties["ZIndex"] as Float).toInt()
        }
        if (mProperties.containsKey("collisionHeightFactor")) {
            mCollisionHeightFactor = (mProperties["collisionHeightFactor"] as Float).toInt()
        }
        setMovable(aDef.isMovable)
        if (mProperties.containsKey("startState")) {
            mCurrentState = getState(mProperties["startState"] as String?)
        }
        if (mCurrentState == null) {
            mCurrentState = getState(mDef.defaultState)
        }
        // mType = IInteraction.Type.valueOf(mDef.type);
        // The Java tested the list for null although it can no longer be one; kept, because the loop
        // body is what matters and it is the same either way.
        mOutputEvents?.forEach { event -> event.sourceId = mId }

        mShapeCollision = createShapeCollision()
        mShapeInteraction = createShapeInteraction()
        mShapeRendering = createShapeRendering()
        // `hasLight` is a real JSON boolean in the data, so the cast is to Boolean and not to String —
        // unlike the interaction properties that go through Boolean.valueOf((String) …).
        if (mProperties.containsKey("hasLight") && (mProperties["hasLight"] as Boolean)) {
            val lightComponent = LightComponent()
            if (mProperties.containsKey("lightColor")) {
                lightComponent.setColor(Color.valueOf(mProperties["lightColor"] as String))
            }
            if (mProperties.containsKey("lightRadius")) {
                lightComponent.setRadius(mProperties["lightRadius"] as Float)
            }
            add(lightComponent)
        }
    }

    // An event whose sourceId is THIS belongs to this object; called twice from the constructor, with
    // the same "check again to be sure the mapping has not overwritten the id" comment as the Java.
    private fun resolveThisSourceIds(actions: ArrayList<InteractionEventAction>?) {
        actions?.forEach { action ->
            action.inputEvents?.forEach { event ->
                val sourceId = event.sourceId
                if (sourceId != null && sourceId.compareTo(InteractionEvent.THIS) == 0) {
                    event.sourceId = mId
                }
            }
        }
    }

    protected fun initLight(aColor: String) {
        val color: Color = try {
            ChallengeLaser.LASER_COLOR.valueOf(aColor).mColor
        } catch (e: Exception) {
            try {
                Color.valueOf(aColor)
            } catch (e2: Exception) {
                return
            }
        }

        var lightComponent: LightComponent? = getComponent(LightComponent::class.java)
        if (lightComponent == null) {
            lightComponent = LightComponent()
        }
        lightComponent.setColor(color)
        if (mProperties.containsKey("lightRadius")) {
            lightComponent.setRadius(mProperties["lightRadius"] as Float)
        }
        val transformComponent = getComponent(TransformComponent::class.java)

        val shapeRendering = mShapeRendering
        if (shapeRendering != null) {
            lightComponent.setPosition(
                transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
                transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
            )
        } else {
            lightComponent.setPosition(
                transformComponent.position.x + transformComponent.originOffset.x,
                transformComponent.position.y + transformComponent.originOffset.y
            )
        }

        add(lightComponent)
    }

    protected fun removeLight() {
        val lightComponent: LightComponent? = getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            remove(LightComponent::class.java)
        }
    }

    fun getMap(): GameMap? = mMap

    // Both methods dereference getMap() with !! : the Java called getMap().getMapName() with no guard,
    // so an interaction without a map was an NPE there. getId()!! is the same case on the write side
    // (the session store does not take a null key, while the Java's null id reached a HashMap that
    // accepts one — no interaction ever has a null id, mappings always carry one).
    //
    // These are the typed get/put rather than the Any-typed pair the Java callers still use: LIGHT is
    // always a colour string, and the typed call says so.
    open fun restoreFromPersistence(aGameSession: GameSession) {
        val lightColor = aGameSession.get<SessionValue.StringValue>(
            getMap()!!.mapName, getId(), "LIGHT"
        )?.value
        if (lightColor != null) {
            initLight(lightColor)
        }
    }

    open fun saveInPersistence(aGameSession: GameSession): GameSession {
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            aGameSession.put(
                getMap()!!.mapName, getId()!!, "LIGHT",
                SessionValue.StringValue(lightComponent.color.toString())
            )
        }
        return aGameSession
    }

    // The nested enum names are qualified because Kotlin, unlike Java, does not inherit the nested
    // classifiers of an interface it implements. The Java subclasses keep writing `Type.CHEST` and
    // `Persistence.NONE` — Java does inherit them, and they still resolve to IInteraction$Type.
    open fun restoreFromPersistence() {
        if (getPersistence() == IInteraction.Persistence.GAME) {
            restoreFromPersistence(Profile.getInstance().persistentGameSession)
        } else if (getPersistence() == IInteraction.Persistence.SESSION) {
            restoreFromPersistence(GameSession.getInstance())
        }
    }

    fun saveInPersistence() {
        if (getPersistence() == IInteraction.Persistence.GAME) {
            Profile.getInstance().updatePersistentGameSession(
                saveInPersistence(Profile.getInstance().persistentGameSession)
            )
        } else if (getPersistence() == IInteraction.Persistence.SESSION) {
            saveInPersistence(GameSession.getInstance())
        }
    }

    override fun getX(): Float = getPosition().x

    override fun getY(): Float = getPosition().y

    override fun getType(): IInteraction.Type? = mType

    override fun getId(): String? = mId

    override fun isClickable(): Boolean = mDef.isClickable

    override fun isMovable(): Boolean = mIsMovable

    open fun setMovable(isMovable: Boolean) {
        mIsMovable = isMovable
        if (mIsMovable) {
            this.add(VelocityComponent())
        } else {
            remove(VelocityComponent::class.java)
        }
    }

    override fun getPersistence(): IInteraction.Persistence? = mPersistence

    fun getState(aStateName: String?): InteractionState? {
        if (aStateName == null) return null
        mDef.states?.forEach { state ->
            if (state.name!!.compareTo(aStateName) == 0) {
                return state
            }
        }
        return null
    }

    fun getCurrentState(): InteractionState? = mCurrentState

    fun setState(aStateName: String?) {
        val state = getState(aStateName)
        if (state != null && state !== mCurrentState) {
            mCurrentState = state
            mStateTime = 0f
            mOutputEvents?.forEach { event ->
                if (InteractionEvent.EventType.STATE == InteractionEvent.EventType.valueOf(event.type!!) &&
                    mCurrentState!!.name == event.value
                ) {
                    EventDispatcher.getInstance().onInteractionEvent(event)
                }
            }
            val newStateName = mCurrentState!!.name
            if (newStateName!!.compareTo(InteractionState.STATE_FROZEN) == 0 ||
                newStateName.compareTo(InteractionState.STATE_EXPLODE) == 0
            ) {
                setMovable(isMovable = false)
            }
        }
    }

    override fun destroy() {
        EventDispatcher.getInstance().removeInteractionEventListener(this)
        saveInPersistence()

        EntityEngine.getInstance()?.removeEntity(this)
    }

    open fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        if (mDef.isRendable) {
            // The atlas path in the template can carry "../" segments; they are collapsed here before
            // the file is handed to the asset manager.
            val files = ("data/interactions/" + mDef.atlas).split("/")
            val path = ArrayList(files)
            val resolved = ArrayList<String>()
            for (file in path) {
                if (file.compareTo("..") == 0 && resolved.size > 0) {
                    resolved.removeAt(resolved.size - 1)
                } else {
                    resolved.add(file)
                }
            }
            mAtlasFilename = resolved.joinToString("/")

            AssetsUtility.loadTextureAtlasAsset(mAtlasFilename)

            // !! : the Java passed the possibly-null result of getTextureAtlasAsset to init(TextureAtlas),
            // which threw inside InteractionState.init on the first aAtlas call. InteractionState.init
            // takes a non-null TextureAtlas, so the assert marks the same failure the Java had — an
            // interaction whose atlas file is missing from the build.
            val atlas = AssetsUtility.getTextureAtlasAsset(mAtlasFilename)!!
            mDef.states?.forEach { state ->
                state.init(atlas)
            }
            mCurrentFrame = mCurrentState?.getTextureRegion(0F)
            if (mCurrentFrame != null) {
                val transform: TransformComponent? = this.getComponent(TransformComponent::class.java)
                transform!!.scale = MyGame.SCALE_FACTOR

                transform.setOriginOffset(0f, 0f)
                this.add(VisualComponent(mCurrentFrame, this))
            }
        }
        setPosition(x, y)

        restoreFromPersistence()

        mShouldNotfyStartState = false
        val restoredStateName = mCurrentState?.name
        val defaultState = mDef.defaultState
        if (restoredStateName != null && defaultState != null &&
            restoredStateName.compareTo(defaultState) != 0
        ) {
            mShouldNotfyStartState = true
        }
        // force state event if startState has been set. Persistence may have moved us somewhere else,
        // and in that case it is the persisted state whose event has to fire.
        if (mProperties.containsKey("startState")) {
            val initState = mProperties["startState"] as String?
            val stateAfterPersistenceRestored = mCurrentState
            if (initState != null) {
                mCurrentState = null
                if (stateAfterPersistenceRestored != null) {
                    setState(stateAfterPersistenceRestored.name)
                    mShouldNotfyStartState = true
                } else if (getState(initState) != null) {
                    setState(initState)
                    mShouldNotfyStartState = true
                }
            }
        }

        updateRendering(0f)
        updateCollision(0f)
        updateInteraction(0f)
        updateLight()

        mEventsAction?.let { EventDispatcher.getInstance().addInteractionEventListener(this) }
        mQuestsActions?.let { EventDispatcher.getInstance().addQuestListener(this) }
        add(InteractionComponent(this))
    }

    open fun setPosition(x: Float, y: Float) {
        val transformComponent: TransformComponent = this.getComponent(TransformComponent::class.java)
        transformComponent.position.x = x
        transformComponent.position.y = y
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            val shapeRendering = mShapeRendering
            if (shapeRendering != null) {
                lightComponent.setPosition(
                    transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
                    transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
                )
            } else {
                lightComponent.setPosition(
                    transformComponent.position.x + transformComponent.originOffset.x,
                    transformComponent.position.y + transformComponent.originOffset.y
                )
            }
        }
    }

    open fun setPosition(pos: Vector2) {
        val transformComponent: TransformComponent = this.getComponent(TransformComponent::class.java)
        transformComponent.position.x = pos.x
        transformComponent.position.y = pos.y
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            val shapeRendering = mShapeRendering
            if (shapeRendering != null) {
                lightComponent.setPosition(
                    transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
                    transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
                )
            } else {
                lightComponent.setPosition(
                    transformComponent.position.x + transformComponent.originOffset.x,
                    transformComponent.position.y + transformComponent.originOffset.y
                )
            }
        }
    }

    fun getPosition(): Vector2 {
        val transformComponent: TransformComponent = this.getComponent(TransformComponent::class.java)
        return Vector2(transformComponent.position.x, transformComponent.position.y)
    }

    fun setVelocity(vx: Float, vy: Float) {
        val velocity: VelocityComponent? = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            velocity.x = vx
            velocity.y = vy
        }
    }

    fun setVelocity(v: Vector2) {
        val velocity: VelocityComponent? = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            velocity.x = v.x
            velocity.y = v.y
        }
    }

    override fun update(dt: Float) {
        mStateTime += dt
        // mCurrentState!! as literal as the Java's unguarded mCurrentState.isCompleted(): a template
        // whose defaultState names no state would fail here, and staying loud is what keeps that
        // misconfiguration visible instead of silently stopping the state machine.
        val currentState = mCurrentState!!
        if (currentState.isCompleted(mStateTime)) {
            mOutputEvents?.forEach { event ->
                if (InteractionEvent.EventType.END_STATE == InteractionEvent.EventType.valueOf(event.type!!) &&
                    currentState.name == event.value
                ) {
                    EventDispatcher.getInstance().onInteractionEvent(event)
                }
            }
        }
        updateRendering(dt)
        updateCollision(dt)
        updateInteraction(dt)
        updateEffects(dt)
    }

    /*************************************** RENDERING ************************************/
    override fun isRendable(): Boolean = mDef.isRendable

    override fun isRended(): Boolean = mIsRended

    override fun getZIndex(): Int = mZIndex

    override fun setRended(aRended: Boolean) {
        mIsRended = aRended
    }

    // open + the raw Shape return: InteractionChest and InteractionPortal override these three with a
    // CircleShape, and InteractionMonsterFireballGenerator overrides render()/renderMark().
    open fun createShapeRendering(): Shape<*> = PolygonShape()

    open fun updateRendering(dt: Float) {
        val tfm: TransformComponent? = this.getComponent(TransformComponent::class.java)
        if (isRendable()) {
            val width = mCurrentFrame!!.regionWidth * tfm!!.scale
            val height = mCurrentFrame!!.regionHeight * tfm.scale

            tfm.setOriginOffset(mCurrentFrame!!.offsetX * tfm.scale, mCurrentFrame!!.offsetY * tfm.scale)

            mVertices[0] = 0f
            mVertices[1] = 0f
            mVertices[2] = 0f
            mVertices[3] = height
            mVertices[4] = width
            mVertices[5] = height
            mVertices[6] = width
            mVertices[7] = 0f

            val shapeRendering = mShapeRendering
            if (shapeRendering is PolygonShape) {
                shapeRendering.getShape().setVertices(mVertices)
            }
        }
        mShapeRendering!!.setX(tfm!!.position.x + tfm.originOffset.x)
        mShapeRendering!!.setY(tfm.position.y + tfm.originOffset.y)
    }

    open fun updateLight() {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            val shapeRendering = mShapeRendering
            val shapeCollision = mShapeCollision
            when {
                shapeRendering != null -> lightComponent.setPosition(
                    tfm.position.x + tfm.originOffset.x + shapeRendering.getWidth() / 2,
                    tfm.position.y + tfm.originOffset.y + shapeRendering.getHeight() / 2
                )

                shapeCollision != null -> lightComponent.setPosition(
                    tfm.position.x + tfm.originOffset.x + shapeCollision.getWidth() / 2,
                    tfm.position.y + tfm.originOffset.y + shapeCollision.getHeight() / 2
                )

                else -> lightComponent.setPosition(
                    tfm.position.x + tfm.originOffset.x,
                    tfm.position.y + tfm.originOffset.y
                )
            }
        }
    }

    override fun getShapeRendering(): Shape<*>? = mShapeRendering

    protected open fun setEndMoveState() {
        setState(mDef.defaultState)
    }

    override fun render(batch: Batch?) {
        val transform: TransformComponent = this.getComponent(TransformComponent::class.java)
        val visual: VisualComponent? = this.getComponent(VisualComponent::class.java)
        val velocity: VelocityComponent? = this.getComponent(VelocityComponent::class.java)

        if (velocity != null) {
            if (velocity.y == 0f && velocity.x == 0f) {
                setEndMoveState()
                mStateTime = 0f
            } else {
                if (velocity.y == 0f) {
                    setState(if (velocity.x < 0f) InteractionState.STATE_MOVE_LEFT else InteractionState.STATE_MOVE_RIGHT)
                } else {
                    // The eight move states are chosen from the direction of the velocity, in eighths of
                    // a turn. The duplicated LEFT_UP branch is in the Java and is kept.
                    var angle = Math.atan2(velocity.y.toDouble(), velocity.x.toDouble())
                    val PI4 = Math.PI / 4
                    val PI8 = Math.PI / 8
                    if (angle < 0) {
                        angle += Math.PI * 2
                    }

                    when {
                        angle > PI8 && angle <= 3 * PI8 && getState(InteractionState.STATE_MOVE_RIGHT_UP) != null ->
                            setState(InteractionState.STATE_MOVE_RIGHT_UP)

                        angle > 13 * PI8 && angle <= 15 * PI8 && getState(InteractionState.STATE_MOVE_RIGHT_DOWN) != null ->
                            setState(InteractionState.STATE_MOVE_RIGHT_DOWN)

                        angle > 5 * PI8 && angle <= 7 * PI8 && getState(InteractionState.STATE_MOVE_LEFT_UP) != null ->
                            setState(InteractionState.STATE_MOVE_LEFT_UP)

                        angle > 5 * PI8 && angle <= 7 * PI8 && getState(InteractionState.STATE_MOVE_LEFT_UP) != null ->
                            setState(InteractionState.STATE_MOVE_LEFT_UP)

                        angle > 9 * PI8 && angle <= 11 * PI8 && getState(InteractionState.STATE_MOVE_LEFT_DOWN) != null ->
                            setState(InteractionState.STATE_MOVE_LEFT_DOWN)

                        angle > 7 * PI4 || angle <= PI4 -> setState(InteractionState.STATE_MOVE_RIGHT)

                        angle > PI4 && angle <= 3 * PI4 -> setState(InteractionState.STATE_MOVE_UP)

                        angle > 3 * PI4 && angle <= 5 * PI4 -> setState(InteractionState.STATE_MOVE_LEFT)

                        angle > 5 * PI4 && angle <= 7 * PI4 -> setState(InteractionState.STATE_MOVE_DOWN)
                    }
                }
            }
        }
        mCurrentFrame = mCurrentState!!.getTextureRegion(mStateTime)
        if (visual != null && mCurrentFrame != null) {
            visual.region = mCurrentFrame
            val width = visual.region!!.regionWidth.toFloat()
            val height = visual.region!!.regionHeight.toFloat()
            //Allow for Offset
            val originX = 0f //transform.originOffset.x;
            val originY = 0f //transform.originOffset.y;

            batch?.draw(
                visual.region,
                transform.position.x + transform.originOffset.x,
                transform.position.y + transform.originOffset.y,
                originX, originY,
                width, height,
                transform.scale, transform.scale,
                transform.angle
            )
        }
        renderEffect(batch)
    }

    /*************************************** PHYSICAL COLLISION ************************************/

    open fun updateCollision(dt: Float) {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        mShapeCollision!!.setX(tfm.position.x + tfm.originOffset.x)
        mShapeCollision!!.setY(tfm.position.y + tfm.originOffset.y)
        if (isRendable()) {
            val shapeCollision = mShapeCollision
            if (shapeCollision is RectangleShape) {
                shapeCollision.getShape().setWidth(mShapeRendering!!.getWidth())
                shapeCollision.getShape().setHeight(
                    Math.max(0.2, (mShapeRendering!!.getHeight() / mCollisionHeightFactor).toDouble()).toFloat()
                )
            } else if (shapeCollision is CircleShape) {
                shapeCollision.setRadius(
                    Math.max(0.2, (mShapeRendering!!.getHeight() / 2 / mCollisionHeightFactor).toDouble()).toFloat()
                )
            }
        }
    }

    open fun createShapeCollision(): Shape<*> {
        val shape = RectangleShape()
        shape.setShape(com.badlogic.gdx.math.Rectangle(0f, 0f, 1f, 1f))
        return shape
    }

    fun getShapeCollision(): Shape<*>? = mShapeCollision

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        if (!mCollisionsObstacle.contains(aEntity, false)) {
            mCollisionsObstacle.add(aEntity)
            mOutputEvents?.forEach { event ->
                if (InteractionEvent.EventType.COLLISION == InteractionEvent.EventType.valueOf(event.type!!)) {
                    val emittedEvent = event.clone()
                    emittedEvent.value = aEntity.mName
                    EventDispatcher.getInstance().onInteractionEvent(emittedEvent)
                }
            }
            return true
        }
        return false
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        if (mCollisionsObstacle.contains(aEntity, false)) {
            mCollisionsObstacle.removeValue(aEntity, false)
            return true
        }
        return false
    }

    override fun getCollisionObstacle(): Array<CollisionObstacleComponent> = mCollisionsObstacle

    /*************************************** INTERACTIONS  ************************************/

    override fun startToInteract() {
        updateRendering(0f)
        updateCollision(0f)
        updateInteraction(0f)
        updateLight()
        if (isRendable()) {
            this.add(
                CollisionObstacleComponent(mCollisionType, getShapeCollision(), mId, this, this)
            )
        }
        this.add(CollisionInteractionComponent(getShapeInteraction(), this, this))
        mQuestsActions?.forEach { action ->
            onQuestEvent(QuestManager.getInstance().getQuestFromId(action.questId))
        }
        if (mShouldNotfyStartState) {
            mShouldNotfyStartState = false
            mOutputEvents?.forEach { event ->
                if (InteractionEvent.EventType.STATE == InteractionEvent.EventType.valueOf(event.type!!) &&
                    mCurrentState!!.name == event.value
                ) {
                    EventDispatcher.getInstance().onInteractionEvent(event)
                }
            }
        }
    }

    open fun updateInteraction(dt: Float) {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        if (isRendable()) {
            val interactionArea = mShapeInteraction as RectangleShape
            interactionArea.getShape().set(
                mShapeRendering!!.getX() - mInteractionBorderSize,
                mShapeRendering!!.getY() - mInteractionBorderSize,
                mShapeRendering!!.getWidth() + 2 * mInteractionBorderSize,
                mShapeRendering!!.getHeight() + 2 * mInteractionBorderSize
            )
        } else if (getComponent(CollisionObstacleComponent::class.java) != null) {
            mShapeInteraction = mShapeCollision
        } else {
            mShapeInteraction!!.setX(tfm.position.x + tfm.originOffset.x)
            mShapeInteraction!!.setY(tfm.position.y + tfm.originOffset.y)
        }
    }

    open fun createShapeInteraction(): Shape<*> {
        val shape = RectangleShape()
        shape.setShape(com.badlogic.gdx.math.Rectangle(0f, 0f, 1f, 1f))
        return shape
    }

    override fun getShapeInteraction(): Shape<*>? = mShapeInteraction

    open fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean = false

    open fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {}

    open fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {}

    override fun onCollisionInteractionStart(aEntity: CollisionInteractionComponent): Boolean {
        if (!mCollisionsInteraction.contains(aEntity, false)) {
            mCollisionsInteraction.add(aEntity)
            if (hasCollisionInteraction(aEntity)) {
                if (isClickable()) {
                    add(InputComponent(this))
                }

                onStartCollisionInteraction(aEntity)
                return true
            }
        }
        return false
    }

    override fun onCollisionInteractionStop(aEntity: CollisionInteractionComponent): Boolean {
        if (mCollisionsInteraction.contains(aEntity, false)) {
            mCollisionsInteraction.removeValue(aEntity, false)

            if (isClickable()) {
                remove(InputComponent::class.java)
            }
            onStopCollisionInteraction(aEntity)
            return true
        }
        return false
    }

    override fun getCollisionInteraction(): Array<CollisionInteractionComponent> = mCollisionsInteraction

    /*************************************** EVENTS ************************************/
    // An action fires when every event it waits for has been seen. An expected event with no sourceId
    // matches anything, `isNotValue` inverts the comparison, `isVolatile` forgets it right away and
    // `isPersistent` keeps it across actions. The break conditions are the Java's, including the ones
    // that leave the loop early without having looked at everything.
    override fun onInteractionEvent(aEvent: InteractionEvent?) {
        val eventsAction = mEventsAction
        if (eventsAction != null && aEvent != null) {
            for (eventAction in eventsAction) {
                val inputEvents = eventAction.inputEvents
                if (inputEvents != null) {

                    var eventFound = false
                    var eventPerformed = false
                    var allPerformed = true
                    for (expectedEvent in inputEvents) {
                        val expectedSourceId = expectedEvent.sourceId
                        if ((expectedSourceId == null || expectedSourceId.isEmpty() ||
                                    expectedSourceId == aEvent.sourceId) &&
                            expectedEvent.type == aEvent.type
                        ) {
                            val conditionValue = expectedEvent.value == aEvent.value ||
                                    (expectedEvent.value == null && aEvent.value!!.isEmpty()) ||
                                    (aEvent.value == null && expectedEvent.value!!.isEmpty())
                            eventPerformed = if (expectedEvent.isNotValue) !conditionValue else conditionValue
                            expectedEvent.setPerformed(if (expectedEvent.isVolatile) false else eventPerformed)
                            eventFound = true
                            if (!eventPerformed) {
                                allPerformed = false
                                break // no need to check more events
                            }
                        } else {
                            if (eventFound && !allPerformed) {
                                break // no need to check more events
                            } else if (!expectedEvent.isPerformed()) {
                                allPerformed = false // at least one is not performed
                                if (eventFound) {
                                    break // if current event has been found, no need to check more
                                }
                            }
                        }
                    }

                    if (allPerformed && eventFound) {
                        for (expectedEvent in inputEvents) {
                            if (!expectedEvent.isPersistent) {
                                expectedEvent.setPerformed(false)
                            }
                        }
                        doAction(eventAction.action)
                        if (eventAction.action!!.stopPropagation) {
                            return
                        }
                    }
                }
            }
        }
    }

    /**
     * check if an action should be done
     *
     * @param aAction the action to be checked
     * @return true if action has be done, false in other cases
     */
    protected open fun doAction(aAction: InteractionActionType?): Boolean {
        if (aAction != null && InteractionActionType.ActionType.SET_STATE == aAction.type) {
            if (getState(aAction.value) != null) {
                setState(aAction.value)
                return true
            }
        } else if (aAction != null && InteractionActionType.ActionType.SET_LIGHT == aAction.type) {
            initLight(aAction.value!!)
            return true
        } else if (aAction != null && InteractionActionType.ActionType.REMOVE_LIGHT == aAction.type) {
            removeLight()
            return true
        } else if (aAction != null && InteractionActionType.ActionType.ACTIVATE_QUEST == aAction.type) {
            val quest = QuestManager.getInstance().getQuestFromId(aAction.value)
            if (quest != null && !quest.isActivated() && !quest.isCompleted()) {
                QuestManager.getInstance().activateQuestIfAllDependenciesCompleted(quest)
                return true
            }
        }
        return false
    }

    // FINISHED and COMPLETED are the same moment seen from outside and inside the quest log: a quest
    // still in the log is COMPLETED, one that has left it is FINISHED.
    protected fun onQuestEvent(aQuest: Quest?) {
        val questsActions = mQuestsActions
        if (questsActions != null && aQuest != null) {
            for (questAction in questsActions) {
                // aQuest.id: Quest is Kotlin now, so the old getId() is the generated accessor and the
                // Kotlin call site uses the property.
                val questId = aQuest.id
                if (questId != null && questAction.questId != null &&
                    questId == questAction.questId
                ) {
                    val livingQuest = QuestManager.getInstance().getLivingQuestFromId(questId)
                    var doAction = false
                    if (questAction.questState == InteractionQuestAction.QuestState.FINISHED &&
                        aQuest.isCompleted() &&
                        livingQuest == null
                    ) {
                        doAction = true
                    } else if (questAction.questState == InteractionQuestAction.QuestState.COMPLETED &&
                        aQuest.isCompleted() &&
                        livingQuest != null
                    ) {
                        doAction(questAction.action)
                        return
                    } else if (questAction.questState == InteractionQuestAction.QuestState.NOT_COMPLETED &&
                        livingQuest != null &&
                        aQuest.isActivated() &&
                        !aQuest.isCompleted()
                    ) {
                        doAction(questAction.action)
                        return
                    } else if (questAction.questState == InteractionQuestAction.QuestState.NOT_ACTIVATED &&
                        livingQuest == null &&
                        !aQuest.isCompleted()
                    ) {
                        doAction(questAction.action)
                        return
                    }

                    if (doAction) {
                        doAction(questAction.action)
                        return
                    }
                }
            }
        }
    }

    override fun onQuestActivated(aQuest: Quest?) {
        onQuestEvent(aQuest)
    }

    override fun onQuestCompleted(aQuest: Quest?) {
        onQuestEvent(aQuest)
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) {}

    /*************************************** EFFECTS ************************************/

    protected open fun updateEffects(dt: Float) {
        if (mEffectLaunched != null) {
            updateLaunchedEffect(dt)
        }
        if (mEffectAction != null) {
            updateEffectAction(dt)
        }
    }

    protected open fun updateLaunchedEffect(dt: Float) {
        val zone = mZoneLaunchedEffect!!
        val effect = mEffectLaunched!!
        val shapeInteraction = getShapeInteraction()!!
        val xOffset = shapeInteraction.getWidth() / 2 - zone.getShape().radius
        val yOffset = shapeInteraction.getHeight() / 2 - effect.distance
        zone.setX(shapeInteraction.getX() + xOffset)
        zone.setY(shapeInteraction.getY() + yOffset)
        mEffectLaunchedTime += dt
        var timeAction = effect.duration
        if (timeAction < 0) {
            // Integer division widened to float, exactly as the Java `frames.size() / fps` assigned to
            // a float did. fps 0 throws here just as it did there.
            timeAction = (effect.frames!!.size / effect.fps).toFloat()
        }
        if (mEffectLaunchedTime > timeAction) {
            stopLaunchedEffect()
        }
    }

    protected open fun updateEffectAction(dt: Float) {
        val effect = mEffectAction
        if (effect != null && effect.targetDuration != 0f) {
            mEffectActionTime += dt
            val timeAction = effect.targetDuration
            var isTerminated = false
            val currentState = mCurrentState!!
            if (timeAction < 0 || !currentState.isLooping) {
                isTerminated = currentState.isCompleted(mStateTime)
            } else if (mEffectActionTime > timeAction) {
                isTerminated = true
            }
            if (isTerminated) {
                stopEffectAction()
            }
        }
    }

    open fun onStartEffectInteraction(aEntity: CollisionEffectComponent): Boolean {
        val effect = aEntity.mEffect
        if (effect != null) {
            if (getState(effect.targetState) != null) {
                mEffectAction = effect
            }
            EventDispatcher.getInstance().onInteractionEvent(
                InteractionEvent(getId(), InteractionEvent.EventType.EFFECT_START.name, effect.id!!.name)
            )
        }
        return false
    }

    open fun onStopEffectInteraction(aEntity: CollisionEffectComponent): Boolean {
        val effectAction = mEffectAction
        if (effectAction != null && effectAction.duration == 0f) {
            stopEffectAction()
            return true
        }

        return false
    }

    override fun onCollisionEffectStart(aEntity: CollisionEffectComponent): Boolean {
        if (!mCollisionsEffect.contains(aEntity, false)) {
            mCollisionsEffect.add(aEntity)
            onStartEffectInteraction(aEntity)
            return true
        }
        return false
    }

    override fun onCollisionEffectStop(aEntity: CollisionEffectComponent): Boolean {
        if (mCollisionsEffect.contains(aEntity, false)) {
            mCollisionsEffect.removeValue(aEntity, false)
            onStopEffectInteraction(aEntity)
            return true
        }
        return false
    }

    override fun getCollisionEffect(): Array<CollisionEffectComponent> = mCollisionsEffect

    fun launchEffect(aEffect: Effect) {
        mEffectLaunched = aEffect
        mEffectLaunchedTime = 0f
        mZoneLaunchedEffect = CircleShape()
        mZoneLaunchedEffect!!.setRadius(mEffectLaunched!!.distance)
        val shapeInteraction = getShapeInteraction()!!
        val xOffset = shapeInteraction.getWidth() / 2 - mZoneLaunchedEffect!!.getShape().radius
        val yOffset = shapeInteraction.getHeight() / 2 - mEffectLaunched!!.distance
        mZoneLaunchedEffect!!.setX(shapeInteraction.getX() + xOffset)
        mZoneLaunchedEffect!!.setY(shapeInteraction.getY() + yOffset)
        if (mEffectLaunched!!.distance > 0) {
            add(CollisionEffectComponent(mEffectLaunched, mZoneLaunchedEffect, mId))
        }
        val sound = mEffectLaunched!!.sound
        if (sound != null && sound.isNotEmpty()) {
            AudioManager.getInstance().onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_PLAY_ONCE, sound))
        }
    }

    // InteractionHero overrides this to chain the town-portal map change, and it needs to see the
    // effect that was playing before the base class clears it — hence the local copy it takes first.
    protected open fun stopLaunchedEffect() {
        remove(CollisionEffectComponent::class.java)
        val effect = mEffectLaunched ?: return

        val sound = effect.sound
        if (sound != null && sound.isNotEmpty()) {
            AudioManager.getInstance().onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_STOP, sound))
        }

        if (effect.id == Effect.Type.PORTAL) {
            EventDispatcher.getInstance().onInteractionEvent(
                InteractionEvent(getId(), InteractionEvent.EventType.EFFECT_STOP.name, effect.id!!.name)
            )
        }
        mEffectLaunched = null
        mEffectLaunchedTime = 0f
    }

    protected open fun stopEffectAction() {
        EventDispatcher.getInstance().onInteractionEvent(
            InteractionEvent(getId(), InteractionEvent.EventType.EFFECT_STOP.name, mEffectAction!!.id!!.name)
        )
        mEffectAction = null
        mEffectActionTime = 0f
    }

    protected open fun renderEffect(aBatch: Batch?) {
        if (mEffectLaunched != null) {
            val transform: TransformComponent = this.getComponent(TransformComponent::class.java)

            // Effect.renderEffect takes a non-null Batch; the Java passed the batch through without a
            // check, and a null batch failed inside Effect the same way.
            mEffectLaunched!!.renderEffect(
                aBatch!!,
                mCurrentFrame!!.regionWidth,
                mCurrentFrame!!.regionHeight,
                transform.position.x + transform.originOffset.x,
                transform.position.y + transform.originOffset.y,
                transform.scale,
                mEffectLaunchedTime
            )
        }
    }

    /*************************************** TOUCH ************************************/

    protected open fun hasTouchInteraction(x: Float, y: Float): Boolean = isClickable()

    open fun onTouchInteraction() {}

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean = false

    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        val cursorPoint = Vector3()

        mCamera!!.unproject(cursorPoint.set(x, y, 0f))

        if (hasTouchInteraction(cursorPoint.x, cursorPoint.y)) {
            onTouchInteraction()
            return true
        }
        return false
    }

    override fun longPress(x: Float, y: Float): Boolean = false

    override fun fling(velocityX: Float, velocityY: Float, button: Int): Boolean = false

    override fun pan(x: Float, y: Float, deltaX: Float, deltaY: Float): Boolean = false

    override fun panStop(x: Float, y: Float, pointer: Int, button: Int): Boolean = false

    override fun zoom(initialDistance: Float, distance: Float): Boolean = false

    override fun pinch(
        initialPointer1: Vector2?,
        initialPointer2: Vector2?,
        pointer1: Vector2?,
        pointer2: Vector2?
    ): Boolean = false

    override fun pinchStop() {}
}
