package com.souki.game.adventure.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.persistence.PersistenceProvider

import java.util.Hashtable

// PersistenceProvider.getSettings() is a Kotlin property (@get:JvmName) returning Settings?, and
// Settings' fields are @JvmField vars, so from Kotlin they are read as properties. The Java code read
// them as `getSettings().musicActivated` with no null test; the `?:` below keeps that behaviour while
// satisfying the compiler.
private val PersistenceProvider.musicActivated: Boolean
    get() = settings?.musicActivated == true

private val PersistenceProvider.musicVolume: Float
    get() = settings?.musicVolume ?: 0f

/**
 * Created by vincent on 17/03/2017.
 */

class AudioManager private constructor() : AudioEventListener {

    // Hashtable, not HashMap: kept exactly as in Java.
    private val mQueuedMusic: Hashtable<String, Music> = Hashtable<String, Music>()
    private val mQueuedSounds: Hashtable<String, Sound> = Hashtable<String, Sound>()

    init {
        onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_LOAD, "item_found.mp3"))
        onAudioEvent(AudioEvent(AudioEvent.Type.SOUND_LOAD, "menu_click.wav"))
    }

    // No threading change here: the Java class had no lock either, the instance is created lazily on
    // first use, exactly as before.
    override fun onAudioEvent(aAudioEvent: AudioEvent?) {
        if (aAudioEvent == null)
            return

        when (aAudioEvent.getType()) {
            AudioEvent.Type.MUSIC_LOAD -> {
                if (PersistenceProvider.getInstance().musicActivated) {
                    AssetsUtility.loadMusicAsset(SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
                }
            }
            AudioEvent.Type.MUSIC_PLAY_ONCE -> {
                if (PersistenceProvider.getInstance().musicActivated) {
                    playMusic(false, SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
                }
            }
            AudioEvent.Type.MUSIC_PLAY_LOOP -> {
                if (PersistenceProvider.getInstance().musicActivated) {
                    playMusic(true, SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
                }
            }
            AudioEvent.Type.MUSIC_STOP -> {
                val music = mQueuedMusic[SOUND_ROOT_PATH + aAudioEvent.getAudioFile()]
                if (music != null) {
                    music.stop()
                }
            }
            AudioEvent.Type.MUSIC_STOP_ALL -> {
                for (musicStop in mQueuedMusic.values) {
                    musicStop.stop()
                }
            }
            AudioEvent.Type.SOUND_LOAD ->
                AssetsUtility.loadSoundAsset(SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
            AudioEvent.Type.SOUND_PLAY_LOOP ->
                playSound(true, SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
            AudioEvent.Type.SOUND_PLAY_ONCE ->
                playSound(false, SOUND_ROOT_PATH + aAudioEvent.getAudioFile())
            AudioEvent.Type.SOUND_STOP -> {
                val sound = mQueuedSounds[SOUND_ROOT_PATH + aAudioEvent.getAudioFile()]
                if (sound != null) {
                    sound.stop()
                }
            }
            else -> {
                // Java had a `default: break;` arm.
            }
        }
    }

    private fun playMusic(isLooping: Boolean, fullFilePath: String): Music? {

        var music = mQueuedMusic[fullFilePath]
        if (music != null) {
            music.setLooping(isLooping)
            music.setVolume(PersistenceProvider.getInstance().musicVolume)
            music.play()
        } else if (AssetsUtility.isAssetLoaded(fullFilePath)) {
            // !! : getMusicAsset returns null when the path is not loaded, which the branch above just
            // ruled out. The Java relied on the same guarantee and would have thrown here — the asset
            // manager answering false to isLoaded and null to get in the same call is the only way in.
            music = AssetsUtility.getMusicAsset(fullFilePath)!!
            music.setLooping(isLooping)
            music.setVolume(PersistenceProvider.getInstance().musicVolume)
            music.play()
            mQueuedMusic.put(fullFilePath, music)
        } else {
            Gdx.app.debug(TAG, "Music not loaded")
            return null
        }
        return music
    }

    private fun playSound(isLooping: Boolean, fullFilePath: String): Sound? {
        var sound = mQueuedSounds[fullFilePath]
        if (sound != null) {
            val soundId = sound.play()
            sound.setLooping(soundId, isLooping)
        } else if (AssetsUtility.isAssetLoaded(fullFilePath)) {
            sound = AssetsUtility.getSoundAsset(fullFilePath)!!
            val soundId = sound.play()
            sound.setLooping(soundId, isLooping)
            mQueuedSounds.put(fullFilePath, sound)
        } else {
            Gdx.app.debug(TAG, "Sound not loaded")
            return null
        }
        return sound
    }

    fun dispose() {
        for (music in mQueuedMusic.values) {
            music.dispose()
        }

        for (sound in mQueuedSounds.values) {
            sound.dispose()
        }
    }

    companion object {
        private val TAG: String = AudioManager::class.java.simpleName

        private const val SOUND_ROOT_PATH = "data/sounds/"

        // Not `const val`: AudioEvent is not a compile-time constant, so these must be real static
        // fields, hence @JvmField. The old comment justified the annotation by "seven Java files" reading
        // them — those callers (the screens, InteractionChest, InteractionHero) are all Kotlin now, and a
        // Kotlin `val` in a companion is reached by the same AudioManager.UI_CLIC_SOUND spelling, so the
        // annotation is now about the non-const requirement rather than any cross-language field access.
        @JvmField
        val ITEM_FOUND_SOUND = AudioEvent(AudioEvent.Type.SOUND_PLAY_ONCE, "item_found.mp3")

        @JvmField
        val UI_CLIC_SOUND = AudioEvent(AudioEvent.Type.SOUND_PLAY_ONCE, "menu_click.wav")

        private var sInstance: AudioManager? = null

        @JvmStatic
        fun getInstance(): AudioManager {
            var instance = sInstance
            if (instance == null) {
                instance = AudioManager()
                sInstance = instance
            }

            return instance
        }
    }
}
