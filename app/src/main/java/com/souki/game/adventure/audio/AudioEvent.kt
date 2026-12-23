package com.souki.game.adventure.audio

/**
 * Created by vincent on 17/03/2017.
 */

class AudioEvent(
    // Constructor properties exposed through the explicit getAudioFile()/getType() methods, which is
    // what every caller uses (AudioManager, Interaction). They stay private vals — nothing outside
    // ever wrote them.
    // Declaration order is (Type, String): every construction site passes the type first.
    private val mType: Type,
    private val mAudioFile: String
) {
    enum class Type {
        MUSIC_LOAD,
        MUSIC_PLAY_ONCE,
        MUSIC_PLAY_LOOP,
        MUSIC_STOP,
        MUSIC_STOP_ALL,
        SOUND_LOAD,
        SOUND_PLAY_ONCE,
        SOUND_PLAY_LOOP,
        SOUND_STOP
    }

    fun getAudioFile(): String {
        return mAudioFile
    }

    fun getType(): Type {
        return mType
    }
}
