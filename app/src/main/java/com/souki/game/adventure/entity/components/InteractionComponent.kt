package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.souki.game.adventure.interactions.IInteraction
import ktx.ashley.mapperFor

/**
 * Created by vincent on 20/07/2016.
 */

class InteractionComponent(
    var interaction: IInteraction?
) : Component {
    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as InteractionComponent.mapper.
        val mapper: ComponentMapper<InteractionComponent> = mapperFor()
    }
}
