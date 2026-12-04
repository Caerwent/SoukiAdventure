package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Engine
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.EntitySystem
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.souki.game.adventure.entity.components.LightComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent

/**
 * Created by vincent on 07/07/2016.
 */

class MovementSystem : EntitySystem() {
    private var entities: ImmutableArray<Entity>? = null

    private val tm: ComponentMapper<TransformComponent> = ComponentMapper.getFor(TransformComponent::class.java)
    private val vm: ComponentMapper<VelocityComponent> = ComponentMapper.getFor(VelocityComponent::class.java)
    private val lm: ComponentMapper<LightComponent> = ComponentMapper.getFor(LightComponent::class.java)

    init {
        priority = 1
    }

    override fun addedToEngine(engine: Engine) {
        entities = engine.getEntitiesFor(Family.all(TransformComponent::class.java, VelocityComponent::class.java).get())
    }

    override fun update(deltaTime: Float) {
        val theEntities = entities
        if (theEntities == null)
            return
        for (i in 0 until theEntities.size()) {
            val entity = theEntities.get(i)
            // `?: continue` for the components the Family guarantees are present: the mapper cannot
            // answer null for an entity the family query returned, so the skip is unreachable and only
            // names what the Java dereferenced blind. `light` stays nullable because the Java
            // explicitly null-checked it.
            val transform = tm.get(entity) ?: continue
            val velocity = vm.get(entity) ?: continue
            val light = lm.get(entity)

            transform.position.x += velocity.x * deltaTime
            transform.position.y += velocity.y * deltaTime
            if (light != null) {
                light.position.x += velocity.x * deltaTime
                light.position.y += velocity.y * deltaTime
            }
        }
    }
}
