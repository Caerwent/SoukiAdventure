package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.interactions.IInteraction

/**
 * Created by vincent on 20/07/2016.
 */

class InteractionComponent(
    var interaction: IInteraction?
) : Component
