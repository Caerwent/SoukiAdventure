package com.souki.game.adventure.entity.components

import com.badlogic.ashley.core.Component
import com.souki.game.adventure.box2d.Shape

/**
 * Created by vincent on 26/07/2016.
 */

class CollisionObstacleComponent : Component {

    // Nullable because the no-arg constructor leaves them unset, exactly as the Java class did.
    var mShape: Shape<*>? = null

    var mHandler: ICollisionObstacleHandler? = null

    // Not nullable: callers do `(collision.mType & CollisionObstacleComponent.OBSTACLE) != 0` on it,
    // and a Byte? would force every one of those bitwise expressions to unbox.
    var mType: Byte = 0

    var mName: String? = null

    var mData: Any? = null

    constructor()

    constructor(aType: Byte, shape: Shape<*>?, aName: String?, aData: Any?, aHandler: ICollisionObstacleHandler?) {
        mShape = shape
        mHandler = aHandler
        mType = aType
        mName = aName
        mData = aData
    }

    companion object {

        // const val keeps these as compile-time constants, so the dozen `CollisionObstacleComponent.HERO`
        // style static accesses are inlined at the call site. They are not written as 0x… literals
        // anywhere, so the values are unchanged.
        const val OBSTACLE: Byte = 1
        const val MAPINTERACTION: Byte = 2
        const val MAPINTERACTION_NOT_OBSTACLE: Byte = 4
        const val ITEM: Byte = 8
        const val HERO: Byte = 16
    }
}
