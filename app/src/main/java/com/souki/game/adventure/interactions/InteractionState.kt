package com.souki.game.adventure.interactions

import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.serialization.FlexBooleanSerializer
import com.souki.game.adventure.serialization.FlexIntSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Created by vincent on 08/02/2017.
 */

// One named animation of an InteractionDef: its frames, how fast they play, and whether they loop.
// Loaded from the "states" array of data/interactions/<template>.json.
//
// name/isLooping/fps/frames stayed @JvmField because Interaction, AnimatedImage, InteractionActivator and
// the monsters read them directly (state.name, mCurrentState.name, mDef.states.get(0).name) while those
// files were Java. All of them are Kotlin now (waves 6 and 7), so the annotation no longer guards a Java
// field access and wave 9 can drop it after re-checking the JSON keys. No getter is written by hand for
// the same reason gdx worked in the first place: the property carries the JSON name.
//
// Both primitives are quoted in the data — "fps":"0", "isLooping":"true" (template.json,
// monster_slime.json, interaction_null.json) — hence the Flex* serializers.
//
// The two runtime fields are @Transient. gdx never read them and they cannot be serialised; a
// @Transient without a default would keep its zero value and report itself as initialised.
//
// The Animation is raw, exactly as the Java field was (`private Animation mAnimation`), so that
// getKeyFrame() hands back the Object the existing cast to AtlasRegion expects.
@Serializable
class InteractionState {

    companion object {
        const val STATE_MOVE_LEFT = "MOVE_LEFT"
        const val STATE_MOVE_LEFT_UP = "MOVE_LEFT_UP"
        const val STATE_MOVE_LEFT_DOWN = "MOVE_LEFT_DOWN"
        const val STATE_MOVE_RIGHT = "MOVE_RIGHT"
        const val STATE_MOVE_RIGHT_UP = "MOVE_RIGHT_UP"
        const val STATE_MOVE_RIGHT_DOWN = "MOVE_RIGHT_DOWN"
        const val STATE_MOVE_DOWN = "MOVE_DOWN"
        const val STATE_MOVE_UP = "MOVE_UP"
        const val STATE_FROZEN = "FROZEN"
        const val STATE_BURNING = "BURNING"
        const val STATE_IDLE = "IDLE"
        const val STATE_ACTIVATED = "ACTIVATED"
        const val STATE_OPEN = "OPEN"
        const val STATE_EXPLODE = "EXPLODE"
    }

    @JvmField
    var name: String? = null

    @JvmField
    @Serializable(with = FlexBooleanSerializer::class)
    var isLooping: Boolean = false

    @JvmField
    @Serializable(with = FlexIntSerializer::class)
    var fps: Int = 0

    @JvmField
    var frames: ArrayList<String>? = null

    @Transient
    private var mAnimation: Animation<*>? = null

    @Transient
    private var mFixRegion: TextureAtlas.AtlasRegion? = null

    fun init(aAtlas: TextureAtlas) {
        val frames = frames ?: return
        if (frames.size <= 0) return

        if (fps == 0 || frames.size == 1) {
            mFixRegion = aAtlas.findRegion(frames[0])
        } else {
            val regions = Array<TextureAtlas.AtlasRegion>()
            for (key in frames) {
                val reg = aAtlas.findRegion(key)
                if (reg != null) {
                    regions.add(reg)
                }
            }

            val animation = Animation(1F / fps.toFloat(), regions)
            animation.setPlayMode(if (isLooping) Animation.PlayMode.LOOP else Animation.PlayMode.NORMAL)
            mAnimation = animation
        }
    }

    fun getTextureRegion(aTime: Float): TextureAtlas.AtlasRegion? {
        val fixRegion = mFixRegion
        if (fixRegion != null) {
            return fixRegion
        } else if (mAnimation != null) {
            return mAnimation!!.getKeyFrame(aTime, true) as TextureAtlas.AtlasRegion?
        }
        return null
    }

    fun isCompleted(stateTime: Float): Boolean {
        if (mFixRegion != null && isLooping) {
            return false
        } else if (mAnimation != null) {
            return mAnimation!!.isAnimationFinished(stateTime)
        }
        return true
    }
}
