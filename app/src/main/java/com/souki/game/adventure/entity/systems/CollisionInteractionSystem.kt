package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.systems.IteratingSystem
import com.badlogic.ashley.utils.ImmutableArray
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionInteractionSystem : IteratingSystem(Family.one(CollisionInteractionComponent::class.java, CollisionEffectComponent::class.java).get()) {

    init {
        priority = 0
    }

    override fun processEntity(entity: Entity, deltaTime: Float) {
        // The `!!` on getEntities() mirrors the Java dereference; Ashley fills it in addedToEngine.
        val entities: ImmutableArray<Entity> = entities!!

        val effectComponent = entity.getComponent(CollisionEffectComponent::class.java)

        val collisionInteractionComponent = entity.getComponent(CollisionInteractionComponent::class.java)


        for (otherEntity in entities) {
            if (otherEntity === entity)
                continue

            val otherCollisionInteractionComponent: CollisionInteractionComponent? =
                otherEntity.getComponent(CollisionInteractionComponent::class.java)

            if (otherCollisionInteractionComponent == null || otherCollisionInteractionComponent.mHandler == null)
                continue

            if (effectComponent != null) {
                if (ShapeUtils.overlaps(effectComponent.mZoneEffect, otherCollisionInteractionComponent.mShape)) {
                    if (!otherCollisionInteractionComponent.mHandler!!.getCollisionEffect().contains(effectComponent, false)) {
                        otherCollisionInteractionComponent.mHandler!!.onCollisionEffectStart(effectComponent)
                    }
                } else {
                    if (otherCollisionInteractionComponent.mHandler!!.getCollisionEffect().contains(effectComponent, false)) {
                        otherCollisionInteractionComponent.mHandler!!.onCollisionEffectStop(effectComponent)
                    }
                }
            }
            if (collisionInteractionComponent != null) {
                if (ShapeUtils.overlaps(collisionInteractionComponent.mShape, otherCollisionInteractionComponent.mShape)) {
                    if (!otherCollisionInteractionComponent.mHandler!!.getCollisionInteraction().contains(collisionInteractionComponent, false)) {
                        otherCollisionInteractionComponent.mHandler!!.onCollisionInteractionStart(collisionInteractionComponent)
                    }
                } else {
                    if (otherCollisionInteractionComponent.mHandler!!.getCollisionInteraction().contains(collisionInteractionComponent, false)) {
                        otherCollisionInteractionComponent.mHandler!!.onCollisionInteractionStop(collisionInteractionComponent)
                    }
                }
            }

        }

    }
}
