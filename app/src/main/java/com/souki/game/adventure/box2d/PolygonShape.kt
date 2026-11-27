package com.souki.game.adventure.box2d

import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.Polygon
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2

/**
 * Created by gwalarn on 20/11/16.
 */

class PolygonShape : Shape<Polygon>() {

    protected var mPoly: Polygon

    init {
        mType = Type.POLYGON
        mPoly = Polygon(floatArrayOf(0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f))
    }

    override fun getShape(): Polygon {
        return mPoly
    }

    override fun setShape(aShape: Polygon) {
        mPoly = aShape
        val rect = getBounds()
    }

    override fun getX(): Float {
        return mPoly.x
    }

    override fun getY(): Float {
        return mPoly.y
    }

    override fun setX(x: Float) {
        mPoly.setPosition(x, mPoly.y)
    }

    override fun setY(y: Float) {
        mPoly.setPosition(mPoly.x, y)
    }

    override fun getWidth(): Float {
        return getBounds().width
    }

    override fun getHeight(): Float {
        return getBounds().height
    }

    override fun getBounds(): Rectangle {
        return mPoly.boundingRectangle
    }

    override fun clone(): Shape<*> {
        val clone = PolygonShape()
        clone.getShape().setVertices(mPoly.vertices)
        clone.getShape().setOrigin(mPoly.originX, mPoly.originY)
        clone.setX(getX())
        clone.setY(getY())
        return clone
    }

    override fun getYAtX(x: Float): Float {
        val bounds = mPoly.boundingRectangle
        if (x >= bounds.x && x <= (bounds.x + bounds.getWidth())) {

            val vertLineP1 = Vector2(x, bounds.getY())
            val vertLineP2 = Vector2(x, bounds.getHeight() + bounds.getY())

            val vertices = mPoly.getTransformedVertices()
            val n = vertices.size
            val intersection = Vector2(0f, 0f)
            var x1 = vertices[n - 2]
            var y1 = vertices[n - 1]
            var minY = java.lang.Float.MAX_VALUE
            for (i in 0 until n step 2) {
                val x2 = vertices[i]
                val y2 = vertices[i + 1]
                if (((x >= x1 && x <= x2) || (x >= x2 && x <= x1)) && Intersector.intersectLines(
                        vertLineP1.x, vertLineP1.y, vertLineP2.x, vertLineP2.y,
                        x1, y1, x2, y2,
                        intersection
                    )
                ) {
                    if (intersection.y < minY) minY = intersection.y
                }
                x1 = x2
                y1 = y2
            }
            return if (minY < java.lang.Float.MAX_VALUE) minY else -1f
        }
        return -1f
    }
}
