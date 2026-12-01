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
// The accessors stay functions rather than properties: GameMap, InteractionPortal and InteractionChest
// call getId()/getX()/getType() as methods, and a Kotlin property named after one of them on the
// implementer would put two members with the same JVM name on that class. That reasoning is about
// property-vs-fun collisions on the Kotlin implementer, not about who calls it, so it outlived the Java.
// It is also why Interaction keeps `mId`, `mType` and `mPersistence` under their Java names, and why
// `isMovable()` below stays the only spelling of that member: a property of that name would be a
// JVM-name clash and could not be reached by its bare name anyway.
//
// getShapeInteraction() is Shape<*>?: a template whose state declares no collision shape leaves it
// null, and the callers dereference without a guard — same NPE either way, so no call site changes.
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

    fun setCamera(aCamera: Camera?)

    fun getId(): String?

    fun getX(): Float

    fun getY(): Float

    fun getType(): Type?

    fun isClickable(): Boolean

    fun isMovable(): Boolean

    fun getPersistence(): Persistence?

    fun destroy()

    fun update(dt: Float)

    fun getShapeInteraction(): Shape<*>?

    fun startToInteract()
}
