package com.souki.game.adventure.interactions.monsters

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.InteractionDef
import com.souki.game.adventure.interactions.InteractionHero
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.map.GameMap

// A ghost: it walks its path, passes through other monsters' bodies (it only bumps into real obstacles
// and into other monsters of *its own kinds*, so a group of ghosts does not clump or push each other)
// and, on touching the hero, reloads the map — the game's way of killing the player.
//
// interactionBorderSize = 0 makes its interaction area exactly its sprite rather than the padded
// default, so the player has to actually touch it.
class InteractionMonsterGhost1(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap?
) : InteractionMonster1(aDef, x, y, aMapping, aProperties, aMap) {

    init {
        type = IInteraction.Type.MONSTER
        interactionBorderSize = 0f
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        aEntity.mInteraction is InteractionHero

    override fun onStartCollisionInteraction(aEntity: CollisionInteractionComponent) {
        // The Java guarded on the handler being set; the component's handler is non-null since wave 10,
        // so the guard went and the map reload it wrapped runs directly.
        val map = map!!
        EventDispatcher.onMapReloadRequested(map.mapName, map.getFromMapId())
    }

    // Ghosts and slimes ignore each other; everything else in the MAPINTERACTION group is solid, which
    // is what lets a ghost be blocked by a crate but not by another ghost.
    override fun hasCollisionObstacle(aEntity: CollisionObstacleComponent): Boolean =
        (aEntity.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 ||
            (((aEntity.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0) &&
                aEntity.mHandler !is InteractionMonsterGhost1 &&
                aEntity.mHandler !is InteractionMonsterSlime)
}
