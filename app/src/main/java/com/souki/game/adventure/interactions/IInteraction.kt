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
// The accessors stay functions rather than properties: the Interaction subclasses write `mType`,
// `mPersistence` and the shapes as *fields* inherited from Interaction, and GameMap/InteractionPortal/
// InteractionChest call getId()/getX()/getType() as methods. Naming a Kotlin property after one of those
// accessors would put two members with the same JVM name on the implementer (rule 2 of this conversion).
// That reasoning outlived the Java: it is about property-vs-fun collisions on the Kotlin implementer, not
// about who calls it.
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
