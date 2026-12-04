package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.effects.EffectFactory
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.ItemInteraction
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.persistence.Profile

// The player's avatar. It walks the path the touch controller gives it (and stops the moment something
// blocks it), picks up items by walking over them, and carries the town-portal state: which map the
// player came from, and therefore where the portal sends them back.
//
// getPath()/setPath() keep their Java names — GameScreen reads getPath() and five move controllers plus
// GameMap call setPath(); a property named `path` would put a second `getPath` on the class.
class InteractionHero(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    // `protected float stateTime` in the Java, read and written only here (the move controllers and
    // GameScreen never touched it). Renamed to mWalkTime in wave 9: Interaction's own stateTime became a
    // Kotlin property in this wave, and a subclass field of the same name now hides it, which Kotlin
    // rejects. The two clocks are genuinely different — this one counts the walk order's elapsed time —
    // so shadowing was never intended and the subclass field is the one that had to give.
    private var mWalkTime: Float = 0f // elapsed time of the current walk order

    // private: these were package-private fields in the Java, and with the subclasses now Kotlin nothing
    // outside this class touches them — GameScreen reads the path through getPath(), GameMap and the move
    // controllers go through setPath()/setTownPortalInfo().
    private var mPortalInfo: MapTownPortalInfo? = null

    private var mPath: PathHero? = null

    init {
        type = IInteraction.Type.HERO
        initialize(x, y, aMapping)
        collisionType = CollisionObstacleComponent.HERO
    }

    override fun hasTouchInteraction(x: Float, y: Float): Boolean = isClickable

    override fun setMovable(isMovable: Boolean) {
        super.setMovable(isMovable)
        // Stopping (a freeze, an obstacle, a frozen state) also drops the order to walk somewhere.
        // this.isMovable and not the like-named parameter: the Java re-read the getter, i.e. what the
        // base ended up storing, and keeps doing so if setMovable ever clamps what it writes.
        if (mPath != null && !this.isMovable) {
            setPath(null)
        }
    }

    fun getPath(): PathHero? = mPath

    fun setPath(p: PathHero?) {
        mPath = p
        if (p == null) {
            setVelocity(0f, 0f)
        } else {
            p.reset()
        }

        mWalkTime = 0f
    }

    // Draws the hero's sprite at an arbitrary spot at half alpha — the shadow-like marker the touch
    // controller shows where the player tapped. The alpha is restored, as the Java restored it.
    fun renderShadowed(x: Float, y: Float, batch: Batch?) {
        val transform = this.getComponent(TransformComponent::class.java)

        // A frameless hero draws no shadow spot (the Java's currentFrame!! / batch!! were NPEs).
        val frame = currentFrame ?: return
        val spriteBatch = batch ?: return
        val width = frame.regionWidth.toFloat()
        val height = frame.regionHeight.toFloat()
        //Allow for Offset
        val originX = 0f //transform.originOffset.x;
        val originY = 0f //transform.originOffset.y;
        val color = spriteBatch.getColor()
        val oldTrans = color.a
        color.a *= 0.5f

        spriteBatch.draw(
            frame,
            x + transform.originOffset.x, y + transform.originOffset.y,
            originX, originY,
            width, height,
            transform.scale, transform.scale,
            transform.angle
        )
        color.a = oldTrans
    }

    override fun update(dt: Float) {
        super.update(dt)
        val path = mPath
        if (path != null) {
            if (path.hasNextPoint()) {
                val transform = this.getComponent(TransformComponent::class.java)
                // float heroShapeHalfWidth = map.getPlayer().getHero().shapeRendering.getWidth() / 2;
                val pos2D = Vector2(transform.position.x /*+ heroShapeHalfWidth*/, transform.position.y)
                val velocity = path.getVelocityForPosAndTime(pos2D, dt, id)
                setVelocity(velocity)

                mWalkTime += dt
            } else {
                // Walking the whole path releases the PathHero's entity from the engine.
                path.destroy()
                mPath = null
                setVelocity(0f, 0f)
                mWalkTime = 0f
            }
        } else {
            setVelocity(0f, 0f)
            mWalkTime = 0f
        }
    }

    /************************ PHYSICAL COLLISION *********************************/
    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if ((aEntity.mType.toInt() and CollisionObstacleComponent.ITEM.toInt()) != 0) {
                AudioManager.onAudioEvent(AudioManager.ITEM_FOUND_SOUND)

                // `.item`: ItemInteraction is Kotlin, and its accessor is the generated getItem().
                EventDispatcher
                    .onItemFound((aEntity.mData as ItemInteraction).item)
                // false: the item is not an obstacle, the walk must continue through it.
                return false
            } else if ((aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                ((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0)
            ) {
                mPath?.let {
                    it.destroy()
                    mPath = null
                    setVelocity(0f, 0f)
                }
                return true
            }
        }
        return ret
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean = false

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {}

    /************************ EFFECT *********************************/
    // The town portal is one effect that outlives its own playback: when it stops, that is the moment
    // the map change is asked for. Hence the local copy of the effect taken before the base class clears
    // effectLaunched.
    override fun stopLaunchedEffect() {
        val stoppedEffect = effectLaunched
        super.stopLaunchedEffect()

        if (stoppedEffect != null && stoppedEffect.id == Effect.Type.PORTAL) {
            // check if it is :
            // - an arrival into the default map
            // - a come back to the invoking map
            // - an invocation into a map
            // - an invocation into the default map
            val portalInfo = mPortalInfo
            if (portalInfo != null) {
                // originMap is nullable on the value the panels build, but every caller that hands a
                // portalInfo here has just written map.mapName into it; a null one asks for a map named
                // null in the else, where the Java's originMap!!.compareTo threw.
                if (portalInfo.originMap == map.mapName) {
                    // it's a come back to the invoking map
                    mPortalInfo = null
                    stoppedEffect.setPlayMode(Animation.PlayMode.NORMAL)
                } else if (stoppedEffect.getPlayMode() == Animation.PlayMode.REVERSED) {
                    // it's an arrival into the default map
                    stoppedEffect.setPlayMode(Animation.PlayMode.NORMAL)
                } else {
                    // it's an invocation into the default map
                    EventDispatcher.onNewMapRequested(portalInfo.originMap, portalInfo)
                }
            } else {
                // it's an invocation into a map
                val newPortalInfo = MapTownPortalInfo()
                newPortalInfo.originMap = map.mapName
                newPortalInfo.x = x
                newPortalInfo.y = y
                mPortalInfo = newPortalInfo

                val gameMode = Profile.getInstance().gameMode
                if (gameMode == Profile.GAME_MODE.MODE_FINAL) {
                    EventDispatcher.onNewMapRequested(MyGame.FINAL_MAP, newPortalInfo)
                } else if (gameMode == Profile.GAME_MODE.MODE_ENDED) {
                    EventDispatcher.onNewMapRequested(MyGame.ENDED_MAP, newPortalInfo)
                } else {
                    EventDispatcher
                        .onNewMapRequested(MyGame.DEFAULT_MAP_NAME, newPortalInfo)
                }
            }
        }
    }

    /**
     * used to map associated to the default one
     *
     * @param aPortalInfo the portal info to be transfered in this map
     */
    fun setTownPortalInfo(aPortalInfo: MapTownPortalInfo?) {
        mPortalInfo = aPortalInfo
    }

    fun getTownPortalInfo(): MapTownPortalInfo? = mPortalInfo

    /**
     * use it to launch a town portal arrival effect
     *
     * @param aPortalInfo the source town portal info
     */
    fun launchTownPortalArrivalEffect(aPortalInfo: MapTownPortalInfo?) {
        mPortalInfo = aPortalInfo

        // The PORTAL effect is one of the hand-built ones in EffectFactory and cannot be missing;
        // `?: return` names that where the Java asserted it.
        val portalBackEffect = EffectFactory.getEffect(Effect.Type.PORTAL) ?: return
        portalBackEffect.setPlayMode(Animation.PlayMode.REVERSED)
        launchEffect(portalBackEffect)
    }
}
