package com.souki.game.adventure.box2d

import com.badlogic.gdx.math.Rectangle

/**
 * Created by gwalarn on 20/11/16.
 */

class RectangleShape : Shape<Rectangle>() {

    // Java callers reach the rectangle both ways — `((RectangleShape) s).getShape()` (ShapeUtils,
    // Interaction) and `((RectangleShape) s).setShape(new Rectangle(...))` — so getShape()/setShape()
    // stay explicit methods, exactly like the Java accessors.
    protected var mRect = Rectangle()

    override fun getShape(): Rectangle {
        return mRect
    }

    override fun setShape(aShape: Rectangle) {
        mRect = aShape
    }

    override fun getX(): Float {
        return mRect.x
    }

    override fun getY(): Float {
        return mRect.y
    }

    override fun setX(x: Float) {
        mRect.x = x
    }

    override fun setY(y: Float) {
        mRect.y = y
    }

    override fun getBounds(): Rectangle {
        return mRect
    }

    override fun getWidth(): Float {
        return mRect.width
    }

    override fun getHeight(): Float {
        return mRect.height
    }

    override fun clone(): Shape<*> {
        val clone = RectangleShape()
        clone.getShape().set(mRect)
        return clone
    }

    override fun getYAtX(x: Float): Float {
        if (x >= mRect.x && x <= (mRect.x + mRect.getWidth())) {
            return mRect.y
        }
        return -1f
    }

    init {
        mType = Type.RECT
        mRect = Rectangle()
    }
}
