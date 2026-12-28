package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.badlogic.ashley.core.ComponentMapper
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.effects.Effect
import ktx.ashley.mapperFor

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionEffectComponent : Component {

    // Nullable: the no-arg constructor leaves them unset.
    var mEffect: Effect? = null

    var mZoneEffect: Shape<*>? = null

    var mSourceId: String? = null

    constructor()

    constructor(aEffect: Effect?, aZoneEffect: Shape<*>?, aSourceId: String?) {
        mEffect = aEffect
        mZoneEffect = aZoneEffect
        mSourceId = aSourceId
    }

    companion object {
        // Ashley caches one ComponentMapper per class; declaring it on the component lets the
        // systems and renderers share the single instance as CollisionEffectComponent.mapper.
        val mapper: ComponentMapper<CollisionEffectComponent> = mapperFor()
    }
}
