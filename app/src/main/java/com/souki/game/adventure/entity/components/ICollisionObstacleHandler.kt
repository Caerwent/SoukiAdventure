package com.souki.game.adventure.entity.components

import com.badlogic.gdx.utils.Array

/**
 * Created by vincent on 26/07/2016.
 */

interface ICollisionObstacleHandler {
    // Parameters stay non-null (CollisionObstacleSystem always passes a component it already
    // null-checked) and aIsPrediction is a plain Boolean, exactly as in Java.
    fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean

    fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean

    fun getCollisionObstacle(): Array<CollisionObstacleComponent>
}
