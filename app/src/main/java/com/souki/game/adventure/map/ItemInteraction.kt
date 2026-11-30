package com.souki.game.adventure.map

import com.badlogic.ashley.core.Entity
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.box2d.RectangleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.ICollisionObstacleHandler
import com.souki.game.adventure.entity.components.VisualComponent
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory

/**
 * Created by gwalarn on 27/11/16.
 */

// One item lying on the ground of a map, picked up on touch. Built by GameMap.buildItems for every
// object of the item layer, and registered as an Ashley entity with a collision shape and a visual.
//
// getX/getY/getInteractionType stay functions because they implement IItemInteraction, and a Kotlin
// property cannot override an interface function. id/shape/item stay properties: their generated
// getId()/getShape()/getItem() are exactly what the Java callers use — InteractionHero line 132 calls
// getItem(), and nothing reads a field from outside.
class ItemInteraction(
    aX: Float,
    aY: Float,
    val id: String,
    private val mMap: GameMap
) : Entity(), IItemInteraction, IMapRendable, ICollisionObstacleHandler {

    private var mType: IItemInteraction.Type = IItemInteraction.Type.ITEM
    private var mX: Float = aX
    private var mY: Float = aY

    private var mItem: Item
    private var mShape: RectangleShape
    private var mIsRended: Boolean = false

    // Never added to, as in the Java original: getCollisionObstacle() hands out an empty array and
    // CollisionObstacleSystem appends to whatever it gets. Translated as-is.
    private val mCollisions: Array<CollisionObstacleComponent> = Array()

    init {
        mItem = ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.valueOf(id))
        EntityEngine.getInstance()!!.addEntity(this)
        mShape = RectangleShape()
        mShape.setShape(
            Rectangle(
                getX(), getY(),
                mItem.getTextureRegion().regionWidth * MyGame.SCALE_FACTOR,
                mItem.getTextureRegion().regionHeight * MyGame.SCALE_FACTOR
            )
        )
        add(CollisionObstacleComponent(CollisionObstacleComponent.ITEM, mShape, id, this, this))
        add(VisualComponent(mItem.getTextureRegion(), this))
    }

    override fun getX(): Float = mX

    override fun getY(): Float = mY

    override fun getInteractionType(): IItemInteraction.Type = mType

    val shape: RectangleShape
        get() = mShape

    override fun render(batch: Batch?) {
        val width = mItem.getTextureRegion().regionWidth.toFloat()
        val height = mItem.getTextureRegion().regionHeight.toFloat()

        batch?.draw(
            mItem.getTextureRegion(),
            getX(), getY(),
            0f, 0f, // Allow for Offset — always zero, as in the original
            width, height,
            MyGame.SCALE_FACTOR, MyGame.SCALE_FACTOR,
            0f
        )
    }

    override fun getShapeRendering(): Shape<*> = mShape

    val item: Item
        get() = mItem

    override fun isRendable(): Boolean = true

    override fun isRended(): Boolean = mIsRended

    override fun setRended(aRended: Boolean) {
        mIsRended = aRended
    }

    override fun getZIndex(): Int = 1

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        if ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0) {
            mMap.removeItem(this)
            EntityEngine.getInstance()!!.removeEntity(this)
            return true
        }
        return false
    }

    override fun destroy() {
        EntityEngine.getInstance()!!.removeEntity(this)
    }

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean = false

    override fun getCollisionObstacle(): Array<CollisionObstacleComponent> = mCollisions
}
