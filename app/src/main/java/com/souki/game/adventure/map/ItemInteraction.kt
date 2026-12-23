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
// getId()/getShape()/getItem() are exactly what the callers call —
// InteractionHero reads .item — and nothing reads a field from outside. The
// IMapRendable overrides (isRended, shapeRendering, zIndex) are properties with the interface.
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

    // Never added to: getCollisionObstacle() hands out an empty array and
    // CollisionObstacleSystem appends to whatever it gets. TODO: revisit — confirm this item really is
    // meant to have no obstacle collision rather than this being unfinished wiring.
    private val mCollisions: Array<CollisionObstacleComponent> = Array()

    init {
        mItem = ItemFactory.getInventoryItem(Item.ItemTypeID.valueOf(id))
        // addEntity stays silent: an engine that is not up yet means no
        // item on the map, which is the same dead end the item was already in (the engine is created
        // before the map). removeEntity below stays loud.
        EntityEngine.getInstance()?.addEntity(this)
        mShape = RectangleShape()
        // requireNotNull rather than a guard: an id whose region is missing from the items atlas is a
        // programming error that must name itself, and an init block cannot early-return anyway.
        val itemRegion = requireNotNull(mItem.textureRegion) { "item without texture region: $id" }
        mShape.setShape(
            Rectangle(
                getX(), getY(),
                itemRegion.regionWidth * MyGame.SCALE_FACTOR,
                itemRegion.regionHeight * MyGame.SCALE_FACTOR
            )
        )
        add(CollisionObstacleComponent(CollisionObstacleComponent.ITEM, mShape, id, this, this))
        add(VisualComponent(mItem.textureRegion, this))
    }

    override fun getX(): Float = mX

    override fun getY(): Float = mY

    override fun getInteractionType(): IItemInteraction.Type = mType

    val shape: RectangleShape
        get() = mShape

    override fun render(batch: Batch?) {
        // An item whose region vanished has nothing to draw.
        val itemRegion = mItem.textureRegion ?: return
        val width = itemRegion.regionWidth.toFloat()
        val height = itemRegion.regionHeight.toFloat()

        batch?.draw(
            itemRegion,
            getX(), getY(),
            0f, 0f, // Offset slots, always zero here
            width, height,
            MyGame.SCALE_FACTOR, MyGame.SCALE_FACTOR,
            0f
        )
    }

    override val shapeRendering: Shape<*> get() = mShape

    val item: Item
        get() = mItem

    override fun isRendable(): Boolean = true

    override var isRended: Boolean = false

    override val zIndex: Int get() = 1

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean {
        if ((aEntity.mType.toInt() and CollisionObstacleComponent.HERO.toInt()) != 0) {
            mMap.removeItem(this)
            // Loud on purpose: the entity came from this engine, so a null engine here is a broken
            // wiring, not a state to walk around.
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
