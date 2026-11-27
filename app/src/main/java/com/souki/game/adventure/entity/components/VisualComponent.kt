package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.souki.game.adventure.map.IMapRendable

/**
 * Created by vincent on 07/07/2016.
 */

class VisualComponent(
    // @JvmField: Interaction.java assigns `visual.region = mCurrentFrame` and reads it twice more,
    // and MapAndSpritesRenderer2 reads `vm.get(e).rendable`.
    @JvmField
    var region: TextureRegion?,

    @JvmField
    var rendable: IMapRendable?
) : Component
