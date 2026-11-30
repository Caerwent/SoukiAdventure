package com.souki.game.adventure.map

import com.badlogic.gdx.graphics.g2d.Batch
import com.souki.game.adventure.box2d.Shape

/**
 * Created by vincent on 05/01/2017.
 */

// Anything MapAndSpritesRenderer2 can depth-sort and draw: an Interaction, an ItemInteraction, and one
// anonymous implementation inside InteractionPortal. The Java implementers return the raw Shape type;
// overriding Shape<*> with a raw Shape is what javac accepts for these classes unchanged.
//
// Nullable because an Interaction can be constructed with no shape (InteractionNull, and any template
// whose state declares no collision shape), and MapAndSpritesRenderer2's callers dereference without a
// guard — the same NPE either way, so no call site changes.
interface IMapRendable {

    fun isRendable(): Boolean

    fun isRended(): Boolean

    fun setRended(aRended: Boolean)

    fun render(batch: Batch?)

    fun getShapeRendering(): Shape<*>?

    fun getZIndex(): Int
}
