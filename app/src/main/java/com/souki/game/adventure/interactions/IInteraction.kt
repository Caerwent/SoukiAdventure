package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.Camera
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.map.IMapRendable

/**
 * Created by vincent on 08/02/2017.
 */

// What a map object that the player can meet exposes: an id, a position, a kind, and the shapes the
// collision systems move around. Implemented by Interaction, which every concrete interaction extends.
//
// Wave 10 turned the accessors into properties. The getId()/getX()/setCamera() functions were kept
// while Java callers existed and while a property named after one of them would have put two members
// with the same JVM name on the Kotlin implementer; both reasons died with the last .java file, and
// Interaction now backs each of these with a plain property of the same name.
//
// shapeInteraction is non-null since wave 10: Interaction builds all its shapes in the constructor
// (see the note there), and the collision systems move them around without guards.
interface IInteraction : IMapRendable {

    enum class Persistence {
        NONE,
        SESSION,
        GAME
    }

    enum class Type {
        NULL,
        HERO,
        CHEST,
        NPC,
        PORTAL,
        MONSTER,
        ACTIVATOR,
        OBSTACLE,
        CHALLENGE
    }

    val id: String?

    val x: Float

    val y: Float

    val type: Type?

    val isClickable: Boolean

    val isMovable: Boolean

    var camera: Camera?

    val persistence: Persistence?

    val shapeInteraction: Shape<*>

    fun destroy()

    fun update(dt: Float)

    fun startToInteract()
}
