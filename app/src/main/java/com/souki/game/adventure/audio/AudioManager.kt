package com.souki.game.adventure.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.persistence.PersistenceProvider

// PersistenceProvider.settings is a nullable Kotlin property, so every read below has to handle the
// null. The original callers tested none of them; the `?:` keeps that behaviour while satisfying the
// compiler.
private val PersistenceProvider.musicActivated: Boolean
    get() = settings?.musicActivated == true

private val PersistenceProvider.musicVolume: Float
    get() = settings?.musicVolume ?: 0f

/**
 * Created by vincent on 17/03/2017.
 */

class AudioManager private constructor() : AudioEventListener {

    // Plain maps since wave 10: the whole game runs on the render thread (no Thread/Executor/
    // postRunnable anywhere in app/src/main), and libGDX audio callbacks are delivered on that same
    // thread — Hashtable's internal locking protected nothing.
    private val queuedMusic: MutableMap<String, Music> = mutableMapOf()
    private val queuedSounds: MutableMap<String, Sound> = mutableMapOf()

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
                val music = queuedMusic[SOUND_ROOT_PATH + aAudioEvent.getAudioFile()]
                if (music != null) {
                    music.stop()
                }
            }
            AudioEvent.Type.MUSIC_STOP_ALL -> {
                for (musicStop in queuedMusic.values) {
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
                val sound = queuedSounds[SOUND_ROOT_PATH + aAudioEvent.getAudioFile()]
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

        var music = queuedMusic[fullFilePath]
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
            queuedMusic[fullFilePath] = music
        } else {
            Gdx.app.debug(TAG, "Music not loaded")
            return null
        }
        return music
    }

    private fun playSound(isLooping: Boolean, fullFilePath: String): Sound? {
        var sound = queuedSounds[fullFilePath]
        if (sound != null) {
            val soundId = sound.play()
            sound.setLooping(soundId, isLooping)
        } else if (AssetsUtility.isAssetLoaded(fullFilePath)) {
            sound = AssetsUtility.getSoundAsset(fullFilePath)!!
            val soundId = sound.play()
            sound.setLooping(soundId, isLooping)
            queuedSounds[fullFilePath] = sound
        } else {
            Gdx.app.debug(TAG, "Sound not loaded")
            return null
        }
        return sound
    }

    fun dispose() {
        for (music in queuedMusic.values) {
            music.dispose()
        }

        for (sound in queuedSounds.values) {
            sound.dispose()
        }
    }

    companion object {
        private val TAG: String = AudioManager::class.java.simpleName

        private const val SOUND_ROOT_PATH = "data/sounds/"

        // Not `const val`: AudioEvent is not a compile-time constant, so these have to be initialised
        // at class-load time.
        val ITEM_FOUND_SOUND = AudioEvent(AudioEvent.Type.SOUND_PLAY_ONCE, "item_found.mp3")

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
