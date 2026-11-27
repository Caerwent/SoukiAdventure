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

    // protected mType in Java: the subclasses assign it from their constructors and getType() reads
    // it. As a Kotlin property it keeps the same getter name for the Java callers.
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

    // Stays a function: Java callers do `getShapeCollision().clone()` and assign the result, and a
    // property would collide with java.lang.Object.clone() (which returns Object).
    abstract fun clone(): Shape<*>

    abstract fun getYAtX(x: Float): Float
}
