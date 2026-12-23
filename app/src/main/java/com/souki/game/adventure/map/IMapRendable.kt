package com.souki.game.adventure.map

import com.badlogic.gdx.graphics.g2d.Batch
import com.souki.game.adventure.box2d.Shape

/**
 * Created by vincent on 05/01/2017.
 */

// The getters and setters are properties: the property is the only spelling callers use, and it
// generates the accessor names on the JVM side.
//
// shapeRendering is non-null: all three implementers (Interaction, ItemInteraction, InteractionPortal's
// MarkRendable) hand out a shape their constructor built, and the renderer dereferences it unguarded.
interface IMapRendable {

    // A predicate, not a stored flag: every implementer computes it (from a template or a constant),
    // so it stays a function.
    fun isRendable(): Boolean

    var isRended: Boolean

    fun render(batch: Batch?)

    val shapeRendering: Shape<*>

    val zIndex: Int
}
