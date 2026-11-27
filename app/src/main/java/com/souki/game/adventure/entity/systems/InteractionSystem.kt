package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Engine
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.EntitySystem
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.souki.game.adventure.entity.components.InteractionComponent

/**
 * Created by vincent on 20/07/2016.
 */

class InteractionSystem : EntitySystem() {
    private var entities: ImmutableArray<Entity>? = null

    private val pm: ComponentMapper<InteractionComponent> = ComponentMapper.getFor(InteractionComponent::class.java)

    init {
        priority = 1
    }

    override fun addedToEngine(engine: Engine) {
        entities = engine.getEntitiesFor(Family.all(InteractionComponent::class.java).get())
    }

    override fun update(deltaTime: Float) {
        val theEntities = entities
        if (theEntities == null)
            return
        for (i in 0 until theEntities.size()) {
            val entity = theEntities.get(i)
            val it = pm.get(entity)!!
            // InteractionComponent.interaction is nullable on the Kotlin side, but it is the only
            // reference the Java code dereferenced, so its null dereference must stay observable.
            it.interaction!!.update(deltaTime)

        }
    }
}
