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
import java.util.Arrays
import java.util.Comparator

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionObstacleSystem : EntitySystem() {

    private var entities: Array<Entity>? = null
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
        val theEntities = mImmutablesEntities
        if (theEntities == null)
            return

        entities = theEntities.toArray(Entity::class.java)
        Arrays.sort(entities, velocityComparator)

        val sortedEntities = entities
        if (sortedEntities == null)
            return
        for (i in 0 until sortedEntities.size) {
            val entity = sortedEntities[i]
            processEntity(entity, deltaTime, i)

        }
    }

    fun processEntity(entity: Entity, deltaTime: Float, startIdx: Int) {
        val collisionObstacleComponent: CollisionObstacleComponent = entity.getComponent(CollisionObstacleComponent::class.java)
            ?: return
        if (collisionObstacleComponent.mHandler == null)
            return
        // No early return when the field is still unset: the Java read the field and would throw an
        // NPE, so the null dereference is kept observable (the field is filled by update()).
        val sortedEntities = entities!!
        val mvt = Intersector.MinimumTranslationVector()

        for (j in startIdx + 1 until sortedEntities.size) {
            val otherEntity = sortedEntities[j]
            if (otherEntity === entity)
                continue

            val otherCollisionObstacleComponent: CollisionObstacleComponent =
                otherEntity.getComponent(CollisionObstacleComponent::class.java) ?: continue

            val areBoundsOverlap = ShapeUtils.isBoundsOverlap(collisionObstacleComponent.mShape!!, otherCollisionObstacleComponent.mShape!!, 0.5f)

            if (areBoundsOverlap && ShapeUtils.overlaps(collisionObstacleComponent.mShape, otherCollisionObstacleComponent.mShape)) {
                if (!otherCollisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                    otherCollisionObstacleComponent.mHandler!!.onCollisionObstacleStart(collisionObstacleComponent, false)
                }
                if (!collisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                    collisionObstacleComponent.mHandler!!.onCollisionObstacleStart(otherCollisionObstacleComponent, false)
                }
            } else if (areBoundsOverlap && ShapeUtils.overlaps(collisionObstacleComponent.mShape, otherCollisionObstacleComponent.mShape, mvt)) {
                if (mvt.depth >= Math.sqrt(PathMap.CHECK_RADIUS.toDouble())) {
                    if (!otherCollisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherCollisionObstacleComponent.mHandler!!.onCollisionObstacleStart(collisionObstacleComponent, false)
                    }
                    if (!collisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        collisionObstacleComponent.mHandler!!.onCollisionObstacleStart(otherCollisionObstacleComponent, false)
                    }

                }
            } else {

                var hasCollisionInTime = areBoundsOverlap && hasCollisionInTime(entity, collisionObstacleComponent, otherCollisionObstacleComponent, deltaTime)
                if (!hasCollisionInTime && areBoundsOverlap) {
                    hasCollisionInTime = hasCollisionInTime(otherEntity, otherCollisionObstacleComponent, collisionObstacleComponent, deltaTime)
                }
                if (hasCollisionInTime && areBoundsOverlap) {
                    if (!otherCollisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherCollisionObstacleComponent.mHandler!!.onCollisionObstacleStart(collisionObstacleComponent, true)
                    }
                    if (!collisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        collisionObstacleComponent.mHandler!!.onCollisionObstacleStart(otherCollisionObstacleComponent, true)
                    }

                } else {

                    if (collisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(otherCollisionObstacleComponent, false)) {
                        collisionObstacleComponent.mHandler!!.onCollisionObstacleStop(otherCollisionObstacleComponent)
                    }
                    if (otherCollisionObstacleComponent.mHandler!!.getCollisionObstacle().contains(collisionObstacleComponent, false)) {
                        otherCollisionObstacleComponent.mHandler!!.onCollisionObstacleStop(collisionObstacleComponent)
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
            val bounds = aCollisionObstacleComponent.mShape!!.getBounds()

            p1.set(bounds.x, bounds.y)
            p2.set(bounds.x + dx, bounds.y + dy)
            if (ShapeUtils.segmentIntersectShape(p1, p2, aOtherCollisionObstacleComponent.mShape!!)) {
                return true
            } else {
                p1.set(bounds.x + bounds.getWidth(), bounds.y)
                p2.set(bounds.x + bounds.getWidth() + dx, bounds.y + dy)
                if (ShapeUtils.segmentIntersectShape(p1, p2, aOtherCollisionObstacleComponent.mShape!!)) {
                    return true
                } else {
                    p1.set(bounds.x, bounds.y + bounds.getHeight())
                    p2.set(bounds.x + dx, bounds.y + bounds.getHeight() + dy)
                    if (ShapeUtils.segmentIntersectShape(p1, p2, aOtherCollisionObstacleComponent.mShape!!)) {
                        return true
                    } else {
                        p1.set(bounds.x + bounds.getWidth(), bounds.y + bounds.getHeight())
                        p2.set(bounds.x + bounds.getWidth() + dx, bounds.y + bounds.getHeight() + dy)
                        if (ShapeUtils.segmentIntersectShape(p1, p2, aOtherCollisionObstacleComponent.mShape!!)) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }
}
