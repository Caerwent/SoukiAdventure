package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.map.GameMap

// A slime: chases the hero like its parent, but slimes and ghosts do not block one another, and it
// always resumes walking as soon as it stops touching something — unless a freeze is still applied.
class InteractionMonsterSlime(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionFollowPlayer(aDef, x, y, aMapping, aProperties, aMap) {

    init {
        mType = IInteraction.Type.MONSTER
    }

    override fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        super.hasCollisionObstacle(aEntity) &&
            aEntity.mData != null &&
            aEntity.mData !is InteractionMonsterSlime &&
            aEntity.mData !is InteractionMonsterGhost1

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        val ret = super.onCollisionObstacleStart(aEntity, aIsPrediction)
        if (ret) {
            // no collision with other monster slime
            if (aEntity.mData != null && aEntity.mHandler is InteractionMonsterSlime) {
                setMovable(true)
                return true
            }
        }
        return ret
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean {
        val ret = super.onCollisionObstacleStop(aEntity)
        if (ret) {
            val effectAction = mEffectAction
            if (effectAction == null || effectAction.id != Effect.Type.FREEZE) {
                setMovable(true)
            }
        }

        return ret
    }
}
