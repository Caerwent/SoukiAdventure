package com.souki.game.adventure.entity.systems

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Engine
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.EntitySystem
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.souki.game.adventure.entity.components.PathComponent

/**
 * Created by vincent on 26/07/2016.
 */

class PathRenderSystem(private val mRenderer: ShapeRenderer) : EntitySystem() {
    private var entities: ImmutableArray<Entity>? = null

    private val pm: ComponentMapper<PathComponent> = ComponentMapper.getFor(PathComponent::class.java)

    init {
        priority = 2
    }

    override fun addedToEngine(engine: Engine) {
        entities = engine.getEntitiesFor(Family.all(PathComponent::class.java).get())
    }

    override fun update(deltaTime: Float) {
        val theEntities = entities
        if (theEntities == null || theEntities.size() <= 0)
            return
        var shouldEndBatch = false
        if (!mRenderer.isDrawing()) {
            mRenderer.begin()
            shouldEndBatch = true
        }

        for (i in 0 until theEntities.size()) {
            val entity = theEntities.get(i)
            val path = pm.get(entity)!!
            // PathComponent.mPath is nullable, and the `!!` is deliberate: a path component is
            // expected to carry a path, so a missing one is a bug meant to surface here.
            path.mPath!!.render(mRenderer)

        }

        if (shouldEndBatch) {
            mRenderer.end()
        }
    }


}
