package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Engine
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.EntitySystem
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.VelocityComponent


/**
 * Created by vincent on 26/07/2016.
 */

class CollisionObstacleSystem : EntitySystem() {

    private var mImmutablesEntities: ImmutableArray<Entity>? = null

    private val velocityComparator = Comparator<Entity> { lhs, rhs ->
        val lhsvelocity = lhs.getComponent(VelocityComponent::class.java)
        val rhsvelocity = rhs.getComponent(VelocityComponent::class.java)

        if (lhsvelocity == null && rhsvelocity == null) {
            0
        } else if (lhsvelocity == null) {
            -1
        } else if (rhsvelocity == null) {
            1
        } else {
            if (rhsvelocity.x * rhsvelocity.x + rhsvelocity.y * rhsvelocity.y < lhsvelocity.x * lhsvelocity.x + lhsvelocity.y * lhsvelocity.y) 1 else -1
        }
    }

    private val pm: ComponentMapper<CollisionObstacleComponent> = ComponentMapper.getFor(CollisionObstacleComponent::class.java)

    init {
        priority = 0
    }

    override fun addedToEngine(engine: Engine) {
        mImmutablesEntities = engine.getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
    }

    override fun update(deltaTime: Float) {
        val theEntities = mImmutablesEntities ?: return

        // The sorted array is a local now, not the field the Java kept between update() and
        // processEntity(): processEntity had to entities!! it back, and a Kotlin property could not
        // be the non-null field the Java's array parameter effectively was.
        val sortedEntities = theEntities.toArray(Entity::class.java)
        sortedEntities.sortWith(velocityComparator)

        for (i in sortedEntities.indices) {
            processEntity(sortedEntities, i, deltaTime)
        }
    }

    // Named as the Java (entity, deltaTime, startIdx) apart from the array coming first: this is the
    // pairwise sweep — entity against every entity after it in the velocity order.
    private fun processEntity(sortedEntities: Array<Entity>, startIdx: Int, deltaTime: Float) {
        val entity = sortedEntities[startIdx]
        val collisionObstacleComponent = entity.getComponent(CollisionObstacleComponent::class.java)
            ?: return
        val handler = collisionObstacleComponent.mHandler
        val shape = collisionObstacleComponent.mShape
        val mvt = Intersector.MinimumTranslationVector()

        for (j in startIdx + 1 until sortedEntities.size) {
            val otherEntity = sortedEntities[j]
            if (otherEntity === entity)
                continue

            val otherCollisionObstacleComponent: CollisionObstacleComponent =
                otherEntity.getComponent(CollisionObstacleComponent::class.java) ?: continue
            val otherHandler = otherCollisionObstacleComponent.mHandler
            val otherShape = otherCollisionObstacleComponent.mShape

            val areBoundsOverlap = ShapeUtils.isBoundsOverlap(shape, otherShape, 0.5f)

            if (areBoundsOverlap && ShapeUtils.overlaps(shape, otherShape)) {
                if (!otherHandler.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                    otherHandler.onCollisionObstacleStart(collisionObstacleComponent, false)
                }
                if (!handler.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                    handler.onCollisionObstacleStart(otherCollisionObstacleComponent, false)
                }
            } else if (areBoundsOverlap && ShapeUtils.overlaps(shape, otherShape, mvt)) {
                if (mvt.depth >= Math.sqrt(PathMap.CHECK_RADIUS.toDouble())) {
                    if (!otherHandler.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherHandler.onCollisionObstacleStart(collisionObstacleComponent, false)
                    }
                    if (!handler.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        handler.onCollisionObstacleStart(otherCollisionObstacleComponent, false)
                    }

                }
            } else {

                var hasCollisionInTime = areBoundsOverlap && hasCollisionInTime(entity, collisionObstacleComponent, otherCollisionObstacleComponent, deltaTime)
                if (!hasCollisionInTime && areBoundsOverlap) {
                    hasCollisionInTime = hasCollisionInTime(otherEntity, otherCollisionObstacleComponent, collisionObstacleComponent, deltaTime)
                }
                if (hasCollisionInTime && areBoundsOverlap) {
                    if (!otherHandler.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherHandler.onCollisionObstacleStart(collisionObstacleComponent, true)
                    }
                    if (!handler.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        handler.onCollisionObstacleStart(otherCollisionObstacleComponent, true)
                    }

                } else {

                    if (handler.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        handler.onCollisionObstacleStop(otherCollisionObstacleComponent)
                    }
                    if (otherHandler.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherHandler.onCollisionObstacleStop(collisionObstacleComponent)
                    }
                }
            }

        }

    }

    private fun hasCollisionInTime(aEntity: Entity, aCollisionObstacleComponent: CollisionObstacleComponent, aOtherCollisionObstacleComponent: CollisionObstacleComponent, deltaTime: Float): Boolean {
        val velocity = aEntity.getComponent(VelocityComponent::class.java)
        if (velocity != null) {
            val dx = velocity.x * deltaTime
            val dy = velocity.y * deltaTime
            val p1 = Vector2()
            val p2 = Vector2()
            val bounds = aCollisionObstacleComponent.mShape.getBounds()
            // One local for the other shape the four corner tests below share.
            val otherShape = aOtherCollisionObstacleComponent.mShape

            p1.set(bounds.x, bounds.y)
            p2.set(bounds.x + dx, bounds.y + dy)
            if (ShapeUtils.segmentIntersectShape(p1, p2, otherShape)) {
                return true
            } else {
                p1.set(bounds.x + bounds.getWidth(), bounds.y)
                p2.set(bounds.x + bounds.getWidth() + dx, bounds.y + dy)
                if (ShapeUtils.segmentIntersectShape(p1, p2, otherShape)) {
                    return true
                } else {
                    p1.set(bounds.x, bounds.y + bounds.getHeight())
                    p2.set(bounds.x + dx, bounds.y + bounds.getHeight() + dy)
                    if (ShapeUtils.segmentIntersectShape(p1, p2, otherShape)) {
                        return true
                    } else {
                        p1.set(bounds.x + bounds.getWidth(), bounds.y + bounds.getHeight())
                        p2.set(bounds.x + bounds.getWidth() + dx, bounds.y + bounds.getHeight() + dy)
                        if (ShapeUtils.segmentIntersectShape(p1, p2, otherShape)) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }
}
