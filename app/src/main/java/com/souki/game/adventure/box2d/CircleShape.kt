package com.souki.game.adventure.box2d

import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Rectangle

/**
 * Created by gwalarn on 20/11/16.
 */

class CircleShape : Shape<Circle>() {

    protected var mCircle: Circle
    protected var mBounds = Rectangle()

    init {
        mType = Type.CIRCLE
        mCircle = Circle()
    }

    // Java reaches the circle through getShape() (Interaction.updateCollision, ShapeUtils) and sets
    // the radius through setRadius(), so both stay plain methods.
    override fun getShape(): Circle {
        return mCircle
    }

    override fun setShape(aShape: Circle) {
        mCircle = aShape
    }

    override fun getX(): Float {
        return mBounds.x
    }

    override fun getY(): Float {
        return mBounds.y
    }

    fun setRadius(radius: Float) {
        mCircle.setRadius(radius)
        mBounds.setWidth(radius * 2)
        mBounds.setHeight(radius * 2)
    }

    override fun setX(x: Float) {
        mCircle.x = x + mCircle.radius
        mBounds.setPosition(x, getY())
    }

    override fun setY(y: Float) {
        mCircle.y = y + mCircle.radius

        mBounds.setPosition(getX(), y)
    }

    override fun getBounds(): Rectangle {

        return mBounds
    }

    override fun getWidth(): Float {
        return mBounds.getWidth()
    }

    override fun getHeight(): Float {
        return mBounds.getHeight()
    }

    override fun clone(): Shape<*> {
        val clone = CircleShape()
        clone.setRadius(mCircle.radius)
        clone.setX(getX())
        clone.setY(getY())
        return clone
    }

    override fun getYAtX(x: Float): Float {
        if (x >= mBounds.x && x <= (mBounds.x + mBounds.getWidth())) {
            val xCircle = mBounds.x + mCircle.radius - x
            return (getY() + Math.sqrt((mCircle.radius * mCircle.radius).toDouble() - (xCircle * xCircle).toDouble())).toFloat()
        }
        return -1f
    }
}
