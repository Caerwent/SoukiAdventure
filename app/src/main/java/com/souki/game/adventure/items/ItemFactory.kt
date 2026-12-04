package com.souki.game.adventure.items

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.OrderedMap
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.items.Item.ItemTypeID
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8
import kotlinx.serialization.builtins.ListSerializer

// Loads the crafting recipes and the chest contents, and answers the two questions the inventory asks:
// what does this item look like, and what do these two items make together.
class ItemFactory private constructor() {

    // gdx used an OrderedMap keyed by ItemTypeID; a LinkedHashMap keeps the same iteration order, which
    // the recipes rely on when the same pair appears twice in the file.
    private val mCombinaisonList: OrderedMap<ItemTypeID, OrderedMap<ItemTypeID, ItemCombinaison>> =
        OrderedMap()

    // Plain map since wave 10 (single render thread — see AudioManager's note).
    private val chestList: MutableMap<String, Chest> = mutableMapOf()

    companion object {
        private const val ITEM_COMBINAISON_FILE = "data/items/item_combinaisons.json"
        private const val CHEST_FILE = "data/items/chest.json"

        private var _instance: ItemFactory? = null

        @JvmStatic
        fun getInstance(): ItemFactory {
            return _instance ?: ItemFactory().also { _instance = it }
        }
    }

    init {
        // Both files are bare arrays, so the element type is wrapped in a ListSerializer.
        // item_combinaisons.json is the one file in the game that is not valid JSON ("item1":LanternOn);
        // GameJson reads it because isLenient is on.
        val combList = GameJson.decodeFromString(
            ListSerializer(ItemCombinaison.serializer()),
            Gdx.files.internal(ITEM_COMBINAISON_FILE).readUtf8()
        )
        for (itemComb in combList) {
            addItemCombinaison(itemComb)
        }

        val loadedChests = GameJson.decodeFromString(
            ListSerializer(Chest.serializer()),
            Gdx.files.internal(CHEST_FILE).readUtf8()
        )
        for (chest in loadedChests) {
            chest.id?.let { id -> chestList[id] = chest }
        }
    }

    fun getInventoryItem(inventoryItemType: Item.ItemTypeID): Item {
        val item = Item(inventoryItemType)
        item.itemShortDescription =
            AssetsUtility.getString("itemDesc_" + item.itemTypeID)
        // !! on the second read: the Java called .toString() on the getter result, which threw on a
        // null id, while the string concatenation above went through String.valueOf and printed
        // "null". Kotlin's nullable-aware concat would print "null" in both places, so only this one
        // needs the assert to keep the original failure point.
        item.textureRegion =
            AssetsUtility.ITEMS_TEXTUREATLAS.findRegion(item.itemTypeID!!.toString())
        return item
    }

    // Null id → null chest: the Hashtable threw a NullPointerException on a null key, the typed map
    // makes it a plain miss, which is what every caller was doing anyway (they null-check the result).
    fun getChest(aChestId: String?): Chest? = aChestId?.let { chestList[it] }

    // A recipe works in either order, so it is filed under both items. The existing entry wins: the
    // file lists a pair once, and a second listing is a mistake rather than an override.
    fun addItemCombinaison(aItemComb: ItemCombinaison) {
        val item1 = aItemComb.item1 ?: return
        val item2 = aItemComb.item2 ?: return

        var entry1 = mCombinaisonList.get(item1)
        if (entry1 == null) {
            entry1 = OrderedMap()
            entry1.put(item2, aItemComb)
            mCombinaisonList.put(item1, entry1)
        } else if (!entry1.containsKey(item2)) {
            entry1.put(item2, aItemComb)
        }

        var entry2 = mCombinaisonList.get(item2)
        if (entry2 == null) {
            entry2 = OrderedMap()
            entry2.put(item1, aItemComb)
            mCombinaisonList.put(item2, entry2)
        } else if (!entry2.containsKey(item1)) {
            entry2.put(item1, aItemComb)
        }
    }

    fun getItemCombinaison(item1: ItemTypeID?, item2: ItemTypeID?): ItemCombinaison? {
        if (item1 == null || item2 == null) return null

        var firstKey = item1
        var secondKey = item2
        var row = mCombinaisonList.get(firstKey)
        if (row == null) {
            firstKey = item2
            secondKey = item1
            row = mCombinaisonList.get(firstKey)
        }
        if (row == null) return null

        return row.get(secondKey)
    }
}
