package com.souki.game.adventure.box2d

import com.badlogic.gdx.math.Rectangle

/**
 * Created by gwalarn on 20/11/16.
 */

abstract class Shape<T> {
    enum class Type {
        CIRCLE,
        RECT,
        POLYGON
    }

    // Subclasses assign it from their constructors; getType() reads it.
    protected var mType: Type? = null

    open fun getType(): Type? {
        return mType
    }

    abstract fun getShape(): T

    abstract fun setShape(aShape: T)

    abstract fun getX(): Float

    abstract fun getY(): Float

    abstract fun setX(x: Float)

    abstract fun setY(y: Float)

    abstract fun getWidth(): Float

    abstract fun getHeight(): Float

    abstract fun getBounds(): Rectangle

    // A function, not a property: callers do `clone()` and assign the result, and a `clone` property
    // would collide with java.lang.Object.clone() (which returns Object).
    abstract fun clone(): Shape<*>

    abstract fun getYAtX(x: Float): Float
}
