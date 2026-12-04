package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.box2d.CircleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.dialogs.DialogsManager
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.items.Chest
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.SessionValue

// A treasure chest: opened by touching it (or tapping, when clickable), optionally only with a key —
// a key that is either consumed (requiredItem) or merely needed in the inventory
// (persistentRequiredItem). Its contents come from data/items/chest.json under "<map>_<objectId>".
//
// mChest is assigned in the constructor *after* initialize(), exactly as the Java did: initialize
// restores persistence, which never touches the contents, so the order only matters for readability.
class InteractionChest(
    aDef: InteractionDef,
    x: Float,
    y: Float,
    aMapping: InteractionMapping,
    aProperties: MapProperties?,
    aMap: GameMap
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    // Declared before the init block on purpose: initialize() below is overridden and writes
    // mRequiredItem, and a property declared after an init block would have its own initialiser run
    // last and wipe that value.
    protected var mIsOpen: Boolean = false
    protected var mChest: Chest?
    protected var mRequiredItem: String? = null
    protected var mPersistentRequiredItem: String? = null

    init {
        type = IInteraction.Type.CHEST
        initialize(x, y, aMapping)
        mChest = ItemFactory.getChest(aMap.mapName + "_" + id)
    }

    override fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        super.initialize(x, y, aMapping)
        mRequiredItem = properties["requiredItem"] as String?
        mPersistentRequiredItem = properties["persistentRequiredItem"] as String?
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val isOpen = aGameSession.get<SessionValue.BoolValue>(map.mapName, id, KEY_IS_OPEN)?.value
        if (isOpen != null && isOpen) {
            mIsOpen = true
            setState("OPEN")
        } else {
            mIsOpen = false
            setState("CLOSED")
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        aGameSession.put(map.mapName, id, KEY_IS_OPEN, SessionValue.BoolValue(mIsOpen))
        return aGameSession
    }

    // A chest with no sprite still has to be walkable-up-to, so it gets a small circle instead of the
    // rectangle derived from the frame.
    override fun createShapeCollision(): Shape<*> {
        if (isRendable()) {
            return super.createShapeCollision()
        } else {
            val shapeCollision = CircleShape()
            shapeCollision.setY(0f)
            shapeCollision.setX(0f)
            val radius = /*isClickable ? 1F :*/ 0.5f
            shapeCollision.setRadius(radius)
            // The Java assigned the mShapeCollision field here on top of returning the shape; the base
            // init already stores the return value in the property, so the assignment is gone and the
            // local — non-null, unlike the property — is returned directly.
            return shapeCollision
        }
    }

    override fun createShapeInteraction(): Shape<*> {
        if (isRendable()) {
            return super.createShapeInteraction()
        }
        val interactionShape = CircleShape()
        interactionShape.setY(0f)
        interactionShape.setX(0f)
        interactionShape.setRadius(1f)
        return interactionShape
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        !mIsOpen && aEntity.mInteraction.type == IInteraction.Type.HERO

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        shapeInteraction.getBounds().contains(x, y) && !mIsOpen

    override fun onTouchInteraction() {
        // Locals for the two key ids: isNullOrEmpty then gives the need flags and the smart cast the
        // `mX != null && mX!!.isNotEmpty()` pairs were spelling.
        val requiredItem = mRequiredItem
        val persistentRequiredItem = mPersistentRequiredItem
        val needItem = !requiredItem.isNullOrEmpty()
        val needPersistentItem = !persistentRequiredItem.isNullOrEmpty()
        // No player means no key in any inventory, which the branches below already handle by showing
        // the "you need the key" dialog; the Java's getPlayer()!! was an NPE for that moment.
        val player = map.getPlayer()
        var item: Item? = null
        if (needItem) {
            val items = player?.getItemsInventoryById(requiredItem) ?: Array()
            if (items.size > 0) {
                item = items[0]
            }
        }
        var persistentItem: Item? = null
        if (needPersistentItem) {
            val persistentItems = player?.getItemsInventoryById(persistentRequiredItem) ?: Array()
            if (persistentItems.size > 0) {
                persistentItem = persistentItems[0]
            }
        }
        if (needPersistentItem && persistentItem == null) {
            showMissingKeyDialog(persistentRequiredItem)
            return
        }
        if (needItem && item == null) {
            showMissingKeyDialog(requiredItem)
            return
        }

        if (needItem) {
            player?.removeItem(item)
        }
        mIsOpen = true
        setState("OPEN")

        // mChest!!.items!! : a chest id matching no entry of chest.json left the Java with a null chest
        // and its for-loop over getItems() threw the NPE at this same point. Kept loud.
        for (itemId in mChest!!.items!!) {
            val foundItem = ItemFactory
                .getInventoryItem(Item.ItemTypeID.valueOf(itemId))
            // map.getPlayer().onItemFound(item);
            EventDispatcher.onItemFound(foundItem)
            AudioManager.onAudioEvent(AudioManager.ITEM_FOUND_SOUND)
        }

        if (persistence != IInteraction.Persistence.NONE) {
            saveInPersistence()
        }
    }

    // The two branches of the Java were the same block with a different item id, so they are one
    // function now: "you need <item> here". The key's short description is appended to the first
    // phrase of the needKey dialog, in place, on the cloned dialog.
    private fun showMissingKeyDialog(requiredItemId: String) {
        // The needKey dialog, its single step and its single phrase all live in data/dialogs.json;
        // each `?: return` stands where the Java dereferenced that static shape blind.
        val baseDialog = DialogsManager.getDialog("needKey") ?: return
        val needDialog = baseDialog.clone()
        val step = needDialog.dialogs?.getOrNull(0) ?: return
        val msg = step.phrases?.getOrNull(0) ?: return
        step.phrases?.set(0, msg + " " + ItemFactory
            .getInventoryItem(Item.ItemTypeID.valueOf(requiredItemId)).itemShortDescription)
        EventDispatcher.onStartDialog(needDialog)
    }

    companion object {
        private const val KEY_IS_OPEN = "is_open"
    }
}
