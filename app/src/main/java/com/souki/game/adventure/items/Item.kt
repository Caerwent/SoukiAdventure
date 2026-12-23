package com.souki.game.adventure.items

import com.badlogic.gdx.graphics.g2d.TextureRegion

/**
 * Created by gwalarn on 27/11/16.
 */

// Not @Serializable, and no JSON key to honour: nothing reads this class from a file. ItemFactory
// builds it in code from an ItemTypeID (chest contents and recipes are read as Chest/ItemCombinaison,
// which hold item *names*), and Profile persists the inventory as a list of names. So the properties
// carry plain Kotlin names and the generated itemTypeID()/textureRegion()-style accessors come from
// them.
class Item {

    // Nullable: the no-arg and the ItemTypeID constructors both leave itemShortDescription (and the
    // texture region) null, and ItemFactory fills them in afterwards.
    var itemTypeID: ItemTypeID? = null

    var itemShortDescription: String? = null

    // A property rather than a hand-written pair of accessors: the region was always reached through
    // getTextureRegion()/setTextureRegion(), and the property regenerates both names.
    var textureRegion: TextureRegion? = null

    // Four constructors. Only the ItemTypeID one has a caller (ItemFactory.getInventoryItem); the
    // others are unused but kept so the class keeps the shape the rest of the game was written against.
    constructor()

    constructor(textureRegion: TextureRegion?, itemTypeID: ItemTypeID?) {
        this.textureRegion = textureRegion
        this.itemTypeID = itemTypeID
    }

    constructor(itemTypeID: ItemTypeID?) {
        this.itemTypeID = itemTypeID
    }

    // Note what this copy does NOT carry: the texture region. Only the id and the description are
    // copied, so a copied Item has a null region and would draw nothing.
    constructor(inventoryItem: Item) {
        itemTypeID = inventoryItem.itemTypeID
        itemShortDescription = inventoryItem.itemShortDescription
    }

    // Kotlin's == on an enum is a reference test, and it is null-safe on both sides — itemTypeID is
    // nullable, so a null id compares equal only to another null rather than throwing.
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
