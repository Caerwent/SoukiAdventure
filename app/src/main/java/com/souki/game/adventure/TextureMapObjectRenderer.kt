package com.souki.game.adventure

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.maps.MapObject
import com.badlogic.gdx.maps.objects.TextureMapObject
import com.badlogic.gdx.maps.tiled.TiledMap
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer

/**
 * Created by vincent on 07/07/2016.
 */

class TextureMapObjectRenderer : OrthogonalTiledMapRenderer {

    constructor(map: TiledMap) : super(map)

    constructor(map: TiledMap, batch: Batch) : super(map, batch)

    constructor(map: TiledMap, unitScale: Float) : super(map, unitScale)

    constructor(map: TiledMap, unitScale: Float, batch: Batch) : super(map, unitScale, batch)

    // `batch` is the protected field of AbstractTiledMapRenderer, not a Kotlin property, so it stays a
    // field read here. Note that renderObject does NOT call super for a non-TextureMapObject, exactly
    // like the Java: layers this renderer is pointed at lose every other object type.
    override fun renderObject(`object`: MapObject) {
        val textureObject = `object` as? TextureMapObject ?: return
        batch.draw(
            textureObject.textureRegion,
            textureObject.x,
            textureObject.y
        )
    }
}
