package com.souki.game.adventure.box2d

import com.badlogic.ashley.core.Entity
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Intersector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Polygon
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.souki.game.adventure.entity.components.CollisionObstacleComponent

/**
 * Created by gwalarn on 20/11/16.
 */

object ShapeUtils {
    /**
     * Get projected point of P on line v1,v2. Faster version. (http://www.sunshine2k.de/coding/java/PointOnLine/PointOnLine.html)
     *
     * @return projected point p.
     */
    @JvmStatic
    fun getProjectedPointOnLineFast(vx1: Float, vy1: Float, vx2: Float, vy2: Float, px: Float, py: Float): Vector2 {
        // get dot product of e1, e2
        val e1 = Vector2(vx2 - vx1, vy2 - vy1)
        val e2 = Vector2(px - vx1, py - vy1)
        val valDp = (e1.x * e2.x + e1.y * e2.y).toDouble()
        // get squared length of e1
        val len2 = (e1.x * e1.x + e1.y * e1.y).toDouble()
        val p = Vector2((vx1 + (valDp * e1.x) / len2).toFloat(),
            (vy1 + (valDp * e1.y) / len2).toFloat())
        return p
    }

    /**
     * Check if p', the projected point of P onto line v1,v2 is on the line segment.(http://www.sunshine2k.de/coding/java/PointOnLine/PointOnLine.html)
     *
     * @return -1 if p' before v1
     * 0 if p' is v1
     * 1 if p' is between v1 and v2
     * 2 if p' is v2
     * 3 if p' is after v2
     */
    @JvmStatic
    fun isProjectedPointOnLineSegment(vx1: Float, vy1: Float, vx2: Float, vy2: Float, px: Float, py: Float): Int {
        //e1 = (v1, v2) and e2 = (p, v1)
        //If p' matches with v1 (this means both have the same location), then
        //DP(e1, e2) = 0. e1 is then perpendicular to e2.
        //On the other side, if p' matches with v2 (thus p' is the same as v2), then
        //DP(e1, e2) = DP(e1, e1) = e1.x^2 + e1.y^2.
        //If p' lies somewhere between v1 and v2, then for the dot-product of e1 and e2 applies:
        //0 <= DP(e1,e2) <= e1.x^2 + e1.y^2.

        val e1 = Vector2(vx1 - vx2, vy1 - vy2)
        val e2 = Vector2(px - vx1, py - vy1)
        val recArea = dotProduct(e1, e1)
        val `val` = dotProduct(e1, e2)
        if (`val` < 0)
            return -1
        else if (`val` == 0.0)
            return 0
        else if (`val` > 0 && `val` < recArea)
            return 1
        else if (`val` == recArea)
            return 2
        else
            return 3
    }

    @JvmStatic
    fun dotProduct(e1: Vector2, e2: Vector2): Double {
        return (e1.x * e2.x + e1.y * e2.y).toDouble()
    }

    @JvmStatic
    fun getNextVertice(vertices: FloatArray, currIdx: Int, nextVertices: FloatArray): Int {
        val idx1: Int
        val idx2: Int
        val idx3: Int
        val idx4: Int
        var currIdx = currIdx
        currIdx += 2

        idx1 = currIdx
        idx2 = currIdx + 1
        if (currIdx >= vertices.size - 2) {
            idx3 = 0
            idx4 = 1
        } else {
            idx3 = currIdx + 2
            idx4 = currIdx + 3
        }
        nextVertices[0] = vertices[idx1]
        nextVertices[1] = vertices[idx2]
        nextVertices[2] = vertices[idx3]
        nextVertices[3] = vertices[idx4]
        return currIdx
    }

    @JvmStatic
    fun getPreviousVertice(vertices: FloatArray, currIdx: Int, nextVertices: FloatArray): Int {
        val idx1: Int
        val idx2: Int
        val idx3: Int
        val idx4: Int
        var currIdx = currIdx
        idx3 = currIdx
        idx4 = currIdx + 1
        if (currIdx < 2) {
            idx1 = vertices.size - 2
            idx2 = vertices.size - 1
        } else {
            idx1 = currIdx - 2
            idx2 = currIdx - 1

        }

        currIdx = idx1

        nextVertices[0] = vertices[idx1]
        nextVertices[1] = vertices[idx2]
        nextVertices[2] = vertices[idx3]
        nextVertices[3] = vertices[idx4]
        return currIdx
    }

    @JvmStatic
    fun overlaps(polygon: Polygon, circle: Circle): Boolean {
        val vertices = polygon.getTransformedVertices()
        val center = Vector2(circle.x, circle.y)
        val squareRadius = circle.radius * circle.radius
        var ovelaps = false


        if (Intersector.isPointInPolygon(vertices, 0, vertices.size, center.x, center.y)) {
            ovelaps = true
        } else {
            for (i in 0 until vertices.size step 2) {
                if (i == 0) {
                    if (Intersector.intersectSegmentCircle(Vector2(vertices[vertices.size - 2], vertices[vertices.size - 1]), Vector2(vertices[i], vertices[i + 1]), center, squareRadius)) {
                        ovelaps = true
                    }
                } else {
                    if (Intersector.intersectSegmentCircle(Vector2(vertices[i - 2], vertices[i - 1]), Vector2(vertices[i], vertices[i + 1]), center, squareRadius)) {
                        ovelaps = true
                    }
                }
            }
        }
        return ovelaps
    }

    @JvmStatic
    fun overlaps(polygon: Polygon, rect: Rectangle): Boolean {
        val rectPolygon = Polygon(floatArrayOf(0f, 0f, rect.getWidth(), 0f, rect.getWidth(), rect.getHeight(), 0f, rect.getHeight()))
        rectPolygon.setPosition(rect.x, rect.y)
        var ovelaps = false

        if (intersectPolygons(polygon, rectPolygon)) {
            ovelaps = true
        }
        return ovelaps
    }

    @JvmStatic
    fun logShape(aShape: Shape<*>?): String {
        if (aShape == null)
            return "null"
        var logStr = ""
        if (aShape.getType() == Shape.Type.POLYGON) {
            val vertices = (aShape as PolygonShape).getShape().getTransformedVertices()
            logStr = "["
            for (i in 0..vertices.size - 2 step 2) {
                logStr += "(" + vertices[i] + "," + vertices[i + 1] + ") "
            }
            logStr += "]"
        } else if (aShape.getType() == Shape.Type.CIRCLE) {
            logStr = "(X=" + (aShape as CircleShape).getX() + ", Y=" + (aShape as CircleShape).getY() + ", R=" + (aShape as CircleShape).getShape().radius + ")"
        } else if (aShape.getType() == Shape.Type.RECT) {
            val rect = aShape.getBounds()
            logStr = "(" + rect.x + ", " + rect.y + ") (" + (rect.x + rect.getWidth()) + ", " + rect.y + ") (" + (rect.x + rect.getWidth()) + ", " + (rect.y + rect.getHeight()) + ") (" + rect.x + ", " + (rect.y + rect.getHeight()) + ")"
        }
        return logStr
    }

    /**
     * Returns true if the specified point is in the polygon.
     *
     * @param offset Starting polygon index.
     * @param count  Number of array indices to use after offset.
     */
    @JvmStatic
    fun isPointInPolygon(polygon: FloatArray, offset: Int, count: Int, x: Float, y: Float): Boolean {
        var oddNodes = false
        var j = offset + count - 2
        val n = j
        var i = offset
        while (i <= n) {
            val yi = polygon[i + 1]
            val yj = polygon[j + 1]
            if ((yi < y && yj > y) || (yj < y && yi > y)) {
                val xi = polygon[i]
                if (xi + (y - yi) / (yj - yi) * (polygon[j] - xi) < x) oddNodes = !oddNodes
            }
            j = i
            i += 2
        }
        return oddNodes
    }

    /**
     * Intersects the two closed polygons and returns the polygon resulting from the intersection.
     * Follows the Sutherland-Hodgman algorithm.
     *
     * @param p1 The polygon that is being clipped
     * @param p2 The clip polygon
     * @return Whether the two polygons intersect.
     */
    @JvmStatic
    fun intersectPolygons(p1: Polygon, p2: Polygon): Boolean {
        //Convert polygons into more practical format
        val vertices1: FloatArray
        val vertices2: FloatArray
        vertices1 = p1.getTransformedVertices()
        vertices2 = p2.getTransformedVertices()

        val pt1 = Vector2()
        val pt2 = Vector2()
        for (i in 0 until vertices1.size step 2) {
            if (i + 3 >= vertices1.size) {
                pt1.set(vertices1[i], vertices1[i + 1])
                pt2.set(vertices1[0], vertices1[1])
            } else {
                pt1.set(vertices1[i], vertices1[i + 1])
                pt2.set(vertices1[i + 2], vertices1[i + 3])
            }

            if (Intersector.intersectSegmentPolygon(pt1, pt2, p2)) {
                return true
            }
        }
        for (i in 0 until vertices2.size step 2) {
            if (i + 3 >= vertices2.size) {
                pt1.set(vertices2[i], vertices2[i + 1])
                pt2.set(vertices2[0], vertices2[1])
            } else {
                pt1.set(vertices2[i], vertices2[i + 1])
                pt2.set(vertices2[i + 2], vertices2[i + 3])
            }

            if (Intersector.intersectSegmentPolygon(pt1, pt2, p1)) {
                return true
            }
        }
        for (i in 0 until vertices1.size step 2) {
            if (isPointInPolygon(vertices2, 0, vertices2.size, vertices1[i], vertices1[i + 1])) {
                return true
            }
        }
        for (i in 0 until vertices2.size step 2) {
            if (isPointInPolygon(vertices1, 0, vertices1.size, vertices2[i], vertices2[i + 1])) {
                return true
            }
        }

        return false

    }

    @JvmStatic
    fun segmentIntersectShape(p1: Vector2, p2: Vector2, aShape: Shape<*>): Boolean {
        if (aShape.getType() == Shape.Type.POLYGON) {
            val poly = (aShape as PolygonShape).getShape()
            val vertices = poly.getTransformedVertices()
            return isPointInPolygon(vertices, 0, vertices.size, p1.x, p1.y) ||
                isPointInPolygon(vertices, 0, vertices.size, p2.x, p2.y) ||
                Intersector.intersectSegmentPolygon(p1, p2, (aShape as PolygonShape).getShape())
        } else if (aShape.getType() == Shape.Type.CIRCLE) {
            val circle = (aShape as CircleShape).getShape()
            val center = Vector2(circle.x, circle.y)
            return Intersector.intersectSegmentCircle(p1, p2, center, circle.radius)
        } else if (aShape.getType() == Shape.Type.RECT) {
            val rect = (aShape as RectangleShape).getShape()
            val rectPolygon = Polygon(floatArrayOf(0f, 0f, rect.getWidth(), 0f, rect.getWidth(), rect.getHeight(), 0f, rect.getHeight()))
            rectPolygon.setPosition(rect.x, rect.y)
            return Intersector.intersectSegmentPolygon(p1, p2, rectPolygon)

        }

        return false
    }

    @JvmStatic
    fun isBoundsOverlap(aShape: Shape<*>, aOtherShape: Shape<*>, addExtraBounds: Float): Boolean {
        val bounds = aShape.getBounds()
        val otherBounds = aOtherShape.getBounds()
        if (Intersector.overlaps(bounds, otherBounds) ||
            Intersector.overlaps(otherBounds, bounds)
        ) {
            return true
        }
        if (addExtraBounds > 0) {
            val expBounds = Rectangle(bounds)
            expBounds.merge(expBounds.x - addExtraBounds, expBounds.y - addExtraBounds)
            expBounds.merge(expBounds.x + expBounds.width + addExtraBounds, expBounds.y + expBounds.height + addExtraBounds)
            val expOtherBounds = Rectangle(otherBounds)
            expOtherBounds.merge(expOtherBounds.x - addExtraBounds, expOtherBounds.y - addExtraBounds)
            expOtherBounds.merge(expOtherBounds.x + expOtherBounds.width + addExtraBounds, expOtherBounds.y + expOtherBounds.height + addExtraBounds)

            if (Intersector.overlaps(expBounds, expOtherBounds) ||
                Intersector.overlaps(expOtherBounds, expBounds)
            ) {
                return true
            }
        }

        return false
    }

    // Nullable parameters: the Java callers pass CollisionXxxComponent.mShape, which is nullable on
    // the Kotlin side. They dereferenced it without checking, exactly as the Java code did.
    @JvmStatic
    fun overlaps(aShape: Shape<*>?, aOtherShape: Shape<*>?): Boolean {
        val shapeType = aShape?.getType()
        val otherShapeType = aOtherShape?.getType()

        if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.POLYGON) {
            if (intersectPolygons((aShape as PolygonShape).getShape(), (aOtherShape as PolygonShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.CIRCLE) {
            if (overlaps((aShape as PolygonShape).getShape(), (aOtherShape as CircleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.RECT) {
            if (overlaps((aShape as PolygonShape).getShape(), (aOtherShape as RectangleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.POLYGON) {
            if (overlaps((aOtherShape as PolygonShape).getShape(), (aShape as CircleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.CIRCLE) {
            if (Intersector.overlaps((aShape as CircleShape).getShape(), (aOtherShape as CircleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.RECT) {
            if (Intersector.overlaps((aShape as CircleShape).getShape(), (aOtherShape as RectangleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.POLYGON) {
            if (overlaps((aOtherShape as PolygonShape).getShape(), (aShape as RectangleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.CIRCLE) {
            if (Intersector.overlaps((aOtherShape as CircleShape).getShape(), (aShape as RectangleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.RECT) {
            if (Intersector.overlaps((aShape as RectangleShape).getShape(), (aOtherShape as RectangleShape).getShape()) ||
                Intersector.overlaps((aOtherShape as RectangleShape).getShape(), (aShape as RectangleShape).getShape())
            ) {
                return true
            }
        }
        return false
    }

    @JvmStatic
    fun overlaps(aShape: Shape<*>?, aOtherShape: Shape<*>?, aTranslation: Vector2): Boolean {
        val shapeType = aShape?.getType()
        val otherShapeType = aOtherShape?.getType()

        if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.POLYGON) {
            if (intersectPolygons((aShape as PolygonShape).getShape(), (aOtherShape as PolygonShape).getShape())) {
                return true
            } else {
                val poly = (aShape as PolygonShape).getShape()
                val vertices = poly.getTransformedVertices()
                val p1 = Vector2()
                val p2 = Vector2()
                for (i in 0 until vertices.size - 2 step 2) {
                    p1.set(vertices[i], vertices[i + 1])
                    p2.set(vertices[i] + aTranslation.x, vertices[i + 1] + aTranslation.y)
                }
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
            return false
        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.CIRCLE) {
            if (overlaps((aShape as PolygonShape).getShape(), (aOtherShape as CircleShape).getShape())) {
                return true
            } else {
                val poly = (aShape as PolygonShape).getShape()
                val vertices = poly.getTransformedVertices()
                val p1 = Vector2()
                val p2 = Vector2()
                for (i in 0 until vertices.size - 2 step 2) {
                    p1.set(vertices[i], vertices[i + 1])
                    p2.set(vertices[i] + aTranslation.x, vertices[i + 1] + aTranslation.y)
                }
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.RECT) {
            if (overlaps((aShape as PolygonShape).getShape(), (aOtherShape as RectangleShape).getShape())) {
                return true
            } else {
                val poly = (aShape as PolygonShape).getShape()
                val vertices = poly.getTransformedVertices()
                val p1 = Vector2()
                val p2 = Vector2()
                for (i in 0 until vertices.size - 2 step 2) {
                    p1.set(vertices[i], vertices[i + 1])
                    p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                }
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
            return false
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.POLYGON) {
            if (overlaps((aOtherShape as PolygonShape).getShape(), (aShape as CircleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.CIRCLE) {
            if (Intersector.overlaps((aShape as CircleShape).getShape(), (aOtherShape as CircleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.RECT) {
            if (Intersector.overlaps((aShape as CircleShape).getShape(), (aOtherShape as RectangleShape).getShape())) {
                return true
            }
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.POLYGON) {
            if (overlaps((aOtherShape as PolygonShape).getShape(), (aShape as RectangleShape).getShape())) {
                return true
            } else {
                val rect = (aShape as RectangleShape).getShape()
                val p1 = Vector2()
                val p2 = Vector2()

                p1.set(rect.getX(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
            return false
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.CIRCLE) {
            if (Intersector.overlaps((aOtherShape as CircleShape).getShape(), (aShape as RectangleShape).getShape())) {
                return true
            } else {
                val rect = (aShape as RectangleShape).getShape()
                val p1 = Vector2()
                val p2 = Vector2()

                p1.set(rect.getX(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
            return false
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.RECT) {
            if (Intersector.overlaps((aShape as RectangleShape).getShape(), (aOtherShape as RectangleShape).getShape())) {
                return true
            } else {
                val rect = (aShape as RectangleShape).getShape()
                val p1 = Vector2()
                val p2 = Vector2()

                p1.set(rect.getX(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY() + rect.getHeight())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
                p1.set(rect.getX() + rect.getWidth(), rect.getY())
                p2.set(p1.x + aTranslation.x, p1.y + aTranslation.y)
                if (segmentIntersectShape(p1, p2, aOtherShape)) {
                    return true
                }
            }
            return false
        }
        return false
    }

    @JvmStatic
    fun circleToPolygon(x: Float, y: Float, radius: Float, segments: Int): FloatArray {
        if (segments <= 0) throw IllegalArgumentException("segments must be > 0.")
        val angle = 2 * MathUtils.PI / segments
        val cos = MathUtils.cos(angle)
        val sin = MathUtils.sin(angle)
        var cx = radius
        var cy = 0f
        val result = FloatArray(segments * 2)

        var i = 0
        while (i < segments * 2) {
            result[i] = x + cx
            result[i + 1] = y + cy
            val temp = cx
            cx = cos * cx - sin * cy
            cy = sin * temp + cos * cy
            i += 2
        }
        return result
    }

    @JvmStatic
    fun overlaps(aShape: Shape<*>?, aOtherShape: Shape<*>?, mvt: Intersector.MinimumTranslationVector): Boolean {
        val shapeType = aShape?.getType()
        val otherShapeType = aOtherShape?.getType()

        if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.POLYGON) {
            return Intersector.overlapConvexPolygons((aShape as PolygonShape).getShape(), (aOtherShape as PolygonShape).getShape(),
                mvt)

        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.CIRCLE) {
            val shape = (aOtherShape as CircleShape)
            val circlePoly = circleToPolygon(shape.getX(), shape.getY(), shape.getShape().radius, 16)
            return Intersector.overlapConvexPolygons((aShape as PolygonShape).getShape().getTransformedVertices(), circlePoly,
                mvt)
        } else if (shapeType == Shape.Type.POLYGON && otherShapeType == Shape.Type.RECT) {
            val shape = (aOtherShape as RectangleShape)

            val polygon = Polygon(floatArrayOf(0f, 0f, shape.getShape().getWidth(), 0f, shape.getShape().getWidth(), shape.getShape().getHeight(), 0f, shape.getShape().getHeight()))
            polygon.setPosition(shape.getX(), shape.getY())
            return Intersector.overlapConvexPolygons((aShape as PolygonShape).getShape(), polygon,
                mvt)
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.POLYGON) {
            val shape = (aShape as CircleShape)
            val circlePoly = circleToPolygon(shape.getX(), shape.getY(), shape.getShape().radius, 16)
            return Intersector.overlapConvexPolygons(circlePoly, (aOtherShape as PolygonShape).getShape().getTransformedVertices(),
                mvt)
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.CIRCLE) {
            val shape = (aShape as CircleShape)
            val circlePoly = circleToPolygon(shape.getX(), shape.getY(), shape.getShape().radius, 16)
            val othershape = (aOtherShape as CircleShape)
            val otherCirclePoly = circleToPolygon(othershape.getX(), othershape.getY(), othershape.getShape().radius, 16)
            return Intersector.overlapConvexPolygons(circlePoly, otherCirclePoly,
                mvt)
        } else if (shapeType == Shape.Type.CIRCLE && otherShapeType == Shape.Type.RECT) {
            val shape = (aShape as CircleShape)
            val circlePoly = circleToPolygon(shape.getX(), shape.getY(), shape.getShape().radius, 16)
            val otherShape = (aOtherShape as RectangleShape)
            val polygon = Polygon(floatArrayOf(0f, 0f, otherShape.getShape().getWidth(), 0f, otherShape.getShape().getWidth(), otherShape.getShape().getHeight(), 0f, otherShape.getShape().getHeight()))
            polygon.setPosition(otherShape.getX(), otherShape.getY())
            return Intersector.overlapConvexPolygons(circlePoly, polygon.getTransformedVertices(),
                mvt)
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.POLYGON) {
            val shape = (aShape as RectangleShape)
            val polygon = Polygon(floatArrayOf(0f, 0f, shape.getShape().getWidth(), 0f, shape.getShape().getWidth(), shape.getShape().getHeight(), 0f, shape.getShape().getHeight()))
            polygon.setPosition(shape.getX(), shape.getY())
            return Intersector.overlapConvexPolygons(polygon.getTransformedVertices(), (aOtherShape as PolygonShape).getShape().getTransformedVertices(),
                mvt)
        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.CIRCLE) {
            val shape = (aShape as RectangleShape)
            val polygon = Polygon(floatArrayOf(0f, 0f, shape.getShape().getWidth(), 0f, shape.getShape().getWidth(), shape.getShape().getHeight(), 0f, shape.getShape().getHeight()))
            polygon.setPosition(shape.getX(), shape.getY())
            val othershape = (aOtherShape as CircleShape)
            val otherCirclePoly = circleToPolygon(othershape.getX(), othershape.getY(), othershape.getShape().radius, 16)
            return Intersector.overlapConvexPolygons(polygon.getTransformedVertices(), otherCirclePoly,
                mvt)

        } else if (shapeType == Shape.Type.RECT && otherShapeType == Shape.Type.RECT) {
            val shape = (aShape as RectangleShape)
            val polygon = Polygon(floatArrayOf(0f, 0f, shape.getShape().getWidth(), 0f, shape.getShape().getWidth(), shape.getShape().getHeight(), 0f, shape.getShape().getHeight()))
            polygon.setPosition(shape.getX(), shape.getY())
            val othershape = (aOtherShape as RectangleShape)
            val otherpolygon = Polygon(floatArrayOf(0f, 0f, othershape.getShape().getWidth(), 0f, othershape.getShape().getWidth(), othershape.getShape().getHeight(), 0f, othershape.getShape().getHeight()))
            otherpolygon.setPosition(othershape.getX(), othershape.getY())
            return Intersector.overlapConvexPolygons(polygon.getTransformedVertices(), otherpolygon.getTransformedVertices(),
                mvt)
        }
        return false
    }

    /********************************************/

    // calculate the projection range of a polygon along an axis
    fun getInterval(axVertices: FloatArray, xAxis: Vector2, min: MutableFloat, max: MutableFloat) {
        val vertice = Vector2()
        vertice.set(axVertices[0], axVertices[1])
        min.value = (vertice.dot(xAxis))
        max.value = min.value

        for (i in 1 until axVertices.size - 2) {
            vertice.set(axVertices[i], axVertices[i + 1])
            val d = (vertice.dot(xAxis))
            if (d < min.value) min.value = d
            else if (d > max.value) max.value = d
        }
    }

    fun intervalIntersect(verticesA: FloatArray,
                          verticesB: FloatArray,
                          xAxis: Vector2,
                          xOffset: Vector2, xVel: Vector2,
                          taxis: MutableFloat, tmax: Float): Boolean {
        val min0 = MutableFloat(0f)
        val max0 = MutableFloat(0f)
        val min1 = MutableFloat(0f)
        val max1 = MutableFloat(0f)
        getInterval(verticesA, xAxis, min0, max0)
        getInterval(verticesB, xAxis, min1, max1)

        val h = xOffset.dot(xAxis)
        min0.value += h
        max0.value += h

        var d0 = min0.value - max1.value // if overlapped, do < 0
        var d1 = min1.value - max0.value // if overlapped, d1 > 0

        // separated, test dynamic intervals
        if (d0 > 0.0f || d1 > 0.0f) {
            val v = xVel.dot(xAxis)

            // small velocity, so only the overlap test will be relevant.
            if (Math.abs(v) < 0.0000001f)
                return false

            var t0 = -d0 / v // time of impact to d0 reaches 0
            var t1 = d1 / v // time of impact to d0 reaches 1

            if (t0 > t1) {
                val temp = t0
                t0 = t1
                t1 = temp
            }
            taxis.value = if (t0 > 0.0f) t0 else t1

            if (taxis.value < 0.0f || taxis.value > tmax)
                return false

            return true
        } else {
            // overlap. get the interval, as a the smallest of |d0| and |d1|
            // return negative number to mark it as an overlap
            taxis.value = if (d0 > d1) d0 else d1
            return true
        }
    }

    @JvmStatic
    fun poygoneCollide(shapeA: Shape<*>,
                       shapeB: Shape<*>,
                       xVel: Vector2,
                       N: Vector2, t: MutableFloat): Boolean {
        var verticesA: FloatArray? = null
        var verticesB: FloatArray? = null

        if (shapeA.getType() == Shape.Type.RECT) {
            val rect = (shapeA as RectangleShape).getShape()
            val rectPolygon = Polygon(floatArrayOf(0f, 0f, rect.getWidth(), 0f, rect.getWidth(), rect.getHeight(), 0f, rect.getHeight()))
            rectPolygon.setPosition(rect.x, rect.y)
            verticesA = rectPolygon.getTransformedVertices()
        } else if (shapeA.getType() == Shape.Type.POLYGON) {
            verticesA = (shapeA as PolygonShape).getShape().getTransformedVertices()
        }
        if (shapeB.getType() == Shape.Type.RECT) {
            val rect = (shapeB as RectangleShape).getShape()
            val rectPolygon = Polygon(floatArrayOf(0f, 0f, rect.getWidth(), 0f, rect.getWidth(), rect.getHeight(), 0f, rect.getHeight()))
            rectPolygon.setPosition(rect.x, rect.y)
            verticesB = rectPolygon.getTransformedVertices()
        } else if (shapeB.getType() == Shape.Type.POLYGON) {
            verticesB = (shapeB as PolygonShape).getShape().getTransformedVertices()
        }

        val xOffset = Vector2()
        xOffset.set(shapeA.getX() - shapeB.getX(), shapeA.getY() - shapeB.getY())

        return poygoneCollide(verticesA, verticesB, xOffset, xVel, N, t)


    }

    fun poygoneCollide(verticesA: FloatArray?,
                       verticesB: FloatArray?,
                       xOffset: Vector2, xVel: Vector2,
                       N: Vector2, t: MutableFloat): Boolean {
        if (verticesA == null || verticesB == null) return false

        // All the separation axes
        var nbAxis = verticesA.size / 2 + verticesB.size / 2
        val fVel2 = xVel.len2()

        if (fVel2 > 0.00001f) {
            nbAxis++
        }
        val xAxis = arrayOfNulls<Vector2>(nbAxis)
        val taxis = Array(nbAxis) { MutableFloat(0f) }
        for (i in 0 until taxis.size) {
            taxis[i] = MutableFloat(0f)
        }
        var iNumAxes = 0

        xAxis[iNumAxes] = Vector2(-xVel.y, xVel.x)

        if (fVel2 > 0.00001f) {

            if (!intervalIntersect(verticesA,
                    verticesB,
                    xAxis[iNumAxes]!!,
                    xOffset, xVel,
                    taxis[iNumAxes], t.value)
            ) {
                return false
            }
            iNumAxes++
        }

        // test separation axes of A
        // E0/E1 are the Java locals, kept as-is: E1 aliases verticei, so `E1.sub(E0)` mutates the
        // shared verticei accumulator — that in-place mutation feeds the next iteration and must stay.
        var E0: Vector2? = null
        var E1: Vector2? = null
        var E: Vector2? = null
        val verticej = Vector2()
        val verticei = Vector2()
        var j = verticesA.size - 2
        var i = 0
        while (i < verticesA.size - 2) {
            verticej.set(verticesA[j], verticesA[j + 1])
            verticei.set(verticesA[i], verticesA[i + 1])
            E0 = verticej
            E1 = verticei
            E = E1!!.sub(E0)
            xAxis[iNumAxes] = Vector2(-E!!.y, E!!.x)

            if (!intervalIntersect(verticesA,
                    verticesB,
                    xAxis[iNumAxes]!!,
                    xOffset, xVel,
                    taxis[iNumAxes], t.value)
            ) {
                return false
            }

            iNumAxes++
            j = i
            i += 2
        }

        // test separation axes of B
        j = verticesB.size - 2
        i = 0
        while (i < verticesB.size - 2) {
            verticej.set(verticesB[j], verticesB[j + 1])
            verticei.set(verticesB[i], verticesB[i + 1])
            E0 = verticej
            E1 = verticei
            E = E1!!.sub(E0)
            xAxis[iNumAxes] = Vector2(-E!!.y, E!!.x)

            if (!intervalIntersect(verticesA,
                    verticesB,
                    xAxis[iNumAxes]!!,
                    xOffset, xVel,
                    taxis[iNumAxes], t.value)
            ) {
                return false
            }

            iNumAxes++
            j = i
            i += 2
        }

        if (!findMTD(xAxis, taxis, iNumAxes, N, t))
            return false

        // make sure the polygons gets pushed away from each other.
        if (N.dot(xOffset) < 0.0f)
            N.set(-N.x, -N.y)

        return true
    }

    fun findMTD(xAxis: Array<Vector2?>, taxis: Array<MutableFloat>, iNumAxes: Int, N: Vector2, t: MutableFloat): Boolean {
        // find collision first
        var mini = -1
        t.value = 0.0f
        for (i in 0 until iNumAxes) {
            if (taxis[i].value > 0) {
                if (taxis[i].value > t.value) {
                    mini = i
                    t.value = taxis[i].value
                    N.set(xAxis[i]!!.x, xAxis[i]!!.y)
                    N.nor()
                }
            }
        }

        // found one
        if (mini != -1)
            return true

        // nope, find overlaps
        mini = -1
        for (i in 0 until iNumAxes) {
            val n = xAxis[i]!!.len()
            xAxis[i]!!.nor()
            taxis[i].value /= n

            if (taxis[i].value > t.value || mini == -1) {
                mini = i
                t.value = taxis[i].value
                N.set(xAxis[i]!!.x, xAxis[i]!!.y)
            }
        }

        /*  if (mini == -1)
              printf("Error\n");*/

        return (mini != -1)
    }

    class MutableFloat(initValue: Float) {
        @JvmField
        var value: Float = initValue
    }

    @JvmStatic
    fun checkMove(aEntities: Array<Entity>?, aShapeToTest: Shape<*>, aTargetPos: Vector2, aShapeToIgnore: Shape<*>?, aPosFinale: Vector2, maxDepth: Int): Boolean {
        val mvt = Intersector.MinimumTranslationVector()
        val posOrigin = Vector2(aShapeToTest.getX(), aShapeToTest.getY())
        aShapeToTest.setX(aTargetPos.x)
        aShapeToTest.setY(aTargetPos.y)
        if (aEntities != null && aEntities.size > 0) {
            for (i in 0 until aEntities.size) {

                val collision = aEntities[i].getComponent(CollisionObstacleComponent::class.java)
                    ?: continue
                if (collision.mShape === aShapeToIgnore || collision.mShape === aShapeToTest)
                    continue

                if ((collision.mType.toInt() and CollisionObstacleComponent.OBSTACLE.toInt()) != 0 || (collision.mType.toInt() and CollisionObstacleComponent.MAPINTERACTION.toInt()) != 0) {
                    if (collision.mShape!!.getBounds().overlaps(aShapeToTest.getBounds()) || aShapeToTest.getBounds().overlaps(collision.mShape!!.getBounds())) {
                        if (overlaps(aShapeToTest, collision.mShape, mvt)) {
                            mvt.normal.setLength(Math.max(mvt.depth * 1.1, Math.sqrt(PathMap.CHECK_RADIUS.toDouble())).toFloat())
                            aPosFinale.set(aShapeToTest.getX() + mvt.normal.x, aShapeToTest.getY() + mvt.normal.y)

                            //Gdx.app.debug("DEBUG", "checkMove overlaps "+logShape(collision.mShape)+" mvt=(" + mvt.normal.x + "," + mvt.normal.y + ")");

                            if (!segmentIntersectShape(posOrigin, aPosFinale, collision.mShape!!)) {
                                //Gdx.app.debug("DEBUG", "posFinal intersects Shape aPosFinale=(" + aPosFinale.x + "," + aPosFinale.y + ")");

                                if (maxDepth > 0) {
                                    //Gdx.app.debug("DEBUG", "maxDepth=" +maxDepth);

                                    val targetPosX = aTargetPos.x
                                    val targetPosY = aTargetPos.y
                                    aTargetPos.set(aShapeToTest.getX() + mvt.normal.x,
                                        aShapeToTest.getY() + mvt.normal.y)
                                    if (checkMove(aEntities, aShapeToTest, aTargetPos, collision.mShape, aPosFinale, maxDepth - 1)) {
                                        aShapeToTest.setX(posOrigin.x)
                                        aShapeToTest.setY(posOrigin.y)
                                        // aPosFinale.set(aTargetPos);
                                        return true
                                    }
                                    aTargetPos.set(targetPosX, targetPosY)
                                }


                            }
                        }
                    }

                    aPosFinale.set(aShapeToTest.getX(), aShapeToTest.getY())
                    if (segmentIntersectShape(posOrigin, aPosFinale, collision.mShape!!)) {
                        aShapeToTest.setX(posOrigin.x)
                        aShapeToTest.setY(posOrigin.y)
                        aPosFinale.set(posOrigin)
                        return false
                    }


                }


            }

        }
        aShapeToTest.setX(posOrigin.x)
        aShapeToTest.setY(posOrigin.y)
        aPosFinale.set(aTargetPos)
        return true
    }

}
