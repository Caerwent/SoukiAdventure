package com.souki.game.adventure.interactions.monsters

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.IInteractionActivateBehavior
import com.souki.game.adventure.interactions.Interaction
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionHero
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionState
import com.souki.game.adventure.map.GameMap

// A tank that only moves in the four cardinals: it picks the one axis that overlaps the hero, checks
// that nothing stands between them, and charges. Touching anything while charging detonates it with a
// WAVE effect — which is also what pushes the movable crates.
//
// It starts stopped (setMovable(false) after initialize) and only the update loop decides to start it.
class InteractionMonsterTank(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap), IInteractionActivateBehavior {

    protected var mSpeedFactor: Float = 0f
    protected var mTmpVelocity: Vector2
    protected var mTmpPosFinale: Vector2
    protected var mTmpPosTarget: Vector2
    protected var mPos2D: Vector2
    protected var mEntities: Array<Entity>? = null

    init {
        type = IInteraction.Type.MONSTER
        mTmpVelocity = Vector2()
        mTmpPosFinale = Vector2()
        mPos2D = Vector2()
        mTmpPosTarget = Vector2()
        mSpeedFactor = 1f
        interactionBorderSize = 0f
        if (properties.containsKey("speedFactor")) {
            mSpeedFactor = java.lang.Float.valueOf(properties["speedFactor"] as String)
        }
        initialize(x, y, aMapping)

        setMovable(false)
    }

    override fun update(dt: Float) {
        val velocity = this.getComponent(VelocityComponent::class.java)
        // Once it is moving, or once it has exploded, there is nothing to decide any more.
        if (velocity == null && currentState!!.name != InteractionState.STATE_EXPLODE) {
            var canMove = false
            val map = map
            val hero = map?.getPlayer()?.getHero()
            // shapeInteraction/shapeCollision are non-null since wave 10, so only the hero lookup
            // stays a null test; the shapes are read straight from the property.
            if (hero != null) {
                val target = hero.getPosition()
                val rectTarget: Rectangle = hero.shapeInteraction.getBounds()
                val bounds: Rectangle = shapeInteraction.getBounds()
                val transform = this.getComponent(TransformComponent::class.java)
                mPos2D.set(transform.position.x, transform.position.y)

                // The tank charges along the single axis on which its sprite overlaps the hero's; if it
                // overlaps on neither it does not move.
                var angleWithTarget = 0f

                if (bounds.x + bounds.width >= rectTarget.x && bounds.x < rectTarget.x + rectTarget.width) {
                    angleWithTarget = if (bounds.y < rectTarget.y) 90f else 270f
                    canMove = true
                } else if (bounds.y + bounds.height >= rectTarget.y && bounds.y < rectTarget.y + rectTarget.height) {
                    angleWithTarget = if (bounds.x < rectTarget.x) 0f else 180f
                    canMove = true
                }
                if (canMove) {
                    mEntities = EntityEngine.getInstance()!!
                        .getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
                        .toArray(Entity::class.java)

                    val entities = mEntities
                    if (entities != null && entities.isNotEmpty()) {
                        val heroShapeCollision = hero.shapeCollision
                        val myShapeCollision = shapeCollision
                        for (i in entities.indices) {
                            val collision =
                                entities[i].getComponent(CollisionObstacleComponent::class.java)
                            // The hero and this tank itself are not obstacles for the tank; the shape
                            // comparison covers "the same shape" now that every component has one.
                            if (collision == null ||
                                collision.mShape === heroShapeCollision || collision.mShape === myShapeCollision
                            ) continue

                            if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                                ((collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0)
                            ) {
                                if (ShapeUtils.segmentIntersectShape(mPos2D, target, collision.mShape)) {
                                    canMove = false
                                    break
                                }
                            }
                        }
                    }
                }
                if (canMove) {
                    val radians = MathUtils.degreesToRadians
                    // The float*float product of the Java is kept before widening for Math.cos.
                    val cosAngle = Math.cos((angleWithTarget * radians).toDouble())
                    val sinAngle = Math.sin((angleWithTarget * radians).toDouble())
                    mTmpVelocity.set(
                        (PathHero.HERO_VELOCITY * mSpeedFactor * cosAngle).toFloat(),
                        (PathHero.HERO_VELOCITY * mSpeedFactor * sinAngle).toFloat()
                    )
                    setMovable(true)
                    setVelocity(mTmpVelocity)
                    canMove = true
                }
            }

            if (!canMove) {
                setMovable(false)
            }
        }
        super.update(dt)
    }

    // Not an override: Interaction declares no such method, as in the Java (no @Override there).
    fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        (aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            (((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0))

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                if (isMovable) {
                    setMovable(false)
                    setState(InteractionState.STATE_EXPLODE)
                    // The effect is built here rather than loaded: a tank always applies the same wave,
                    // for as long as its explode state plays.
                    val waveEffect = Effect()
                    waveEffect.id = Effect.Type.WAVE
                    waveEffect.targetDuration = 5f
                    waveEffect.targetState = InteractionState.STATE_EXPLODE
                    effectAction = waveEffect
                }
                return true
            }
        }
        return ret
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        aEntity.mInteraction is InteractionHero

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        if (currentState!!.name != InteractionState.STATE_EXPLODE && isMovable) {
            val map = map!!
            EventDispatcher.onMapReloadRequested(map.mapName, map.getFromMapId())
        }
    }
}
