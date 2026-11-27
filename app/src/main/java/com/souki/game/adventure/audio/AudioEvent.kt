package com.souki.game.adventure.audio

/**
 * Created by vincent on 17/03/2017.
 */

class AudioEvent(
    // Constructor properties: the Java accessors getAudioFile()/getType() are what every caller uses
    // (Interaction.java, GameMap.java), and Kotlin generates exactly those names from `mAudioFile`
    // and `mType`. They stay vals — nothing outside ever wrote them.
    // Declaration order matches the Java constructor signature, (Type aType, String aFile).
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
