package com.souki.game.adventure.audio

/**
 * Created by vincent on 17/03/2017.
 */

interface AudioEventListener {
    // Nullable on purpose: AudioManager.onAudioEvent() starts with `if (aAudioEvent == null) return`,
    // which the Kotlin null check has to be able to express.
    fun onAudioEvent(aAudioEvent: AudioEvent?)
}
