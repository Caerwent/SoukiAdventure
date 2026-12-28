package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import ktx.ashley.mapperFor

/**
 * Created by vincent on 07/07/2016.
 */

class VelocityComponent : Component {
    var x = 0.0f

    var y = 0.0f

    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as VelocityComponent.mapper.
        val mapper: ComponentMapper<VelocityComponent> = mapperFor()
    }
}
