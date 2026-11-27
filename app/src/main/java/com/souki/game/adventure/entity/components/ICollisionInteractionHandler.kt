package com.souki.game.adventure.entity.components

import com.badlogic.gdx.utils.Array

/**
 * Created by vincent on 26/07/2016.
 */

interface ICollisionInteractionHandler {
    // The parameters stay non-null: the only caller (CollisionInteractionSystem) always passes a
    // component it has already null-checked.
    fun onCollisionInteractionStart(aEntity: CollisionInteractionComponent): Boolean

    fun onCollisionInteractionStop(aEntity: CollisionInteractionComponent): Boolean

    fun getCollisionInteraction(): Array<CollisionInteractionComponent>

    fun onCollisionEffectStart(aEntity: CollisionEffectComponent): Boolean

    fun onCollisionEffectStop(aEntity: CollisionEffectComponent): Boolean

    fun getCollisionEffect(): Array<CollisionEffectComponent>
}
