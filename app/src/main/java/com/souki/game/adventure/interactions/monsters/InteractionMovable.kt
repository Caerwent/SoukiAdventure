package com.souki.game.adventure.interactions.monsters

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.IInteractionActivateBehavior
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionFollowPath
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionState
import com.souki.game.adventure.map.GameMap

// A block that slides toward the hero by a fixed distance when a WAVE effect reaches it, provided
// nothing stands between the two. Once pushed it stops again — it is a movable crate, not a monster.
//
// It is also an IInteractionActivateBehavior, so a PUSH_* activator lets it through as a pusher.
class InteractionMovable(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionFollowPath(aDef, x, y, aMapping, aProperties, aMap), IInteractionActivateBehavior {

    protected var mDistance: Float = 0f

    init {
        mType = IInteraction.Type.MONSTER
        // "distance" is quoted in the data ("distance": "1"), hence valueOf on a String rather than a
        // cast to Float.
        if (mProperties.containsKey("distance")) {
            mDistance = java.lang.Float.valueOf(mProperties["distance"] as String)
        }
        initialize(x, y, aMapping)
    }

    // Being started or stopped is an event of its own: the crate plays its idle animation each time.
    override fun setMovable(isMovable: Boolean) {
        super.setMovable(isMovable)
        setState(InteractionState.STATE_IDLE)
    }

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            if (hasCollisionObstacle(aEntity)) {
                setMovable(false)
            }
        }
        // The crate never "resumes" on its own once stopped, so the interruption flag the base class set
        // is cleared right here.
        mIsInterruptedByObstacle = false
        return ret
    }

    override fun onStartEffectInteraction(aEntity: CollisionEffectComponent): Boolean {
        val effect = aEntity.mEffect
        if (effect != null && effect.id == Effect.Type.WAVE) {
            computeMovement()
        }
        return false
    }

    // One straight hop toward the hero, mDistance long, only if no obstacle crosses the segment. The hop
    // is then walked as a two-point path so the normal path-following code does the moving.
    protected fun computeMovement() {
        // The VelocityComponent is fetched as the Java did and then never read — the movement is driven
        // by the path built below, not by the velocity written here.
        this.getComponent(VelocityComponent::class.java)

        var canMove: Boolean
        mPath = null

        val hero = mMap?.getPlayer()?.getHero()
        val heroShapeInteraction = hero?.getShapeInteraction()
        val shapeInteraction = mShapeInteraction
        if (hero != null && heroShapeInteraction != null && shapeInteraction != null) {
            val rectTarget: Rectangle = heroShapeInteraction.getBounds()
            val bounds: Rectangle = shapeInteraction.getBounds()
            val transform = this.getComponent(TransformComponent::class.java)
            val selfPos2D = Vector2()
            selfPos2D.set(transform.position.x + bounds.width / 2, transform.position.y)
            val targetPos2D = Vector2()
            targetPos2D.set(rectTarget.x + rectTarget.width / 2, rectTarget.y)

            val angle = Math.atan2(
                (selfPos2D.y - targetPos2D.y).toDouble(),
                (selfPos2D.x - targetPos2D.x).toDouble()
            )

            val finalPos2D = Vector2()
            val newX = transform.position.x + mDistance * Math.cos(angle).toFloat()
            val newY = transform.position.y + mDistance * Math.sin(angle).toFloat()
            finalPos2D.set(newX, newY)

            val entities: Array<Entity> = EntityEngine.getInstance()!!
                .getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
                .toArray(Entity::class.java)

            canMove = true
            if (entities.isNotEmpty()) {
                val myShapeCollision: Shape<*>? = getShapeCollision()
                for (i in entities.indices) {
                    // !! on the component: the Java dereferenced it without a guard, so an entity in this
                    // family without one was an NPE there too.
                    val collision = entities[i].getComponent(CollisionObstacleComponent::class.java)!!
                    val collisionShape = collision.mShape
                    // An obstacle with no shape, or this very crate, says nothing about the path.
                    if (collisionShape == null || collisionShape === myShapeCollision) continue

                    if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
                        ((collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0)
                    ) {
                        if (ShapeUtils.segmentIntersectShape(selfPos2D, finalPos2D, collisionShape)) {
                            canMove = false
                            break
                        }
                    }
                }
            }

            if (canMove) {
                val mTmpVelocity = Vector2()
                PathMap.computeVelocityForDisplacement(
                    mTmpVelocity,
                    (finalPos2D.x - selfPos2D.x).toDouble(),
                    (finalPos2D.y - selfPos2D.y).toDouble(),
                    PathHero.HERO_VELOCITY
                )
                setMovable(true)
                mPath = PathMap(mId)
                mPath!!.addPoint(transform.position.x, transform.position.y)
                mPath!!.addPoint(finalPos2D.x, finalPos2D.y)
                canMove = true
            }
        } else {
            canMove = false
        }

        if (!canMove) {
            setMovable(false)
        }
    }
}
