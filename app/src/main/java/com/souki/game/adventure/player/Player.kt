package com.souki.game.adventure.player

import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IItemListener
import com.souki.game.adventure.interactions.InteractionFactory
import com.souki.game.adventure.interactions.InteractionHero
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.Profile

import java.util.ArrayList

/**
 * Created by gwalarn on 05/12/16.
 */

class Player(aGameMap: GameMap?) : IItemListener {

    private val mInventory = Array<Item>()

    // Kept as getHero()/getInventory() functions rather than properties: GameMap, the move controllers,
    // the monsters, QuestManager and InventoryTable all call the accessor by that name, and naming the
    // property `hero` would collide with the getHero() the JVM already sees. The wave-7 note said
    // "Java callers"; those callers are Kotlin now, but the functions stay — a property would still
    // clash, and every Kotlin caller already spells it getHero().
    // No lateinit: InteractionFactory.createInteractionHero() registers the hero on the entity engine
    // and on the map during its own construction, so it must not see a half-built Player.
    private val mHero: InteractionHero

    init {
        // `inventory` is a Kotlin property of Profile; Java still sees it as getInventory(). It is
        // non-null since the Kotlin conversion, so the Java null test is now always true but kept.
        val savedInventory: ArrayList<String> = Profile.getInstance().inventory

        for (itemId in savedInventory) {
            mInventory.add(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.valueOf(itemId)))
        }
        // instantiate the hero
        mHero = InteractionFactory.getInstance().createInteractionHero(aGameMap)
        EventDispatcher.getInstance().addItemListener(this)
        EventDispatcher.getInstance().onInventoryChanged(this)
    }

    fun destroy() {
        EventDispatcher.getInstance().removeItemListener(this)
    }

    fun addItem(aItem: Item?) {
        if (!mInventory.contains(aItem, true)) {
            mInventory.add(aItem)
            Profile.getInstance().updateInventory(mInventory)
            EventDispatcher.getInstance().onInventoryChanged(this)

        }
    }

    fun removeItem(aItem: Item?) {
        if (mInventory.contains(aItem, true)) {
            mInventory.removeValue(aItem, true)
            Profile.getInstance().updateInventory(mInventory)
            EventDispatcher.getInstance().onInventoryChanged(this)

        }
    }

    override fun onItemFound(aItem: Item?) {
        addItem(aItem)
    }

    override fun onItemLost(aItem: Item?) {
        removeItem(aItem)
    }

    fun getInventory(): Array<Item> {
        return mInventory
    }

    // aItemId stays nullable: QuestManager passes task.getTargetId(), which it has already
    // null-checked, but InteractionChest and InteractionPortal pass their own mRequiredItem fields
    // without guaranteeing a non-null value at the call site.
    fun getItemsInventoryById(aItemId: String?): Array<Item> {

        val result = Array<Item>()
        for (item in mInventory) {
            if (item.itemTypeID!!.name == aItemId) {
                result.add(item)
            }
        }
        return result
    }

    fun getHero(): InteractionHero {
        return mHero
    }
}
