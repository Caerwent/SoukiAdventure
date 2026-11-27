package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.PathHero

/**
 * Created by vincent on 26/07/2016.
 */

class PathComponent(
    // @JvmField: PathRenderSystem.java reads `path.mPath` as a field.
    @JvmField
    var mPath: PathHero?
) : Component
