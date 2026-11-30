package com.souki.game.adventure.gui

import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.souki.game.adventure.interactions.InteractionState

/**
 * Created by vincent on 24/01/2018.
 */
class AnimatedImage : Image() {

    // Dead in the Java too (a `private float stateTime = 0` nothing ever read), kept so the field list
    // of the original stays reviewable; wave 9 can drop it.
    @Suppress("unused")
    private var stateTime = 0f

    // Public field with the Java name: it is a plain slot the panels write, and @JvmField keeps it a
    // field rather than hiding it behind accessors nothing uses.
    @JvmField
    var mState: InteractionState? = null

    // elapsed time
    protected var mStateTime = 0f

    fun setState(aState: InteractionState?) {
        mState = aState
        mStateTime = 0f
        showRegion(aState?.getTextureRegion(0f))
    }

    override fun act(delta: Float) {
        super.act(delta)
        mStateTime += delta
        showRegion(mState?.getTextureRegion(mStateTime))
    }

    // The two branches of setState and act were the same six lines: one drawable to create the first
    // time, one region swap afterwards, and a size that follows the region.
    private fun showRegion(region: AtlasRegion?) {
        if (region == null) return
        val current = getDrawable()
        if (current == null) {
            setDrawable(TextureRegionDrawable(region))
        } else {
            (current as TextureRegionDrawable).setRegion(region)
        }
        setSize(region.regionWidth.toFloat(), region.regionHeight.toFloat())
    }
}
