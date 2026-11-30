package com.souki.game.adventure.interactions

import com.badlogic.gdx.maps.MapProperties
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.box2d.CircleShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.dialogs.DialogsManager
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.items.Chest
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
    aMap: GameMap?
) : Interaction(aDef, x, y, aMapping, aProperties, aMap) {

    // Declared before the init block on purpose: initialize() below is overridden and writes
    // mRequiredItem, and a property declared after an init block would have its own initialiser run
    // last and wipe that value.
    protected var mIsOpen: Boolean = false
    protected var mChest: Chest?
    protected var mRequiredItem: String? = null
    protected var mPersistentRequiredItem: String? = null

    init {
        mType = IInteraction.Type.CHEST
        initialize(x, y, aMapping)
        mChest = ItemFactory.getInstance().getChest(aMap!!.mapName + "_" + getId())
    }

    override fun initialize(x: Float, y: Float, aMapping: InteractionMapping) {
        super.initialize(x, y, aMapping)
        mRequiredItem = mProperties["requiredItem"] as String?
        mPersistentRequiredItem = mProperties["persistentRequiredItem"] as String?
    }

    override fun restoreFromPersistence(aGameSession: GameSession) {
        val isOpen = aGameSession.get<SessionValue.BoolValue>(mMap?.mapName, getId(), KEY_IS_OPEN)?.value
        if (isOpen != null && isOpen) {
            mIsOpen = true
            setState("OPEN")
        } else {
            mIsOpen = false
            setState("CLOSED")
        }
    }

    override fun saveInPersistence(aGameSession: GameSession): GameSession {
        aGameSession.put(mMap!!.mapName, mId!!, KEY_IS_OPEN, SessionValue.BoolValue(mIsOpen))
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
            val radius = /*isClickable() ? 1F :*/ 0.5f
            shapeCollision.setRadius(radius)
            mShapeCollision = shapeCollision
            // !! : the Java returned the field it had just assigned; the local and the field are the
            // same object, and the base signature is non-null.
            return mShapeCollision!!
        }
    }

    override fun createShapeInteraction(): Shape<*> {
        if (isRendable()) {
            return super.createShapeInteraction()
        }
        val shapeInteraction = CircleShape()
        shapeInteraction.setY(0f)
        shapeInteraction.setX(0f)
        shapeInteraction.setRadius(1f)
        mShapeInteraction = shapeInteraction
        return mShapeInteraction!!
    }

    override fun hasCollisionInteraction(aEntity: CollisionInteractionComponent): Boolean =
        !mIsOpen && aEntity.mInteraction!!.getType() == IInteraction.Type.HERO

    override fun hasTouchInteraction(x: Float, y: Float): Boolean =
        getShapeInteraction()!!.getBounds().contains(x, y) && !mIsOpen

    override fun onTouchInteraction() {
        val needItem = mRequiredItem != null && mRequiredItem!!.isNotEmpty()
        val needPersistentItem = mPersistentRequiredItem != null && mPersistentRequiredItem!!.isNotEmpty()
        var item: Item? = null
        if (needItem) {
            val items = mMap!!.getPlayer()!!.getItemsInventoryById(mRequiredItem)
            if (items.size > 0) {
                item = items[0]
            }
        }
        var persistentItem: Item? = null
        if (needPersistentItem) {
            val persistentItems = mMap!!.getPlayer()!!.getItemsInventoryById(mPersistentRequiredItem)
            if (persistentItems.size > 0) {
                persistentItem = persistentItems[0]
            }
        }
        if (needPersistentItem && persistentItem == null) {
            showMissingKeyDialog(mPersistentRequiredItem!!)
            return
        }
        if (needItem && item == null) {
            showMissingKeyDialog(mRequiredItem!!)
            return
        }

        if (needItem) {
            mMap!!.getPlayer()!!.removeItem(item)
        }
        mIsOpen = true
        setState("OPEN")

        // mChest!!.items!! : a chest id matching no entry of chest.json left the Java with a null chest
        // and its for-loop over getItems() threw the NPE at this same point. Kept loud.
        for (itemId in mChest!!.items!!) {
            val foundItem = ItemFactory.getInstance()
                .getInventoryItem(Item.ItemTypeID.valueOf(itemId))
            // mMap.getPlayer().onItemFound(item);
            EventDispatcher.getInstance().onItemFound(foundItem)
            AudioManager.getInstance().onAudioEvent(AudioManager.ITEM_FOUND_SOUND)
        }

        if (getPersistence() != IInteraction.Persistence.NONE) {
            saveInPersistence()
        }
    }

    // The two branches of the Java were the same block with a different item id, so they are one
    // function now: "you need <item> here". The key's short description is appended to the first
    // phrase of the needKey dialog, in place, on the cloned dialog.
    private fun showMissingKeyDialog(requiredItemId: String) {
        val needDialog = DialogsManager.getInstance().getDialog("needKey")!!.clone()
        val step = needDialog.dialogs!![0]
        var msg = step.phrases!![0]
        msg += " " + ItemFactory.getInstance()
            .getInventoryItem(Item.ItemTypeID.valueOf(requiredItemId)).itemShortDescription
        step.phrases!![0] = msg
        EventDispatcher.getInstance().onStartDialog(needDialog)
    }

    companion object {
        private const val KEY_IS_OPEN = "is_open"
    }
}
