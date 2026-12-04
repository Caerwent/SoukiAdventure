package com.souki.game.adventure.map

import com.badlogic.gdx.graphics.g2d.Batch
import com.souki.game.adventure.box2d.Shape

/**
 * Created by vincent on 05/01/2017.
 */

// Anything MapAndSpritesRenderer2 can depth-sort and draw: an Interaction, an ItemInteraction, and one
// anonymous implementation inside InteractionPortal.
//
// Wave 10 turned the Java accessors into properties. Until then these getters and setters were kept as
// functions because Java callers and a Kotlin property named after one of them cannot share a JVM name;
// with no Java left, the property is the only spelling and the clash it protected against is gone.
//
// Nullable because an Interaction can be constructed with no shape (InteractionNull, and any template
// whose state declares no collision shape), and MapAndSpritesRenderer2's callers dereference without a
// guard — the same NPE either way, so no call site changes.
interface IMapRendable {

    // A predicate, not a stored flag: every implementer computes it (from a template or a constant),
    // so it stays a function.
    fun isRendable(): Boolean

    var isRended: Boolean

    fun render(batch: Batch?)

    val shapeRendering: Shape<*>?

    val zIndex: Int
}
