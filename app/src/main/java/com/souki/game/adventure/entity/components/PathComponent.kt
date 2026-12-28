package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.souki.game.adventure.box2d.PathHero
import ktx.ashley.mapperFor

/**
 * Created by vincent on 26/07/2016.
 */

class PathComponent(
    var mPath: PathHero?
) : Component {
    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as PathComponent.mapper.
        val mapper: ComponentMapper<PathComponent> = mapperFor()
    }
}
