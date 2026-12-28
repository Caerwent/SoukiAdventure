package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.souki.game.adventure.map.IMapRendable
import ktx.ashley.mapperFor

/**
 * Created by vincent on 07/07/2016.
 */

class VisualComponent(
    // region stays nullable: ItemInteraction hands over the item's texture, which loads lazily.
    var region: TextureRegion?,

    // rendable is non-null: all three construction sites (Interaction, ItemInteraction,
    // InteractionPortal's mark) pass the owner itself or its MarkRendable, and MapAndSpritesRenderer2
    // draws every VisualComponent's rendable without a guard.
    var rendable: IMapRendable
) : Component {
    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as VisualComponent.mapper.
        val mapper: ComponentMapper<VisualComponent> = mapperFor()
    }
}
