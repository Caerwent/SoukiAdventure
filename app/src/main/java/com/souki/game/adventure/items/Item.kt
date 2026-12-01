package com.souki.game.adventure.items

import com.badlogic.gdx.graphics.g2d.TextureRegion

/**
 * Created by gwalarn on 27/11/16.
 */

// Not @Serializable, and no JSON key to honour: nothing reads this class from a file. ItemFactory
// builds it in code from an ItemTypeID (chest contents and recipes are read as Chest/ItemCombinaison,
// which hold item *names*), and Profile persists the inventory as a list of names. So the properties
// are named the Kotlin way, and the old getItemTypeID()/getTextureRegion() accessors become the
// generated ones — which is why ~25 Kotlin call sites lost their parentheses in this commit.
class Item {

    // Nullable, like the Java fields: the no-arg and the ItemTypeID constructors both leave
    // itemShortDescription (and the texture region) null, and ItemFactory fills them in afterwards.
    var itemTypeID: ItemTypeID? = null

    var itemShortDescription: String? = null

    // Renamed from mTextureRegion. The Java field was private, so no caller ever reached it as a
    // field; getTextureRegion()/setTextureRegion() were the only door, and the property regenerates both.
    var textureRegion: TextureRegion? = null

    // The four telescoping Java constructors, kept as four. Only the ItemTypeID one has a caller
    // (ItemFactory.getInventoryItem), and Item(Item) plus Item() were already unused in the Java; they
    // stay so the class keeps the shape the rest of the game was written against.
    constructor()

    constructor(textureRegion: TextureRegion?, itemTypeID: ItemTypeID?) {
        this.textureRegion = textureRegion
        this.itemTypeID = itemTypeID
    }

    constructor(itemTypeID: ItemTypeID?) {
        this.itemTypeID = itemTypeID
    }

    // Note what this copy does NOT carry: the texture region. The Java copied the id and the
    // description only, so a copied Item has a null region and would draw nothing. Reproduced.
    constructor(inventoryItem: Item) {
        itemTypeID = inventoryItem.itemTypeID
        itemShortDescription = inventoryItem.itemShortDescription
    }

    // Kotlin's == on an enum is the same reference test the Java wrote, and it is null-safe on both
    // sides where the Java threw on a null candidate.
    fun isSameItemType(candidateInventoryItem: Item): Boolean = itemTypeID == candidateInventoryItem.itemTypeID

    enum class ItemTypeID {
        Banana,
        Barrel,
        Book,
        BookDark,
        Boots,
        ChessClosed,
        ChessOpen,
        Coal,
        Compass,
        CrystalAnimBlue,
        CrystalAnimGreen,
        CrystalAnimGrey,
        CrystalAnimPink,
        CrystalAnimYellow,
        CrystalsBlue,
        CrystalsGreen,
        CrystalsPurple,
        Dagger,
        DaggerBroken,
        FoodAle,
        FoodBiscuit,
        FoodBread,
        FoodBread2,
        FoodBread3,
        FoodShank,
        GameCards,
        Gear,
        Gloves,
        GlyphGreen,
        GlyphRed,
        GlyphYellow,
        Guitar,
        Hammer,
        HammerSmall,
        Jewels,
        JewelsBlue,
        JewelsRed,
        KeyCrystal,
        KeyDark,
        KeyIron,
        KeyMoon,
        KeyRed,
        KeyRoyal,
        KeyWood,
        LanternEmpty,
        LanternFull,
        LanternOn,
        Letter,
        MachineActivator,
        Matches,
        Mirror,
        NecklaceJewelBlue,
        NecklaceJewelGreen,
        NecklaceJewelOrange,
        NecklaceJewelRed,
        Oil,
        Pick,
        PotionBlueSmall,
        PotionGreenSmall,
        PotionOrangeLarge,
        PotionRedSmall,
        PotionRounededBrown,
        PotionSilver,
        PotionTealBig,
        PotionVioletLarge,
        PotionYellowLarge,
        PotionYellowSmall,
        RingGold,
        RobeBlue,
        Scroll01,
        Scroll02,
        Scroll03,
        Scroll04,
        Scroll05,
        Scroll06,
        Scroll07,
        Scroll08,
        Scroll09,
        Scroll10,
        Scroll11,
        Scroll12,
        Scroll13,
        Scroll14,
        Scroll15,
        Scroll16,
        Stone1,
        Stone2,
        Stone3,
        Stone4,
        Stone5,
        Stone6,
        Stone7,
        Stone8,
        Stone9,
        Stone10,
        Stone11,
        Stone12,
        Stone13,
        Stone14,
        Stone15,
        Stone16,
        Shovel,
        Shovel2,
        TeddyBear,
        Torch,
        TorchFire,
        Toaster,
        VialBlue,
        VialGreen,
        VialRed,
        VialYellow
    }

    companion object {

        // Prefix, not a whole id: InventorySlotTarget does name.startsWith(HELP_PAGE_ITEM) to decide
        // whether a scroll can be read on the book.
        const val HELP_PAGE_ITEM = "Scroll"
    }
}
