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
            val effect = EffectFactory.getInstance().getEffect(effectType)
            val slot = Table()
            slot.setBackground(GenericUI.getInstance().getSkin().getDrawable("window1"))
            mSlots.add(slot)
            slot.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
            slot.setSize(68f, 68f)

            if (availableEffects.contains(effectType)) {
                val img = Image(effect!!.getIcon())
                img.setAlign(Align.center)
                img.setScaling(Scaling.fit)

                slot.center().add(img).size(68f, 68f)
                slot.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        val idx = mSlots.indexOf(event!!.getListenerActor())
                        if (idx >= 0) {
                            val clickedEffect =
                                EffectFactory.getInstance().getEffect(Effect.Type.entries[idx])
                            val selectedEffectType = Profile.getInstance().selectedEffect
                            if (selectedEffectType != null) {
                                val selectedEffect =
                                    EffectFactory.getInstance().getEffect(selectedEffectType)
                                // Reference comparison, as in the Java: getEffect answers from a table
                                // keyed by type, so the two calls hand back the same instance and this
                                // is really "did I click the one already selected".
                                if (selectedEffect !== clickedEffect) {
                                    EventDispatcher.getInstance().onNewSelectedEffect(Effect.Type.entries[idx])
                                }
                            } else {
                                EventDispatcher.getInstance().onNewSelectedEffect(Effect.Type.entries[idx])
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
            if (mSelectedItem != null) {
                mSelectedItem!!.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
            }
            mSelectedItem = mSlots[idx]
            mSelectedItem!!.setColor(GenericUI.getInstance().getSkin().getColor("background-color-2"))

            mDetails.setText(EffectFactory.getInstance().getEffect(Effect.Type.entries[idx])!!.description)
        }
    }
}
