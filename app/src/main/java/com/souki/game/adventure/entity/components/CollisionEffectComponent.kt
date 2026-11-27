package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.effects.Effect

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionEffectComponent : Component {

    // @JvmField: the fields are read as fields from Java (Interaction.java reads `aEntity.mEffect`,
    // MapAndSpritesRenderer2 reads `effect.mZoneEffect`). A property would replace them with accessors
    // and break those callers. They stay nullable because the no-arg constructor leaves them null, as
    // in Java.
    @JvmField
    var mEffect: Effect? = null

    @JvmField
    var mZoneEffect: Shape<*>? = null

    @JvmField
    var mSourceId: String? = null

    constructor()

    constructor(aEffect: Effect?, aZoneEffect: Shape<*>?, aSourceId: String?) {
        mEffect = aEffect
        mZoneEffect = aZoneEffect
        mSourceId = aSourceId
    }
}
