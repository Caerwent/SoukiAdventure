package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.systems.IteratingSystem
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
        // getEntities() is the Java field of the Ashley superclass, a platform type: the !! it needed
        // was only Kotlin's nullness asking. Ashley fills it in addedToEngine, before any processEntity.
        val sweptEntities = entities

        val effectComponent = entity.getComponent(CollisionEffectComponent::class.java)

        val collisionInteractionComponent = entity.getComponent(CollisionInteractionComponent::class.java)


        for (otherEntity in sweptEntities) {
            if (otherEntity === entity)
                continue

            val otherCollisionInteractionComponent: CollisionInteractionComponent =
                otherEntity.getComponent(CollisionInteractionComponent::class.java) ?: continue
            // mHandler is non-null on the component since wave 10, so the Java's handler test is gone.
            val otherHandler = otherCollisionInteractionComponent.mHandler
            val otherShape = otherCollisionInteractionComponent.mShape

            if (effectComponent != null) {
                if (ShapeUtils.overlaps(effectComponent.mZoneEffect, otherShape)) {
                    if (!otherHandler.getCollisionEffect().contains(effectComponent, false)) {
                        otherHandler.onCollisionEffectStart(effectComponent)
                    }
                } else {
                    if (otherHandler.getCollisionEffect().contains(effectComponent, false)) {
                        otherHandler.onCollisionEffectStop(effectComponent)
                    }
                }
            }
            if (collisionInteractionComponent != null) {
                if (ShapeUtils.overlaps(collisionInteractionComponent.mShape, otherShape)) {
                    if (!otherHandler.getCollisionInteraction().contains(collisionInteractionComponent, false)) {
                        otherHandler.onCollisionInteractionStart(collisionInteractionComponent)
                    }
                } else {
                    if (otherHandler.getCollisionInteraction().contains(collisionInteractionComponent, false)) {
                        otherHandler.onCollisionInteractionStop(collisionInteractionComponent)
                    }
                }
            }

        }

    }
}
