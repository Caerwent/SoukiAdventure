package com.souki.game.adventure.entity.components

import com.badlogic.gdx.utils.Array

/**
 * Created by vincent on 26/07/2016.
 */

interface ICollisionObstacleHandler {
    // Parameters stay non-null: CollisionObstacleSystem always passes a component it has already
    // null-checked, and aIsPrediction is a plain Boolean.
    fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean

    fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean

    fun getCollisionObstacle(): Array<CollisionObstacleComponent>
}
