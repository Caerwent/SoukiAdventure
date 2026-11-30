package com.souki.game.adventure.gui.challenge

import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.effects.EffectFactory
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by vincent on 12/05/2017.
 */
class MiniEffects : Table() {

    private val mSlots = ArrayList<Table>()
    private val mEffects = ArrayList<Effect.Type>()

    init {
        init()
    }

    private fun init() {
        setSkin(GenericUI.getInstance().getSkin())
        update()
    }

    fun update() {
        mSlots.clear()
        mEffects.clear()
        clear()

        // The Java tested availableEffects for null; Profile keeps it as a non-nullable ArrayList that
        // kotlinx fills with an empty list, so the test could never fire.
        val availableEffects = Profile.getInstance().availableEffects
        for (effectType in Effect.Type.entries) {
            val effect = EffectFactory.getInstance().getEffect(effectType)

            val slot = Table()
            slot.setBackground(GenericUI.getInstance().getSkin().getDrawable("window1"))
            mSlots.add(slot)
            slot.setColor(GenericUI.getInstance().getSkin().getColor("background-color-1"))
            slot.setSize(64f, 64f)
            mEffects.add(effectType)

            if (availableEffects.contains(effectType)) {
                val img = Image(effect!!.getIcon())
                img.setAlign(Align.center)
                img.setScaling(Scaling.fit)

                slot.center().add(img).size(64f, 64f)
                slot.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        val idx = mSlots.indexOf(event!!.getListenerActor())
                        if (idx >= 0) {
                            EventDispatcher.getInstance().onNewSelectedEffect(mEffects[idx])
                        }
                    }
                })
            }
            slot.row()

            left().add(slot)
        }
    }
}
