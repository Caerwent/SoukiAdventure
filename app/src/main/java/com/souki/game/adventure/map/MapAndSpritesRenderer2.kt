package com.souki.game.adventure.map

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.Batch.C1
import com.badlogic.gdx.graphics.g2d.Batch.C2
import com.badlogic.gdx.graphics.g2d.Batch.C3
import com.badlogic.gdx.graphics.g2d.Batch.C4
import com.badlogic.gdx.graphics.g2d.Batch.U1
import com.badlogic.gdx.graphics.g2d.Batch.U2
import com.badlogic.gdx.graphics.g2d.Batch.U3
import com.badlogic.gdx.graphics.g2d.Batch.U4
import com.badlogic.gdx.graphics.g2d.Batch.V1
import com.badlogic.gdx.graphics.g2d.Batch.V2
import com.badlogic.gdx.graphics.g2d.Batch.V3
import com.badlogic.gdx.graphics.g2d.Batch.V4
import com.badlogic.gdx.graphics.g2d.Batch.X1
import com.badlogic.gdx.graphics.g2d.Batch.X2
import com.badlogic.gdx.graphics.g2d.Batch.X3
import com.badlogic.gdx.graphics.g2d.Batch.X4
import com.badlogic.gdx.graphics.g2d.Batch.Y1
import com.badlogic.gdx.graphics.g2d.Batch.Y2
import com.badlogic.gdx.graphics.g2d.Batch.Y3
import com.badlogic.gdx.graphics.g2d.Batch.Y4
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.maps.tiled.TiledMapImageLayer
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer
import com.badlogic.gdx.math.Circle
import com.badlogic.gdx.math.Polygon
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.box2d.CircleShape
import com.souki.game.adventure.box2d.PolygonShape
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.VisualComponent
import com.souki.game.adventure.screens.GameScreen

/**
 * Created by vincent on 06/07/2016.
 */

// The reason this map has depth. libGDX draws a Tiled map tile by tile, which cannot put the hero
// *behind* a tree that is drawn later. This renderer re-draws the tiles itself and, whenever a tile
// overlaps something that has not been drawn yet, checks whether a "zindex" object says that thing
// stands in front — in which case it draws the sprites it skipped before the tile.
//
// Two traversal strategies, picked in render(): renderLayerByLayer when the map declares more than one
// z-index band, renderCellByCell (tile-major, layers in the inner loop) otherwise. Both are kept in the
// shape the libGDX renderer they were copied from had, including the vertices[] index arithmetic.
//
// The four constructors exist because the Java had four; only the (GameMap, float) one is used today
// (by GameMap). A Kotlin primary constructor with defaults cannot express them: each one delegates to a
// different superclass constructor, and `mMap` has to be set from the map the super call was given.
class MapAndSpritesRenderer2 : OrthogonalTiledMapRenderer {

    // The first tile layer, whose size/opacity every path through here uses. Null on a map without a
    // tile layer; the two render paths take it as a hoisted local and return when it is absent, where
    // the Java threw an NPE. Package-private field in the Java, and nothing outside this class reads it.
    private var mDefaultlayer: TiledMapTileLayer? = null

    private val shapeRenderer = ShapeRenderer()

    private val collisionRenderer = ShapeRenderer()

    private val mMap: GameMap

    private val vm: ComponentMapper<VisualComponent> = ComponentMapper.getFor(VisualComponent::class.java)
    private val cm: ComponentMapper<CollisionObstacleComponent> =
        ComponentMapper.getFor(CollisionObstacleComponent::class.java)
    private val im: ComponentMapper<CollisionInteractionComponent> =
        ComponentMapper.getFor(CollisionInteractionComponent::class.java)
    private val em: ComponentMapper<CollisionEffectComponent> =
        ComponentMapper.getFor(CollisionEffectComponent::class.java)

    // Everything with a VisualComponent, sorted back to front once per frame. A Kotlin array rather
    // than the Java IMapRendable[]: every method that takes it is private now, and kotlin.Array is what
    // Kotlin's sortWith and `.indices` understand. `Array` is qualified throughout because the gdx
    // Array of the same name is imported for the shape lists. The empty initial value is never read —
    // render() fills it before anything can look at it, as in the Java.
    private var mMapRendables: kotlin.Array<IMapRendable> = kotlin.emptyArray()

    private val mTileRegionShape = PolygonShape()
    private val mTileRegionPoly = Polygon()

    constructor(aMap: GameMap) : super(aMap.getTiledMap()) {
        mMap = aMap
        init()
    }

    constructor(aMap: GameMap, aBatch: Batch?) : super(aMap.getTiledMap(), aBatch) {
        mMap = aMap
        init()
    }

    constructor(aMap: GameMap, unitScale: Float) : super(aMap.getTiledMap(), unitScale) {
        mMap = aMap
        init()
    }

    constructor(aMap: GameMap, unitScale: Float, aBatch: Batch?) : super(aMap.getTiledMap(), unitScale, aBatch) {
        mMap = aMap
        init()
    }

    private fun init() {
        // The ground is whatever tile layer comes first; layers are otherwise drawn in file order.
        mDefaultlayer = null
        for (layer in map.getLayers()) {
            if (layer is TiledMapTileLayer) {
                mDefaultlayer = layer
                break
            }
        }
        shapeRenderer.setColor(Color.RED)
        collisionRenderer.setColor(Color.BLUE)
        collisionRenderer.setAutoShapeType(true)
    }

    private fun renderLayerByLayer(aStartIdxLayer: Int) {
        // A map with no tile layer at all has nothing for this path to draw — the Java reached into the
        // null default layer and threw here; the `?: return` skips the pass instead.
        val defaultLayer = mDefaultlayer ?: return
        val batchColor = batch.getColor()
        val color = Color.toFloatBits(batchColor.r, batchColor.g, batchColor.b, batchColor.a * defaultLayer.getOpacity())

        // check if a zindex object overlaps the tile and if a rendable should be drawn before above or
        // below zindex object
        for (i in aStartIdxLayer until map.getLayers().getCount()) {
            val layer = map.getLayers().get(i)
            if (layer.isVisible()) {
                val zindexList = mMap.getBodiesZindex(layer.getName())
                if (layer is TiledMapTileLayer) {
                    val layerWidth = defaultLayer.getWidth()
                    val layerHeight = defaultLayer.getHeight()

                    val layerTileWidth = defaultLayer.getTileWidth() * unitScale
                    val layerTileHeight = defaultLayer.getTileHeight() * unitScale

                    val col1 = Math.max(0, (viewBounds.x / layerTileWidth).toInt())
                    val col2 = Math.min(layerWidth, ((viewBounds.x + viewBounds.width + layerTileWidth) / layerTileWidth).toInt())

                    val row1 = Math.max(0, (viewBounds.y / layerTileHeight).toInt())
                    val row2 = Math.min(layerHeight, ((viewBounds.y + viewBounds.height + layerTileHeight) / layerTileHeight).toInt())

                    var y = row2 * layerTileHeight
                    val xStart = col1 * layerTileWidth
                    val vertices = this.vertices

                    var row = row2
                    while (row >= row1) {
                        var x = xStart
                        var col = col1
                        while (col < col2) {
                            val cell = layer.getCell(col, row)
                            if (cell == null) {
                                x += layerTileWidth
                                col++
                                continue
                            }
                            val tile = cell.getTile()

                            if (tile != null) {
                                val flipX = cell.getFlipHorizontally()
                                val flipY = cell.getFlipVertically()
                                val rotations = cell.getRotation()

                                val region = tile.getTextureRegion()

                                val x1 = x + tile.getOffsetX() * unitScale
                                val y1 = y + tile.getOffsetY() * unitScale
                                val x2 = x1 + region.getRegionWidth() * unitScale
                                val y2 = y1 + region.getRegionHeight() * unitScale

                                val u1 = region.u
                                val v1 = region.v2
                                val u2 = region.u2
                                val v2 = region.v

                                vertices[X1] = x1
                                vertices[Y1] = y1
                                vertices[C1] = color
                                vertices[U1] = u1
                                vertices[V1] = v1

                                vertices[X2] = x1
                                vertices[Y2] = y2
                                vertices[C2] = color
                                vertices[U2] = u1
                                vertices[V2] = v2

                                vertices[X3] = x2
                                vertices[Y3] = y2
                                vertices[C3] = color
                                vertices[U3] = u2
                                vertices[V3] = v2

                                vertices[X4] = x2
                                vertices[Y4] = y1
                                vertices[C4] = color
                                vertices[U4] = u2
                                vertices[V4] = v1

                                writeFlipAndRotation(flipX, flipY, rotations, vertices)

                                val tmpTileRegionPoly = floatArrayOf(
                                    vertices[X1], vertices[Y1], vertices[X2], vertices[Y2],
                                    vertices[X3], vertices[Y3], vertices[X4], vertices[Y4]
                                )
                                mTileRegionPoly.setPosition(0f, 0f)
                                mTileRegionPoly.setVertices(tmpTileRegionPoly)
                                mTileRegionShape.setShape(mTileRegionPoly)

                                checkTileOverlapsRendables(mTileRegionShape, zindexList)

                                batch.draw(region.getTexture(), vertices, 0, NUM_VERTICES)
                            }
                            x += layerTileWidth
                            col++
                        }
                        y -= layerTileHeight
                        row--
                    }
                } else if (layer is TiledMapImageLayer) {
                    val region = layer.getTextureRegion() ?: return

                    val xLayer = layer.getX()
                    val yLayer = layer.getY()
                    val x1 = xLayer * unitScale
                    val y1 = yLayer * unitScale
                    val x2 = x1 + region.getRegionWidth() * unitScale
                    val y2 = y1 + region.getRegionHeight() * unitScale
                    val tmpTileRegionPoly = floatArrayOf(x1, y1, x1, y2, x2, y2, x2, y1)
                    mTileRegionPoly.setPosition(0f, 0f)
                    mTileRegionPoly.setVertices(tmpTileRegionPoly)
                    mTileRegionShape.setShape(mTileRegionPoly)

                    checkTileOverlapsRendables(mTileRegionShape, zindexList)

                    renderImageLayer(layer)
                } else {
                    renderObjects(layer)
                }
            }
        }

        renderRemainingObjects(mMapRendables)
    }

    private fun renderCellByCell(aStartIdxLayer: Int) {
        // Same load-shape guard as renderLayerByLayer.
        val defaultLayer = mDefaultlayer ?: return
        val batchColor = batch.getColor()
        val color = Color.toFloatBits(batchColor.r, batchColor.g, batchColor.b, batchColor.a * defaultLayer.getOpacity())

        val layerWidth = defaultLayer.getWidth()
        val layerHeight = defaultLayer.getHeight()

        val layerTileWidth = defaultLayer.getTileWidth() * unitScale
        val layerTileHeight = defaultLayer.getTileHeight() * unitScale

        val col1 = Math.max(0, (viewBounds.x / layerTileWidth).toInt())
        val col2 = Math.min(layerWidth, ((viewBounds.x + viewBounds.width + layerTileWidth) / layerTileWidth).toInt())

        val row1 = Math.max(0, (viewBounds.y / layerTileHeight).toInt())
        val row2 = Math.min(layerHeight, ((viewBounds.y + viewBounds.height + layerTileHeight) / layerTileHeight).toInt())

        var y = row2 * layerTileHeight
        val xStart = col1 * layerTileWidth
        val vertices = this.vertices

        var row = row2
        while (row >= row1) {
            var x = xStart
            var col = col1
            while (col < col2) {
                // check if a zindex object overlaps the tile and if a rendable should be drawn before
                // above or below zindex object
                for (i in aStartIdxLayer until map.getLayers().getCount()) {
                    val layer = map.getLayers().get(i)
                    if (layer.isVisible()) {
                        val zindexList = mMap.getBodiesZindex(layer.getName())
                        if (layer is TiledMapTileLayer) {
                            val cell = layer.getCell(col, row) ?: continue
                            val tile = cell.getTile()

                            if (tile != null) {
                                val flipX = cell.getFlipHorizontally()
                                val flipY = cell.getFlipVertically()
                                val rotations = cell.getRotation()

                                val region = tile.getTextureRegion()

                                val x1 = x + tile.getOffsetX() * unitScale
                                val y1 = y + tile.getOffsetY() * unitScale
                                val x2 = x1 + region.getRegionWidth() * unitScale
                                val y2 = y1 + region.getRegionHeight() * unitScale

                                val u1 = region.u
                                val v1 = region.v2
                                val u2 = region.u2
                                val v2 = region.v

                                vertices[X1] = x1
                                vertices[Y1] = y1
                                vertices[C1] = color
                                vertices[U1] = u1
                                vertices[V1] = v1

                                vertices[X2] = x1
                                vertices[Y2] = y2
                                vertices[C2] = color
                                vertices[U2] = u1
                                vertices[V2] = v2

                                vertices[X3] = x2
                                vertices[Y3] = y2
                                vertices[C3] = color
                                vertices[U3] = u2
                                vertices[V3] = v2

                                vertices[X4] = x2
                                vertices[Y4] = y1
                                vertices[C4] = color
                                vertices[U4] = u2
                                vertices[V4] = v1

                                writeFlipAndRotation(flipX, flipY, rotations, vertices)

                                val tmpTileRegionPoly = floatArrayOf(
                                    vertices[X1], vertices[Y1], vertices[X2], vertices[Y2],
                                    vertices[X3], vertices[Y3], vertices[X4], vertices[Y4]
                                )
                                mTileRegionPoly.setPosition(0f, 0f)
                                mTileRegionPoly.setVertices(tmpTileRegionPoly)
                                mTileRegionShape.setShape(mTileRegionPoly)

                                checkTileOverlapsRendables(mTileRegionShape, zindexList)

                                batch.draw(region.getTexture(), vertices, 0, NUM_VERTICES)
                            }
                        } else if (layer is TiledMapImageLayer) {
                            val region = layer.getTextureRegion() ?: return

                            val xLayer = layer.getX()
                            val yLayer = layer.getY()
                            val x1 = xLayer * unitScale
                            val y1 = yLayer * unitScale
                            val x2 = x1 + region.getRegionWidth() * unitScale
                            val y2 = y1 + region.getRegionHeight() * unitScale
                            val tmpTileRegionPoly = floatArrayOf(x1, y1, x1, y2, x2, y2, x2, y1)
                            mTileRegionPoly.setPosition(0f, 0f)
                            mTileRegionPoly.setVertices(tmpTileRegionPoly)
                            mTileRegionShape.setShape(mTileRegionPoly)

                            checkTileOverlapsRendables(mTileRegionShape, zindexList)

                            renderImageLayer(layer)
                        } else {
                            renderObjects(layer)
                        }
                    }
                }

                x += layerTileWidth
                col++
            }
            y -= layerTileHeight
            row--
        }

        renderRemainingObjects(mMapRendables)
    }

    // The UV shuffling of a flipped or rotated cell, identical in the two traversal strategies and in
    // the libGDX renderer they came from. The vertex *positions* never move; only the texture corners do.
    private fun writeFlipAndRotation(flipX: Boolean, flipY: Boolean, rotations: Int, vertices: FloatArray) {
        if (flipX) {
            var temp = vertices[U1]
            vertices[U1] = vertices[U3]
            vertices[U3] = temp
            temp = vertices[U2]
            vertices[U2] = vertices[U4]
            vertices[U4] = temp
        }
        if (flipY) {
            var temp = vertices[V1]
            vertices[V1] = vertices[V3]
            vertices[V3] = temp
            temp = vertices[V2]
            vertices[V2] = vertices[V4]
            vertices[V4] = temp
        }
        if (rotations != 0) {
            when (rotations) {
                TiledMapTileLayer.Cell.ROTATE_90 -> {
                    val tempV = vertices[V1]
                    vertices[V1] = vertices[V2]
                    vertices[V2] = vertices[V3]
                    vertices[V3] = vertices[V4]
                    vertices[V4] = tempV

                    val tempU = vertices[U1]
                    vertices[U1] = vertices[U2]
                    vertices[U2] = vertices[U3]
                    vertices[U3] = vertices[U4]
                    vertices[U4] = tempU
                }

                TiledMapTileLayer.Cell.ROTATE_180 -> {
                    var tempU = vertices[U1]
                    vertices[U1] = vertices[U3]
                    vertices[U3] = tempU
                    tempU = vertices[U2]
                    vertices[U2] = vertices[U4]
                    vertices[U4] = tempU
                    var tempV = vertices[V1]
                    vertices[V1] = vertices[V3]
                    vertices[V3] = tempV
                    tempV = vertices[V2]
                    vertices[V2] = vertices[V4]
                    vertices[V4] = tempV
                }

                TiledMapTileLayer.Cell.ROTATE_270 -> {
                    val tempV = vertices[V1]
                    vertices[V1] = vertices[V4]
                    vertices[V4] = vertices[V3]
                    vertices[V3] = vertices[V2]
                    vertices[V2] = tempV

                    val tempU = vertices[U1]
                    vertices[U1] = vertices[U4]
                    vertices[U4] = vertices[U3]
                    vertices[U3] = vertices[U2]
                    vertices[U2] = tempU
                }
            }
        }
    }

    override fun render() {
        // The engine exists whenever GameMap renders (wave 6 ruling keeps getInstance() nullable);
        // the family query only returns entities that have the component, and every VisualComponent
        // carries its rendable since wave 10 — so the !! chain of this line is one hoist and nothing.
        val engine = EntityEngine.getInstance() ?: return
        val entities: ImmutableArray<Entity> =
            engine.getEntitiesFor(Family.all(VisualComponent::class.java).get())
        mMapRendables = kotlin.Array(entities.size()) { i -> vm.get(entities.get(i)).rendable }
        for (i in mMapRendables.indices) {
            mMapRendables[i].isRended = false
        }
        // z-index band first, then bottom-up within a band; the array ends up back-to-front.
        mMapRendables.sortWith(Comparator { lhs, rhs ->
            val lhsY = lhs.shapeRendering.getBounds().getY()
            val rhsY = rhs.shapeRendering.getBounds().getY()
            val lhsZIndex = lhs.zIndex
            val rhsZIndex = rhs.zIndex
            if (lhsZIndex != rhsZIndex) {
                if (rhsZIndex < lhsZIndex) 1 else -1
            } else if (lhsY == rhsY) {
                0
            } else {
                if (lhsY < rhsY) 1 else -1
            }
        })

        beginRender()
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line)

        // The ground layers are opaque and never occlude anything, so they go through the plain libGDX
        // path and the index where they stop is where the depth-aware traversal starts.
        var startLayerIdx = 0
        while (startLayerIdx < map.getLayers().getCount()) {
            val layer = map.getLayers().get(startLayerIdx)
            if (layer is TiledMapTileLayer && layer.getName().startsWith("ground")) {
                super.renderTileLayer(layer)
                startLayerIdx++
            } else {
                break
            }
        }
        // draw all interaction with zindex = 0
        for (idx in mMapRendables.indices) {
            val rendable = mMapRendables[idx]
            if (rendable.isRendable() && !rendable.isRended && rendable.zIndex == 0) {
                rendable.render(getBatch())
                rendable.isRended = true
            }
        }
        if (mMap.getZindexCount() > 1) {
            renderLayerByLayer(startLayerIdx)
        } else {
            renderCellByCell(startLayerIdx)
        }

        endRender()
        shapeRenderer.end()
    }

    // A tile and a not-yet-drawn sprite overlap, and a zindex object overlaps both: the zindex polygon
    // says which of the two is nearer the camera, by comparing their lowest points at the sprite's x.
    // row/col were only used by the debug logging, and are gone with it.
    private fun checkTileOverlapsRendables(aTileShape: PolygonShape, aZindexList: Array<Shape<*>>) {
        for (idx in mMapRendables.indices) {
            val rendable = mMapRendables[idx]
            if (rendable.isRendable() && !rendable.isRended) {
                // shapeRendering is non-null since wave 10, so the null test joined the overlaps call
                // and dropped out.
                val rendableShape = rendable.shapeRendering
                if (ShapeUtils.overlaps(rendableShape, aTileShape)) {

                    for (i in 0 until aZindexList.size) {
                        val currentZIndex = aZindexList.get(i)

                        if (ShapeUtils.overlaps(rendableShape, currentZIndex) && ShapeUtils.overlaps(aTileShape, currentZIndex)) {

                            var yZindex = currentZIndex.getYAtX(rendableShape.getX())
                            var yTmp = currentZIndex.getYAtX(rendableShape.getX() + rendableShape.getWidth())
                            if (yZindex == -1f || (yTmp != -1f && yTmp < yZindex)) {
                                yZindex = yTmp
                            }
                            yTmp = currentZIndex.getYAtX(rendableShape.getX() + rendableShape.getWidth() / 2)
                            if (yZindex == -1f || (yTmp != -1f && yTmp < yZindex)) {
                                yZindex = yTmp
                            }
                            if (yZindex == -1f) {
                                yZindex = currentZIndex.getBounds().getY()
                            }
                            var yRendable = rendableShape.getYAtX(rendableShape.getX())
                            yTmp = rendableShape.getYAtX(rendableShape.getX() + rendableShape.getWidth())
                            if (yRendable == -1f || (yTmp != -1f && yTmp < yRendable)) {
                                yRendable = yTmp
                            }
                            yTmp = rendableShape.getYAtX(rendableShape.getX() + rendableShape.getWidth() / 2)
                            if (yRendable == -1f || (yTmp != -1f && yTmp < yRendable)) {
                                yRendable = yTmp
                            }
                            if (yRendable == -1f) {
                                yRendable = rendableShape.getBounds().getY()
                            }

                            if (yZindex < yRendable && rendable.zIndex <= 1) {
                                // need to draw all overlapping entities with < Y
                                drawPreviousOverlapingEntity(rendable, idx, mMapRendables)
                                rendable.render(getBatch())
                                rendable.isRended = true
                            }
                        }
                    }
                }
            }
        }
    }

    // Walking backwards through the sorted list: anything still waiting that sits behind `rendable`
    // must be drawn before it, and recursively whatever is behind that.
    private fun drawPreviousOverlapingEntity(
        rendable: IMapRendable,
        idx: Int,
        sortedMapRendables: kotlin.Array<IMapRendable>
    ) {
        if (idx <= 0) return

        val prevRendable = sortedMapRendables[idx - 1]
        if (prevRendable.isRendable() && !prevRendable.isRended) {
            if (ShapeUtils.overlaps(rendable.shapeRendering, prevRendable.shapeRendering)) {
                if (rendable.shapeRendering.getBounds().getY() < prevRendable.shapeRendering.getBounds().getY() ||
                    rendable.zIndex > prevRendable.zIndex
                ) {
                    drawPreviousOverlapingEntity(prevRendable, idx - 1, sortedMapRendables)
                    prevRendable.render(getBatch())
                    prevRendable.isRended = true
                }
            }
        } else {
            drawPreviousOverlapingEntity(rendable, idx - 1, sortedMapRendables)
        }
    }

    private fun renderRemainingObjects(sortedMapRendables: kotlin.Array<IMapRendable>) {
        for (rendable in sortedMapRendables) {
            if (rendable.isRendable() && !rendable.isRended) {
                rendable.render(batch)
                rendable.isRended = true
            }
        }
    }

    override fun setView(camera: OrthographicCamera) {
        super.setView(camera)
        shapeRenderer.setProjectionMatrix(camera.combined)
    }

    // The three debug renderers below are only reachable from the commented-out calls in render(), and
    // are kept as the visual debugging tools they are.
    @Suppress("unused")
    private fun renderShapes(sortedMapRendables: kotlin.Array<IMapRendable>) {

        shapeRenderer.setProjectionMatrix(getBatch().getProjectionMatrix())
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line)
        shapeRenderer.setColor(Color.RED)

        for (layer in map.getLayers()) {
            val bodies = mMap.getBodiesZindex(layer.getName())
            for (body in bodies) {
                if (body.getType() == Shape.Type.POLYGON) {
                    shapeRenderer.polygon((body as PolygonShape).getShape().getTransformedVertices())
                }
            }
        }

        for (rendable in sortedMapRendables) {
            if (rendable.isRendable() && rendable.isRended) {
                drawShape(shapeRenderer, rendable.shapeRendering)
            }
        }
        shapeRenderer.end()
    }

    @Suppress("unused")
    private fun renderCollisionShapes() {

        // The engine is looked up before the renderer opens so a miss cannot leave the GL between
        // begin() and end(); a world with no engine has no shapes to draw anyway.
        val engine = EntityEngine.getInstance() ?: return
        collisionRenderer.setProjectionMatrix(getBatch().getProjectionMatrix())
        collisionRenderer.begin(ShapeRenderer.ShapeType.Line)

        val mapCollision = mMap.getBodiesCollision()

        val entities: ImmutableArray<Entity> =
            engine.getEntitiesFor(Family.all(CollisionObstacleComponent::class.java).get())
        for (entity in entities) {

            val col: CollisionObstacleComponent = cm.get(entity)

            if (mapCollision.contains(col.mShape, true)) {
                collisionRenderer.setColor(Color.GREEN)
            } else {
                collisionRenderer.setColor(Color.BLUE)
            }

            drawShape(collisionRenderer, col.mShape)
        }
        val spot = (MyGame.instance.getScreenType(MyGame.ScreenType.MainGame) as GameScreen).getSpotShape()
        if (spot != null) {
            collisionRenderer.setColor(Color.RED)
            drawShape(collisionRenderer, spot)
        }

        collisionRenderer.end()
    }

    @Suppress("unused")
    private fun renderInteractionShapes() {

        // Same as renderCollisionShapes: hoisted before begin() so a miss cannot strand the GL.
        val engine = EntityEngine.getInstance() ?: return
        collisionRenderer.setProjectionMatrix(getBatch().getProjectionMatrix())
        collisionRenderer.begin(ShapeRenderer.ShapeType.Line)
        collisionRenderer.setColor(Color.CHARTREUSE)

        val entities: ImmutableArray<Entity> = engine.getEntitiesFor(
            Family.one(CollisionInteractionComponent::class.java, CollisionEffectComponent::class.java).get()
        )
        for (entity in entities) {

            val col: CollisionInteractionComponent? = im.get(entity)
            val effect: CollisionEffectComponent? = em.get(entity)

            if (col != null) {
                drawShape(collisionRenderer, col.mShape)
            }
            if (effect != null) {
                drawShape(collisionRenderer, effect.mZoneEffect)
            }
        }

        collisionRenderer.end()
    }

    // The per-shape switch the three debug renderers repeated, drawn the same way for each of them.
    private fun drawShape(renderer: ShapeRenderer, shape: Shape<*>?) {
        when {
            shape == null -> return
            shape.getType() == Shape.Type.POLYGON ->
                renderer.polygon((shape as PolygonShape).getShape().getTransformedVertices())

            shape is RectangleShape -> {
                val rect: Rectangle = shape.getShape()
                renderer.rect(rect.x, rect.y, 0f, 0f, rect.getWidth(), rect.getHeight(), 1f, 1f, 0f)
            }

            shape is CircleShape -> {
                val circle: Circle = shape.getShape()
                renderer.circle(circle.x, circle.y, circle.radius, 16)
            }
        }
    }
}
