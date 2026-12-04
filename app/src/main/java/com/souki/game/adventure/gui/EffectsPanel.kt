package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.Settings
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.effects.EffectFactory
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 05/03/2017.
 */
class EffectsPanel : Table() {

    private val mList = Table()
    private val mSlots = ArrayList<Table>()
    private var mSelectedItem: Table? = null

    // lateinit rather than an initialiser in place: init() below is a method, so Kotlin cannot see the
    // assignment as definite, and building it in the property would also reorder it before the mList
    // skin setup the Java did first.
    private lateinit var mDetails: InventoryDetails

    init {
        init()
    }

    private fun init() {
        mList.setSkin(GenericUI.getInstance().getSkin())
        mList.setName("Effects_Slot_Table")
        mList.padLeft(5f).padRight(10f)
        mDetails = InventoryDetails(200, (Settings.TARGET_HEIGHT - 64) / 2)
        val scrollPane = ScrollPane(mList, GenericUI.getInstance().getSkin(), "inventoryPane")
        scrollPane.setScrollingDisabled(true, false)
        scrollPane.setFadeScrollBars(false)
        scrollPane.setFlickScroll(true)
        scrollPane.setCancelTouchFocus(true)
        add(scrollPane).fillY().expand().left()

        add(mDetails).top().left()
        row()
    }

    fun update() {
        mList.clear()
        mSlots.clear()
        var idx = 0
        // Non-null: Profile.availableEffects is an ArrayList the serializer always fills, so the Java's
        // null test could never fire.
        val availableEffects = Profile.getInstance().availableEffects
        for (effectType in Effect.Type.entries) {
            val effect = EffectFactory.getEffect(effectType)
            val slot = Table()
            slot.setBackground(GenericUI.getInstance().getSkin().getDrawable("window1"))
            mSlots.add(slot)
            slot.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
            slot.setSize(68f, 68f)

            if (availableEffects.contains(effectType)) {
                // Nothing is added when the effect is unknown (the Java's effect!! was an NPE) or when a
                // known effect has no icon: the Java still added an empty 68x68 cell for that second
                // case. The slot and its listener are there either way.
                effect?.getIcon()?.let { icon ->
                    val img = Image(icon)
                    img.setAlign(Align.center)
                    img.setScaling(Scaling.fit)

                    slot.center().add(img).size(68f, 68f)
                }
                slot.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        // The event carries the slot this listener was installed on; without one there is
                        // no slot to look up, which is what the Java's event!! assumed.
                        val clickedSlot = event?.getListenerActor()
                        val idx = if (clickedSlot != null) mSlots.indexOf(clickedSlot) else -1
                        if (idx >= 0) {
                            val clickedEffect =
                                EffectFactory.getEffect(Effect.Type.entries[idx])
                            val selectedEffectType = Profile.getInstance().selectedEffect
                            if (selectedEffectType != null) {
                                val selectedEffect =
                                    EffectFactory.getEffect(selectedEffectType)
                                // Reference comparison, as in the Java: getEffect answers from a table
                                // keyed by type, so the two calls hand back the same instance and this
                                // is really "did I click the one already selected".
                                if (selectedEffect !== clickedEffect) {
                                    EventDispatcher.onNewSelectedEffect(Effect.Type.entries[idx])
                                }
                            } else {
                                EventDispatcher.onNewSelectedEffect(Effect.Type.entries[idx])
                            }
                        }
                    }
                })
            }
            slot.row()
            val selectedEffectType = Profile.getInstance().selectedEffect
            if (selectedEffectType != null && selectedEffectType == effectType) {
                setSelected(idx)
            }
            idx++

            mList.top().left().add(slot)
            mList.row()
        }
    }

    private fun setSelected(idx: Int) {
        if (idx >= 0) {
            // A local for the previously selected slot: the field is nullable, which is what the
            // `!= null` followed by `!!` spelled.
            mSelectedItem?.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
            val slot = mSlots[idx]
            mSelectedItem = slot
            slot.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))

            // An effect the factory does not know has nothing to describe (the Java's !! was an NPE).
            mDetails.setText(EffectFactory.getEffect(Effect.Type.entries[idx])?.description)
        }
    }
}
