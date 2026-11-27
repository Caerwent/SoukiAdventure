package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.interactions.IInteraction

/**
 * Created by vincent on 20/07/2016.
 */

class InteractionComponent(
    // @JvmField and named `interaction` as in Java: InteractionSystem.java reads `it.interaction`
    // as a field (and gdx reads by field name), so a property named after a getter would break it.
    @JvmField
    var interaction: IInteraction?
) : Component
