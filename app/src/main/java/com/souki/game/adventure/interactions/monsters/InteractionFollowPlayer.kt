package com.souki.game.adventure.interactions.monsters

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.interactions.Interaction
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.map.GameMap

// Chases the hero directly instead of walking a path: every frame it aims at the hero, then slides as
// far as the first obstacle allows. Blocked by anything at all, including the hero.
//
// The m* names and the preallocation in the constructor are kept on purpose: update() reuses these
// Vector2 every frame instead of allocating, which is the reason they are fields.
open class InteractionFollowPlayer(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    protected var mSpeedFactor: Float = 0f
    protected var mTmpVelocity: Vector2
    protected var mTmpPosFinale: Vector2
    protected var mTmpPosTarget: Vector2
    protected var mPos2D: Vector2
    protected var mEntities: Array<Entity>? = null

    init {
        mTmpVelocity = Vector2()
        mTmpPosFinale = Vector2()
        mPos2D = Vector2()
        mTmpPosTarget = Vector2()
        mSpeedFactor = 1f
        // "speedFactor" is quoted in the data ("speedFactor": "0.5"), hence valueOf on a String.
        if (properties.containsKey("speedFactor")) {
            mSpeedFactor = java.lang.Float.valueOf(properties["speedFactor"] as String)
        }
        initialize(x, y, aMapping)
    }

    override fun update(dt: Float) {
        val velocity = this.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            // A map without a hero gives the monster nothing to follow: it simply does not move this
            // frame, where the Java's getPlayer()!! was an NPE.
            val hero = map.getPlayer()?.getHero() ?: return
            // Declared nullable, and the comparison suppressed, because the Java null-tested the result;
            // getPosition() cannot return null, so the else branch below is unreachable, exactly as it
            // was in the Java.
            @Suppress("SENSELESS_COMPARISON")
            val target: Vector2? = hero.getPosition()
            if (target != null) {
                val transform = this.getComponent(TransformComponent::class.java)
                mPos2D.set(transform.position.x, transform.position.y)
                var dx = (target.x - mPos2D.x).toDouble()
                var dy = (target.y - mPos2D.y).toDouble()

                PathMap.computeVelocityForDisplacement(
                    mTmpVelocity, dx, dy, PathHero.HERO_VELOCITY * mSpeedFactor
                )

                // compute virtual next pos to check collision
                mTmpPosTarget.set(mPos2D.x + mTmpVelocity.x * dt, mPos2D.y + mTmpVelocity.y * dt)

                // Wave 6 ruling: getInstance() stays nullable through teardown; no engine means no
                // obstacle snapshot, and mEntities is nullable for exactly that.
                mEntities = EntityEngine.getInstance()
                    ?.getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
                    ?.toArray(Entity::class.java)

                // The shape is moved to the candidate position for the test and put back right after —
                // the shape objects are the ones the systems use, so this is a scratch use, not a move.
                // (The local now just names the property; wave 10 made shapeCollision non-null.)
                val myShapeCollision = shapeCollision
                myShapeCollision.setX(mTmpPosTarget.x)
                myShapeCollision.setY(mTmpPosTarget.y)
                if (!ShapeUtils.overlaps(myShapeCollision, hero.shapeCollision)) {
                    myShapeCollision.setX(mPos2D.x)
                    myShapeCollision.setY(mPos2D.y)

                    if (ShapeUtils.checkMove(
                            mEntities, myShapeCollision, mTmpPosTarget, null, mTmpPosFinale, 5
                        )
                    ) {
                        dx = (mTmpPosFinale.x - mPos2D.x).toDouble()
                        dy = (mTmpPosFinale.y - mPos2D.y).toDouble()

                        PathMap.computeVelocityForDisplacement(
                            mTmpVelocity, dx, dy, PathHero.HERO_VELOCITY * mSpeedFactor
                        )
                        setMovable(true)
                        setVelocity(mTmpVelocity)
                    } else {
                        setVelocity(0f, 0f)
                    }
                } else {
                    setVelocity(0f, 0f)
                }
            } else {
                setVelocity(0f, 0f)
            }
        }
        super.update(dt)
    }

    open fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        (aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0) ||
            ((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0)

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)

        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                // Touching the hero stops the chase outright (it is a hit); anything else only cancels
                // this frame's step.
                if ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0) {
                    setMovable(false)
                    return true
                } else {
                    val velocityComponent = this.getComponent(VelocityComponent::class.java)
                    if (velocityComponent != null) {
                        setVelocity(0f, 0f)
                        return true
                    }
                }
            }
        }
        return ret
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        val ret = super.onCollisionObstacleStop(aEntity)
        if (ret) {
            // A frozen monster stays stopped when the hero walks away — the freeze is what stops it.
            // ?. on the action: a monster with no effect action is not frozen, which is what the
            // `effectAction == null ||` of the Java spelled.
            if ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0 &&
                effectAction?.id != Effect.Type.FREEZE
            ) {
                setMovable(true)
            }
        }

        return ret
    }

    // Thawing restarts the chase even if nothing is colliding any more.
    override fun stopEffectAction() {
        val action = effectAction
        if (action != null && action.id == Effect.Type.FREEZE) {
            setMovable(true)
        }
        super.stopEffectAction()
    }
}
