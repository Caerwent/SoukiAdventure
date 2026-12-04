package com.souki.game.adventure.map

import com.badlogic.gdx.graphics.g2d.Batch
import com.souki.game.adventure.box2d.Shape

/**
 * Created by vincent on 05/01/2017.
 */

// Wave 10 turned the Java accessors into properties. Until then these getters and setters were kept as
// functions because Java callers and a Kotlin property named after one of them cannot share a JVM name;
// with no Java left, the property is the only spelling and the clash it protected against is gone.
//
// shapeRendering is non-null: all three implementers (Interaction, ItemInteraction, InteractionPortal's
// MarkRendable) hand out a shape their constructor built, and the renderer dereferences it unguarded —
// the NPE the nullable type used to permit cannot happen any more.
interface IMapRendable {

    // A predicate, not a stored flag: every implementer computes it (from a template or a constant),
    // so it stays a function.
    fun isRendable(): Boolean

    var isRended: Boolean

    fun render(batch: Batch?)

    val shapeRendering: Shape<*>

    val zIndex: Int
}
