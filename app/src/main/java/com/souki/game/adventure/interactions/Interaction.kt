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
// The protected members are plain Kotlin properties with idiomatic names. Wave 9 had renamed them but
// kept the Java spellings and a dozen @JvmField, because the hand-written getId()/getType()/setCamera()…
// accessors — imposed while callers were Java — shared JVM names with any property named after them.
// Wave 10 deleted those accessors, the collision disappeared with them, and the properties took over
// under their natural names: id, type, camera, persistence, shapeCollision, shapeInteraction,
// shapeRendering, zIndex, isRended, atlasFilename, currentState, map — with movable behind isMovable.
// Interaction is not @Serializable and nothing reads it with gdx Json, so no member name carries any
// JSON meaning; the DTOs of this package (InteractionDef, InteractionMapping, InteractionState, …) do,
// and they were deliberately left untouched.
//
// InteractionHero's private mWalkTime is a *different* clock from this class's stateTime and always
// was; InteractionPortal's inner MarkRendable and ItemInteraction keep their own isRended — those are
// their fields and never were Interaction's.
//
// The constructor does real work (it registers the entity on the engine and builds its shapes), so it
// reads its arguments directly instead of declaring them as constructor properties — a property whose
// initialiser reads another property still being initialised is exactly the trap this conversion has
// been avoiding. `type` stays unassigned here, as in the Java: it is null until a subclass sets it.
open class Interaction(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Entity(), ICollisionObstacleHandler, ICollisionInteractionHandler, IInteraction,
    GestureDetector.GestureListener, IInteractionEventListener, IQuestListener {

    // Non-null since wave 10: every data/interactions/*_interactions_mapping.json entry carries an id
    // (all 965 of them, checked), and the hero's mapping is built in code with id "hero". A val now —
    // the mapping in init was its only writer, and requireNotNull keeps a hypothetical id-less mapping
    // as loud as the first id!! ever was.
    final override val id: String = requireNotNull(aMapping.id) { "interaction mapping without id" }

    // protected set: null until a subclass names itself (type = IInteraction.Type.CHEST in its
    // constructor body), exactly the assignment the Java and waves 6-9 kept.
    override var type: IInteraction.Type? = null
        protected set

    protected val def: InteractionDef

    // setMovable() below stays the writable door: flipping movability also adds or removes the entity's
    // VelocityComponent, side effects a plain property setter would hide from its callers. The property's
    // own setter is renamed on the JVM: it would otherwise clash with setMovable(Boolean), which the
    // same class declares and subclasses override.
    @set:JvmName("setMovableField")
    protected var movable: Boolean = false

    override val isMovable: Boolean get() = movable

    // elapsed time in the current state
    protected var stateTime: Float = 0f

    override var isRended: Boolean = false

    // current animation frame
    protected var currentFrame: TextureAtlas.AtlasRegion? = null

    // protected set: Interaction moves the state machine (init, setState, initialize); the old
    // getCurrentState() callers only read it.
    var currentState: InteractionState? = null
        protected set

    protected val collisionsObstacle: Array<CollisionObstacleComponent> = Array()

    protected val collisionsInteraction: Array<CollisionInteractionComponent> = Array()

    protected val collisionsEffect: Array<CollisionEffectComponent> = Array()

    protected var collisionType: Byte = CollisionObstacleComponent.MAPINTERACTION

    // The three shapes are non-null since wave 10: this init assigns them right below, from the
    // createShapeX() hooks, and those are open funs with non-null Shape returns — no override in the
    // family hands out null. The private setters keep only updateInteraction() below able to re-point
    // shapeInteraction; everything that used to write shapeRendering just reads the property now.
    var shapeCollision: Shape<*>
        private set

    protected var collisionHeightFactor: Int = 8

    protected var interactionBorderSize: Float = 0.1F

    final override var shapeInteraction: Shape<*>
        private set

    final override var shapeRendering: Shape<*>
        private set

    protected val vertices = FloatArray(8)

    // The ZIndex property carried in the Tiled object, the default the painter's sort starts from;
    // subclasses override the interface's zIndex itself when they compute a different one.
    protected var dataZIndex: Int = 1

    override val zIndex: Int get() = dataZIndex

    override var camera: Camera? = null

    var eventsAction: ArrayList<InteractionEventAction>?

    var outputEvents: ArrayList<InteractionEvent>?

    var questsActions: ArrayList<InteractionQuestAction>?

    // The Tiled object's own properties, kept for the subclasses (InteractionPortal reads them); the
    // base class stores it and never reads it, exactly as the Java did.
    @Suppress("unused")
    protected val mapProperties: MapProperties?

    protected var properties: HashMap<String, Any?>

    // The map this interaction lives on; the challenges and monsters used to call getMap(). Non-null
    // since wave 10: every constructor chain — GameMap.buildMapInteractions, the fireball generator,
    // Player through InteractionFactory.createInteractionHero — hands over the live GameMap, and the
    // aMap: GameMap? parameters are GameMap now, so the map!! chain across the family is gone.
    val map: GameMap

    final override var persistence: IInteraction.Persistence? = null
        private set

    // The effect launched *by* this interaction (the portal swirl), and the one received *from* another
    // one (the burn applied by a fireball). Two different lifetimes, two fields, as in the Java.
    protected var effectLaunched: Effect? = null

    protected var effectLaunchedTime: Float = 0f

    protected var zoneLaunchedEffect: CircleShape? = null

    protected var effectAction: Effect? = null

    protected var effectActionTime: Float = 0f

    // The old name carried a typo ("Notfy"); the rename fixed it.
    protected var shouldNotifyStartState: Boolean = false

    // private set: initialize() resolves the atlas path once; the challenge panels that used to call
    // getAtlasFilename() only read it.
    var atlasFilename: String? = null
        private set

    init {
        def = aDef
        persistence = aDef.persistence
        if (aMapping.persistence != null) {
            persistence = aMapping.persistence
        }
        // The template's events are shared by every instance of that kind, so the ones naming THIS as
        // source are rewritten to this object's id in place — which is why the "check again" below
        // exists: a mapping can add another action that repeats the same event.
        eventsAction = aDef.eventsAction ?: ArrayList()
        resolveThisSourceIds(eventsAction)

        outputEvents = aDef.outputEvents ?: ArrayList()

        properties = aDef.properties ?: HashMap()
        // The mapping side is the only genuinely nullable one (JSON keys can be absent); the fields
        // were just built with `?: ArrayList()` above, so the merges read through locals instead of
        // asserting the fields the constructor has always initialises.
        aMapping.properties?.let { properties.putAll(it) }
        val mergedActions = eventsAction
        aMapping.eventsAction?.let { mappingActions ->
            resolveThisSourceIds(mappingActions)
            mergedActions?.addAll(mappingActions)
        }
        val mergedOutputs = outputEvents
        aMapping.outputEvents?.let { mergedOutputs?.addAll(it) }
        questsActions = aMapping.questActions
        map = aMap
        mapProperties = aProperties

        EntityEngine.getInstance()?.addEntity(this)

        add(TransformComponent())
        if (properties.containsKey("ZIndex")) {
            dataZIndex = (properties["ZIndex"] as Float).toInt()
        }
        if (properties.containsKey("collisionHeightFactor")) {
            collisionHeightFactor = (properties["collisionHeightFactor"] as Float).toInt()
        }
        setMovable(aDef.isMovable)
        if (properties.containsKey("startState")) {
            currentState = getState(properties["startState"] as String?)
        }
        if (currentState == null) {
            currentState = getState(def.defaultState)
        }
        // type = IInteraction.Type.valueOf(def.type);
        // The Java tested the list for null although it can no longer be one; kept, because the loop
        // body is what matters and it is the same either way.
        outputEvents?.forEach { event -> event.sourceId = id }

        shapeCollision = createShapeCollision()
        shapeInteraction = createShapeInteraction()
        shapeRendering = createShapeRendering()
        // `hasLight` is a real JSON boolean in the data, so the cast is to Boolean and not to String —
        // unlike the interaction properties that go through Boolean.valueOf((String) …).
        if (properties.containsKey("hasLight") && (properties["hasLight"] as Boolean)) {
            val lightComponent = LightComponent()
            if (properties.containsKey("lightColor")) {
                lightComponent.setColor(Color.valueOf(properties["lightColor"] as String))
            }
            if (properties.containsKey("lightRadius")) {
                lightComponent.setRadius(properties["lightRadius"] as Float)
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
                    event.sourceId = id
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
        if (properties.containsKey("lightRadius")) {
            lightComponent.setRadius(properties["lightRadius"] as Float)
        }
        val transformComponent = getComponent(TransformComponent::class.java)

        // The rendering shape is non-null since wave 10, so the Java's uncentred fallback for a
        // shapeless interaction is unreachable: the light always sits at the shape's centre.
        lightComponent.setPosition(
            transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
            transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
        )

        add(lightComponent)
    }

    protected fun removeLight() {
        val lightComponent: LightComponent? = getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            remove(LightComponent::class.java)
        }
    }

    // Both methods read map and id directly: map is a non-null val since wave 8 and id a non-null
    // String, where the Java called getMap().getMapName() and getId() with no guard at all. Same
    // outcome for the states it described — an interaction is built with its map and its id, and the
    // session store does not take a null key while the Java's null id reached a HashMap that accepts
    // one (no interaction ever has a null id, mappings always carry one).
    //
    // These are the typed get/put rather than the Any-typed pair the Java callers still use: LIGHT is
    // always a colour string, and the typed call says so.
    open fun restoreFromPersistence(aGameSession: GameSession) {
        val lightColor = aGameSession.get<SessionValue.StringValue>(
            map.mapName, id, "LIGHT"
        )?.value
        if (lightColor != null) {
            initLight(lightColor)
        }
    }

    open fun saveInPersistence(aGameSession: GameSession): GameSession {
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            aGameSession.put(
                map.mapName, id, "LIGHT",
                SessionValue.StringValue(lightComponent.color.toString())
            )
        }
        return aGameSession
    }

    // The nested enum names are qualified because Kotlin, unlike Java, does not inherit the nested
    // classifiers of an interface it implements. The Java subclasses keep writing `Type.CHEST` and
    // `Persistence.NONE` — Java does inherit them, and they still resolve to IInteraction$Type.
    open fun restoreFromPersistence() {
        when (persistence) {
            IInteraction.Persistence.GAME ->
                restoreFromPersistence(Profile.getInstance().persistentGameSession)

            IInteraction.Persistence.SESSION ->
                restoreFromPersistence(GameSession.getInstance())

            else -> {}
        }
    }

    fun saveInPersistence() {
        when (persistence) {
            IInteraction.Persistence.GAME -> Profile.getInstance().updatePersistentGameSession(
                saveInPersistence(Profile.getInstance().persistentGameSession)
            )

            IInteraction.Persistence.SESSION -> saveInPersistence(GameSession.getInstance())

            else -> {}
        }
    }

    override val x: Float get() = getPosition().x

    override val y: Float get() = getPosition().y

    override val isClickable: Boolean get() = def.isClickable

    // The parameter keeps its name (callers use `setMovable(isMovable = false)`).
    open fun setMovable(isMovable: Boolean) {
        movable = isMovable
        if (isMovable) {
            this.add(VelocityComponent())
        } else {
            remove(VelocityComponent::class.java)
        }
    }

    fun getState(aStateName: String?): InteractionState? {
        if (aStateName == null) return null
        def.states?.forEach { state ->
            // `==` where the Java wrote name!!.compareTo(…) == 0: a nameless state used to be an NPE,
            // it now simply never matches — a state nobody can name cannot be asked for anyway.
            if (state.name == aStateName) {
                return state
            }
        }
        return null
    }

    fun setState(aStateName: String?) {
        val state = getState(aStateName)
        if (state != null && state !== currentState) {
            currentState = state
            stateTime = 0f
            outputEvents?.forEach { event ->
                // An event with no type cannot name STATE — the Java's valueOf(null) threw there, this
                // skips it, which is what any other non-STATE type already did. `state` is the new
                // currentState (assigned above), and comparing its name against the event's value is
                // the same test the old currentState!!.name == event.value made.
                val type = event.type ?: return@forEach
                if (InteractionEvent.EventType.STATE == InteractionEvent.EventType.valueOf(type) &&
                    state.name == event.value
                ) {
                    EventDispatcher.onInteractionEvent(event)
                }
            }
            // A state with no name matches neither FROZEN nor EXPLODE (the old newStateName!! made
            // that an NPE); the == on nullables says the same thing quietly.
            if (state.name == InteractionState.STATE_FROZEN ||
                state.name == InteractionState.STATE_EXPLODE
            ) {
                setMovable(isMovable = false)
            }
        }
    }

    override fun destroy() {
        EventDispatcher.removeInteractionEventListener(this)
        saveInPersistence()

        EntityEngine.getInstance()?.removeEntity(this)
    }

    open fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        if (def.isRendable) {
            // The atlas path in the template can carry "../" segments; they are collapsed here before
            // the file is handed to the asset manager.
            val files = ("data/interactions/" + def.atlas).split("/")
            val path = ArrayList(files)
            val resolved = ArrayList<String>()
            for (file in path) {
                if (file.compareTo("..") == 0 && resolved.size > 0) {
                    resolved.removeAt(resolved.size - 1)
                } else {
                    resolved.add(file)
                }
            }
            atlasFilename = resolved.joinToString("/")

            AssetsUtility.loadTextureAtlasAsset(atlasFilename)

            // !! : the Java passed the possibly-null result of getTextureAtlasAsset to init(TextureAtlas),
            // which threw inside InteractionState.init on the first aAtlas call. InteractionState.init
            // takes a non-null TextureAtlas, so the assert marks the same failure the Java had — an
            // interaction whose atlas file is missing from the build.
            val atlas = AssetsUtility.getTextureAtlasAsset(atlasFilename)!!
            def.states?.forEach { state ->
                state.init(atlas)
            }
            currentFrame = currentState?.getTextureRegion(0F)
            val frame = currentFrame
            if (frame != null) {
                val transform: TransformComponent = this.getComponent(TransformComponent::class.java)
                transform.scale = MyGame.SCALE_FACTOR

                transform.setOriginOffset(0f, 0f)
                this.add(VisualComponent(frame, this))
            }
        }
        setPosition(x, y)

        restoreFromPersistence()

        shouldNotifyStartState = false
        val restoredStateName = currentState?.name
        val defaultState = def.defaultState
        if (restoredStateName != null && defaultState != null &&
            restoredStateName.compareTo(defaultState) != 0
        ) {
            shouldNotifyStartState = true
        }
        // force state event if startState has been set. Persistence may have moved us somewhere else,
        // and in that case it is the persisted state whose event has to fire.
        if (properties.containsKey("startState")) {
            val initState = properties["startState"] as String?
            val stateAfterPersistenceRestored = currentState
            if (initState != null) {
                currentState = null
                if (stateAfterPersistenceRestored != null) {
                    setState(stateAfterPersistenceRestored.name)
                    shouldNotifyStartState = true
                } else if (getState(initState) != null) {
                    setState(initState)
                    shouldNotifyStartState = true
                }
            }
        }

        updateRendering(0f)
        updateCollision(0f)
        updateInteraction(0f)
        updateLight()

        eventsAction?.let { EventDispatcher.addInteractionEventListener(this) }
        questsActions?.let { EventDispatcher.addQuestListener(this) }
        add(InteractionComponent(this))
    }

    open fun setPosition(x: Float, y: Float) {
        val transformComponent: TransformComponent = this.getComponent(TransformComponent::class.java)
        transformComponent.position.x = x
        transformComponent.position.y = y
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            // The rendering shape is non-null since wave 10, so the Java's uncentred fallback for a
            // shapeless interaction is unreachable: the light always sits at the shape's centre.
            lightComponent.setPosition(
                transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
                transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
            )
        }
    }

    open fun setPosition(pos: Vector2) {
        val transformComponent: TransformComponent = this.getComponent(TransformComponent::class.java)
        transformComponent.position.x = pos.x
        transformComponent.position.y = pos.y
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            // The rendering shape is non-null since wave 10, so the Java's uncentred fallback for a
            // shapeless interaction is unreachable: the light always sits at the shape's centre.
            lightComponent.setPosition(
                transformComponent.position.x + transformComponent.originOffset.x + shapeRendering.getWidth() / 2,
                transformComponent.position.y + transformComponent.originOffset.y + shapeRendering.getHeight() / 2
            )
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
        stateTime += dt
        // currentState!! as literal as the Java's unguarded currentState.isCompleted(): a template
        // whose defaultState names no state would fail here, and staying loud is what keeps that
        // misconfiguration visible instead of silently stopping the state machine.
        val state = currentState!!
        if (state.isCompleted(stateTime)) {
            outputEvents?.forEach { event ->
                // valueOf(event.type!!) was the Java's; an outputEvent with no type cannot name
                // END_STATE, so it is skipped, which is what any other type already did.
                val type = event.type ?: return@forEach
                if (InteractionEvent.EventType.END_STATE == InteractionEvent.EventType.valueOf(type) &&
                    state.name == event.value
                ) {
                    EventDispatcher.onInteractionEvent(event)
                }
            }
        }
        updateRendering(dt)
        updateCollision(dt)
        updateInteraction(dt)
        updateEffects(dt)
    }

    /*************************************** RENDERING ************************************/
    override fun isRendable(): Boolean = def.isRendable

    // open + the raw Shape return: InteractionChest and InteractionPortal override the collision and
    // the interaction one with a CircleShape. createShapeRendering has no override, and no interaction
    // overrides render() or renderMark() — the fireball generator overrides doAction() and update().
    open fun createShapeRendering(): Shape<*> = PolygonShape()

    open fun updateRendering(dt: Float) {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        if (isRendable()) {
            // A rendable interaction whose current frame is missing used to be an NPE here, and the
            // reposition below never ran either — returning keeps that same skip without the crash.
            val frame = currentFrame ?: return
            val width = frame.regionWidth * tfm.scale
            val height = frame.regionHeight * tfm.scale

            tfm.setOriginOffset(frame.offsetX * tfm.scale, frame.offsetY * tfm.scale)

            vertices[0] = 0f
            vertices[1] = 0f
            vertices[2] = 0f
            vertices[3] = height
            vertices[4] = width
            vertices[5] = height
            vertices[6] = width
            vertices[7] = 0f

            val renderingShape = shapeRendering
            if (renderingShape is PolygonShape) {
                renderingShape.getShape().setVertices(vertices)
            }
        }
        shapeRendering.setX(tfm.position.x + tfm.originOffset.x)
        shapeRendering.setY(tfm.position.y + tfm.originOffset.y)
    }

    open fun updateLight() {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        val lightComponent: LightComponent? = this.getComponent(LightComponent::class.java)
        if (lightComponent != null) {
            // The rendering shape is non-null since wave 10, so the Java's collision-shape and
            // no-shape fallbacks are unreachable: every light centres on the rendering shape.
            lightComponent.setPosition(
                tfm.position.x + tfm.originOffset.x + shapeRendering.getWidth() / 2,
                tfm.position.y + tfm.originOffset.y + shapeRendering.getHeight() / 2
            )
        }
    }

    protected open fun setEndMoveState() {
        setState(def.defaultState)
    }

    override fun render(batch: Batch?) {
        val transform: TransformComponent = this.getComponent(TransformComponent::class.java)
        val visual: VisualComponent? = this.getComponent(VisualComponent::class.java)
        val velocity: VelocityComponent? = this.getComponent(VelocityComponent::class.java)

        if (velocity != null) {
            if (velocity.y == 0f && velocity.x == 0f) {
                setEndMoveState()
                stateTime = 0f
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
        // currentState is non-null from init on (update() asserts it right above), so the frame lookup
        // is the Java's blind getTextureRegion with the frame kept in a local: the region!! pair below
        // was reading back the field the line above had just set.
        val frame = currentState?.getTextureRegion(stateTime)
        currentFrame = frame
        if (visual != null && frame != null) {
            visual.region = frame
            val width = frame.regionWidth.toFloat()
            val height = frame.regionHeight.toFloat()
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
        shapeCollision.setX(tfm.position.x + tfm.originOffset.x)
        shapeCollision.setY(tfm.position.y + tfm.originOffset.y)
        if (isRendable()) {
            val collisionShape = shapeCollision
            if (collisionShape is RectangleShape) {
                collisionShape.getShape().setWidth(shapeRendering.getWidth())
                collisionShape.getShape().setHeight(
                    Math.max(0.2, (shapeRendering.getHeight() / collisionHeightFactor).toDouble()).toFloat()
                )
            } else if (collisionShape is CircleShape) {
                collisionShape.setRadius(
                    Math.max(0.2, (shapeRendering.getHeight() / 2 / collisionHeightFactor).toDouble()).toFloat()
                )
            }
        }
    }

    open fun createShapeCollision(): Shape<*> {
        val shape = RectangleShape()
        shape.setShape(com.badlogic.gdx.math.Rectangle(0f, 0f, 1f, 1f))
        return shape
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        if (!collisionsObstacle.contains(aEntity, false)) {
            collisionsObstacle.add(aEntity)
            outputEvents?.forEach { event ->
                // Same skip as update(): a typeless outputEvent cannot name COLLISION.
                val type = event.type ?: return@forEach
                if (InteractionEvent.EventType.COLLISION == InteractionEvent.EventType.valueOf(type)) {
                    val emittedEvent = event.clone()
                    emittedEvent.value = aEntity.mName
                    EventDispatcher.onInteractionEvent(emittedEvent)
                }
            }
            return true
        }
        return false
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        if (collisionsObstacle.contains(aEntity, false)) {
            collisionsObstacle.removeValue(aEntity, false)
            return true
        }
        return false
    }

    override fun getCollisionObstacle(): Array<CollisionObstacleComponent> = collisionsObstacle

    /*************************************** INTERACTIONS  ************************************/

    override fun startToInteract() {
        updateRendering(0f)
        updateCollision(0f)
        updateInteraction(0f)
        updateLight()
        if (isRendable()) {
            this.add(
                CollisionObstacleComponent(collisionType, shapeCollision, id, this, this)
            )
        }
        this.add(CollisionInteractionComponent(shapeInteraction, this, this))
        questsActions?.forEach { action ->
            onQuestEvent(QuestManager.getQuestFromId(action.questId))
        }
        if (shouldNotifyStartState) {
            shouldNotifyStartState = false
            outputEvents?.forEach { event ->
                // shouldNotifyStartState is only set where the state machine has a current state, so
                // the locals name that; a typeless event cannot name STATE and is skipped.
                val type = event.type ?: return@forEach
                val state = currentState ?: return@forEach
                if (InteractionEvent.EventType.STATE == InteractionEvent.EventType.valueOf(type) &&
                    state.name == event.value
                ) {
                    EventDispatcher.onInteractionEvent(event)
                }
            }
        }
    }

    open fun updateInteraction(dt: Float) {
        val tfm: TransformComponent = this.getComponent(TransformComponent::class.java)
        if (isRendable()) {
            val interactionArea = shapeInteraction as RectangleShape
            interactionArea.getShape().set(
                shapeRendering.getX() - interactionBorderSize,
                shapeRendering.getY() - interactionBorderSize,
                shapeRendering.getWidth() + 2 * interactionBorderSize,
                shapeRendering.getHeight() + 2 * interactionBorderSize
            )
        } else if (getComponent(CollisionObstacleComponent::class.java) != null) {
            // The Java pointed the interaction shape at the collision shape for solid, non-drawn
            // entities; still reachable now that both shapes are non-null.
            shapeInteraction = shapeCollision
        } else {
            shapeInteraction.setX(tfm.position.x + tfm.originOffset.x)
            shapeInteraction.setY(tfm.position.y + tfm.originOffset.y)
        }
    }

    open fun createShapeInteraction(): Shape<*> {
        val shape = RectangleShape()
        shape.setShape(com.badlogic.gdx.math.Rectangle(0f, 0f, 1f, 1f))
        return shape
    }


    open fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean = false

    open fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {}

    open fun onStopCollisionInteraction(aEntity: CollisionInteractionComponent) {}

    override fun onCollisionInteractionStart(aEntity: CollisionInteractionComponent): Boolean {
        if (!collisionsInteraction.contains(aEntity, false)) {
            collisionsInteraction.add(aEntity)
            if (hasCollisionInteraction(aEntity)) {
                if (isClickable) {
                    add(InputComponent(this))
                }

                onStartCollisionInteraction(aEntity)
                return true
            }
        }
        return false
    }

    override fun onCollisionInteractionStop(aEntity: CollisionInteractionComponent): Boolean {
        if (collisionsInteraction.contains(aEntity, false)) {
            collisionsInteraction.removeValue(aEntity, false)

            if (isClickable) {
                remove(InputComponent::class.java)
            }
            onStopCollisionInteraction(aEntity)
            return true
        }
        return false
    }

    override fun getCollisionInteraction(): Array<CollisionInteractionComponent> = collisionsInteraction

    /*************************************** EVENTS ************************************/
    // An action fires when every event it waits for has been seen. An expected event with no sourceId
    // matches anything, `isNotValue` inverts the comparison, `isVolatile` forgets it right away and
    // `isPersistent` keeps it across actions. The break conditions are the Java's, including the ones
    // that leave the loop early without having looked at everything.
    override fun onInteractionEvent(aEvent: InteractionEvent?) {
        val actions = eventsAction
        if (actions != null && aEvent != null) {
            for (eventAction in actions) {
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
                            // `?.isEmpty() == true` where the Java dereferenced the value blind: both
                            // sides null used to be an NPE, and is now read as "the event carries no
                            // value", which is what the isEmpty() test was reaching for.
                            val conditionValue = expectedEvent.value == aEvent.value ||
                                    (expectedEvent.value == null && aEvent.value?.isEmpty() == true) ||
                                    (aEvent.value == null && expectedEvent.value?.isEmpty() == true)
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
                        // An eventAction with no action cannot stop the propagation. The Java's !! here
                        // threw on npc1 of ortho_interactions_mapping.json, the only mapping of the game
                        // (1 entry in 908) whose action key is absent — and the NPE left the notification
                        // mid-flight: the eventActions after this one, and the listeners further down
                        // EventDispatcher, never ran. doAction(null) above does nothing, so finishing the
                        // loop is what that mapping asks for.
                        if (eventAction.action?.stopPropagation == true) {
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
            // The Java returned true whatever happened inside initLight: with no colour its own
            // Color.decode threw an NPE that its own try/catch swallowed, and the action still counted
            // as done. Same here — no light, but still true.
            val lightColor = aAction.value
            if (lightColor != null) {
                initLight(lightColor)
            }
            return true
        } else if (aAction != null && InteractionActionType.ActionType.REMOVE_LIGHT == aAction.type) {
            removeLight()
            return true
        } else if (aAction != null && InteractionActionType.ActionType.ACTIVATE_QUEST == aAction.type) {
            val quest = QuestManager.getQuestFromId(aAction.value)
            if (quest != null && !quest.isActivated() && !quest.isCompleted()) {
                QuestManager.activateQuestIfAllDependenciesCompleted(quest)
                return true
            }
        }
        return false
    }

    // FINISHED and COMPLETED are the same moment seen from outside and inside the quest log: a quest
    // still in the log is COMPLETED, one that has left it is FINISHED.
    protected fun onQuestEvent(aQuest: Quest?) {
        val actions = questsActions
        if (actions != null && aQuest != null) {
            for (questAction in actions) {
                // aQuest.id: Quest is Kotlin now, so the old getId() is the generated accessor and the
                // Kotlin call site uses the property.
                val questId = aQuest.id
                if (questId != null && questAction.questId != null &&
                    questId == questAction.questId
                ) {
                    val livingQuest = QuestManager.getLivingQuestFromId(questId)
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
        if (effectLaunched != null) {
            updateLaunchedEffect(dt)
        }
        if (effectAction != null) {
            updateEffectAction(dt)
        }
    }

    protected open fun updateLaunchedEffect(dt: Float) {
        // The caller (updateEffects) has just seen effectLaunched non-null, and launchEffect below
        // always fills zoneLaunchedEffect together with it; the locals replace the field !! chain.
        val effect = effectLaunched ?: return
        val zone = zoneLaunchedEffect ?: return
        val interactionShape = shapeInteraction
        val xOffset = interactionShape.getWidth() / 2 - zone.getShape().radius
        val yOffset = interactionShape.getHeight() / 2 - effect.distance
        zone.setX(interactionShape.getX() + xOffset)
        zone.setY(interactionShape.getY() + yOffset)
        effectLaunchedTime += dt
        var timeAction = effect.duration
        if (timeAction < 0) {
            // Integer division widened to float, exactly as the Java `frames.size() / fps` assigned to
            // a float did. fps 0 throws here just as it did there; frames absent (the Java's NPE) now
            // reads as a zero-frame effect, i.e. it ends at once.
            timeAction = ((effect.frames?.size ?: 0) / effect.fps).toFloat()
        }
        if (effectLaunchedTime > timeAction) {
            stopLaunchedEffect()
        }
    }

    protected open fun updateEffectAction(dt: Float) {
        val effect = effectAction
        if (effect != null && effect.targetDuration != 0f) {
            effectActionTime += dt
            val timeAction = effect.targetDuration
            var isTerminated = false
            // update() has already dereferenced currentState non-null before calling this; the
            // `?: return` names that order instead of asserting it.
            val state = currentState ?: return
            if (timeAction < 0 || !state.isLooping) {
                isTerminated = state.isCompleted(stateTime)
            } else if (effectActionTime > timeAction) {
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
                effectAction = effect
            }
            EventDispatcher.onInteractionEvent(
                // `?.name`: the EFFECT_START event simply carries no value for a nameless effect,
                // where the Java's id!! threw.
                InteractionEvent(id, InteractionEvent.EventType.EFFECT_START.name, effect.id?.name)
            )
        }
        return false
    }

    open fun onStopEffectInteraction(aEntity: CollisionEffectComponent): Boolean {
        val action = effectAction
        if (action != null && action.duration == 0f) {
            stopEffectAction()
            return true
        }

        return false
    }

    override fun onCollisionEffectStart(aEntity: CollisionEffectComponent): Boolean {
        if (!collisionsEffect.contains(aEntity, false)) {
            collisionsEffect.add(aEntity)
            onStartEffectInteraction(aEntity)
            return true
        }
        return false
    }

    override fun onCollisionEffectStop(aEntity: CollisionEffectComponent): Boolean {
        if (collisionsEffect.contains(aEntity, false)) {
            collisionsEffect.removeValue(aEntity, false)
            onStopEffectInteraction(aEntity)
            return true
        }
        return false
    }

    override fun getCollisionEffect(): Array<CollisionEffectComponent> = collisionsEffect

    fun launchEffect(aEffect: Effect) {
        // The zone is built in a local first: it becomes both the field and the component, so the
        // chain of zoneLaunchedEffect!!/effectLaunched!! the Java kept re-reading is one pass here.
        effectLaunched = aEffect
        effectLaunchedTime = 0f
        val zone = CircleShape()
        zone.setRadius(aEffect.distance)
        zoneLaunchedEffect = zone
        val interactionShape = shapeInteraction
        val xOffset = interactionShape.getWidth() / 2 - zone.getShape().radius
        val yOffset = interactionShape.getHeight() / 2 - aEffect.distance
        zone.setX(interactionShape.getX() + xOffset)
        zone.setY(interactionShape.getY() + yOffset)
        if (aEffect.distance > 0) {
            add(CollisionEffectComponent(aEffect, zone, id))
        }
        val sound = aEffect.sound
        if (sound != null && sound.isNotEmpty()) {
            AudioManager.onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_PLAY_ONCE, sound))
        }
    }

    // InteractionHero overrides this to chain the town-portal map change, and it needs to see the
    // effect that was playing before the base class clears it — hence the local copy it takes first.
    protected open fun stopLaunchedEffect() {
        remove(CollisionEffectComponent::class.java)
        val effect = effectLaunched ?: return

        val sound = effect.sound
        if (sound != null && sound.isNotEmpty()) {
            AudioManager.onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_STOP, sound))
        }

        if (effect.id == Effect.Type.PORTAL) {
            // Inside this branch the id is the PORTAL constant, so `?.name` never yields null here;
            // it only lets the compiler see what the `!!` asserted.
            EventDispatcher.onInteractionEvent(
                InteractionEvent(id, InteractionEvent.EventType.EFFECT_STOP.name, effect.id?.name)
            )
        }
        effectLaunched = null
        effectLaunchedTime = 0f
    }

    protected open fun stopEffectAction() {
        val action = effectAction ?: return
        EventDispatcher.onInteractionEvent(
            InteractionEvent(id, InteractionEvent.EventType.EFFECT_STOP.name, action.id?.name)
        )
        effectAction = null
        effectActionTime = 0f
    }

    protected open fun renderEffect(aBatch: Batch?) {
        val effect = effectLaunched ?: return
        // No current frame means nothing to size the effect by — the Java drew straight into an NPE.
        val frame = currentFrame ?: return

        val transform: TransformComponent = this.getComponent(TransformComponent::class.java)

        // Effect.renderEffect takes a non-null Batch; the Java passed the batch through without a
        // check, and a null batch failed inside Effect the same way.
        effect.renderEffect(
            aBatch!!,
            frame.regionWidth,
            frame.regionHeight,
            transform.position.x + transform.originOffset.x,
            transform.position.y + transform.originOffset.y,
            transform.scale,
            effectLaunchedTime
        )
    }

    /*************************************** TOUCH ************************************/

    protected open fun hasTouchInteraction(x: Float, y: Float): Boolean = isClickable

    open fun onTouchInteraction() {}

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean = false

    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        val cursorPoint = Vector3()

        // A touch cannot be placed in the world without a camera (the Java's camera!! was an NPE
        // from the same impossible state — buildMapInteractions hands mCamera to every interaction it
        // creates, and the hero gets it right after Player(this), before any input is handled).
        val cam = camera ?: return false
        cam.unproject(cursorPoint.set(x, y, 0f))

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
