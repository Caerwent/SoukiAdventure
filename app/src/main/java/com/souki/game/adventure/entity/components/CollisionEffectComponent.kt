package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.effects.Effect

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionEffectComponent : Component {

    // Nullable because the no-arg constructor leaves them unset, as in the original class.
    var mEffect: Effect? = null

    var mZoneEffect: Shape<*>? = null

    var mSourceId: String? = null

    constructor()

    constructor(aEffect: Effect?, aZoneEffect: Shape<*>?, aSourceId: String?) {
        mEffect = aEffect
        mZoneEffect = aZoneEffect
        mSourceId = aSourceId
    }
}
