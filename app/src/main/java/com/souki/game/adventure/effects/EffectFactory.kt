package com.souki.game.adventure.effects

import com.badlogic.gdx.Gdx
import com.souki.game.adventure.audio.AudioEvent
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.serialization.GameJson
import com.souki.game.adventure.serialization.readUtf8
import kotlinx.serialization.builtins.ListSerializer

// Loads data/effects/effects.json once and hands out spell effects.
//
// The templates are shared: getEffect returns the loaded instance (read-only uses: id, duration,
// description), while getNewInstanceEffect clones it for anything that animates, because an animating
// effect keeps its own atlas and playback state.
class EffectFactory private constructor() {

    private val mEffectList: HashMap<Effect.Type, Effect> = HashMap()

    companion object {
        private const val EFFECTS_FILE = "data/effects/effects.json"

        private var sInstance: EffectFactory? = null

        @JvmStatic
        fun getInstance(): EffectFactory {
            return sInstance ?: EffectFactory().also { sInstance = it }
        }
    }

    init {
        val list = GameJson.decodeFromString(
            ListSerializer(Effect.serializer()),
            Gdx.files.internal(EFFECTS_FILE).readUtf8()
        )
        for (effect in list) {
            effect.init()
            effect.id?.let { id -> mEffectList.put(id, effect) }
            effect.sound?.takeIf { it.isNotEmpty() }?.let { sound ->
                AudioManager.getInstance().onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_LOAD, sound))
            }
        }
    }

    fun getEffect(aId: Effect.Type?): Effect? = mEffectList[aId]

    fun getNewInstanceEffect(aId: Effect.Type?): Effect = mEffectList[aId]!!.clone()
}
