package com.souki.game.adventure.persistence

import com.badlogic.gdx.Gdx
import com.souki.game.adventure.Settings
import com.souki.game.adventure.effects.Effect
import kotlinx.serialization.json.Json

// Reads and writes the two files the app keeps between runs: save.json and settings.json.
//
// Both used to go through com.badlogic.gdx.utils.Json. The codec here is kotlinx.serialization, with
// two options that replace what gdx was configured to do:
//   - ignoreUnknownKeys replaces Json.setIgnoreUnknownFields(true), so a file still loads after a
//     field is renamed or dropped by a later release.
//   - encodeDefaults keeps fields whose value equals their default. The old writer emitted every
//     field, and `musicActivated = true` or `musicVolume = 100F` would otherwise vanish from a save.
//
// The save format changed with this conversion (see Profile and GameSession), so a save.json written
// by a previous build is not readable; that is deliberate, since the old format stored JVM class names
// and read them back through Class.forName. The catch-and-delete path below is what absorbs it, so the
// player starts a new game instead of crash-looping on launch.
class PersistenceProvider private constructor() {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var mSettings: Settings? = null

    init {
        loadSettings()
    }

    // getSettings() on the Java side. Nullable exactly as before: AssetsUtility and SettingsScreen both
    // test it, and it is null when local storage is unavailable.
    @get:JvmName("getSettings")
    val settings: Settings?
        get() = mSettings

    fun saveSettings() {
        val current = mSettings ?: return
        if (!Gdx.files.isLocalStorageAvailable) return
        try {
            Gdx.files.local(SETTINGS_FILE)
                .writeString(json.encodeToString(Settings.serializer(), current), false)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadSettings() {
        if (!Gdx.files.isLocalStorageAvailable) return

        val settingsFile = Gdx.files.local(SETTINGS_FILE)
        if (!settingsFile.exists()) {
            mSettings = Settings()
            saveSettings()
            return
        }

        val loaded = try {
            json.decodeFromString(Settings.serializer(), settingsFile.readString())
        } catch (e: Exception) {
            // A file written in another format, or truncated: drop it and fall back to defaults rather
            // than crashing on launch.
            e.printStackTrace()
            null
        }
        if (loaded == null) {
            settingsFile.delete()
            mSettings = Settings()
            saveSettings()
        } else {
            mSettings = loaded
        }
    }

    fun save(aProfile: Profile?) {
        if (aProfile == null || !Gdx.files.isLocalStorageAvailable) return
        try {
            Gdx.files.local(SAVE_FILE)
                .writeString(json.encodeToString(Profile.serializer(), aProfile), false)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun hasProfile(): Boolean = Gdx.files.isLocalStorageAvailable && Gdx.files.local(SAVE_FILE).exists()

    fun loadProfile(): Profile {
        if (!Gdx.files.isLocalStorageAvailable) return Profile()

        val saveFile = Gdx.files.local(SAVE_FILE)
        if (!saveFile.exists()) {
            val fresh = Profile()
            save(fresh)
            return fresh
        }

        val loaded = try {
            json.decodeFromString(Profile.serializer(), saveFile.readString())
        } catch (e: Exception) {
            // A save written in another format, or truncated: start a new game rather than crashing on
            // launch. Profile.getInstance() requires a non-null profile, so one is always returned.
            e.printStackTrace()
            null
        }
        if (loaded == null) {
            saveFile.delete()
            val fresh = Profile()
            save(fresh)
            return fresh
        }
        return loaded
    }

    // The flush methods below ignore their arguments and simply persist the Profile singleton: Profile
    // mutated itself before calling them, exactly as it did under gdx. Their parameters move from
    // java.util.ArrayList to MutableList, per the conversion plan.
    fun saveMapProfile(aMapName: String?, aMapProfile: MapProfile?) {
        save(Profile.getInstance())
    }

    fun saveQuestProfile(aQuestId: String?, aQuestProfile: QuestProfile?) {
        save(Profile.getInstance())
    }

    fun saveInventory(aInventory: MutableList<String>?) {
        save(Profile.getInstance())
    }

    fun saveFoundScrolls(aFoundScrolls: MutableList<String>?) {
        save(Profile.getInstance())
    }

    fun saveLocationProfile(aLocationProfile: LocationProfile?) {
        save(Profile.getInstance())
    }

    fun saveSelectedEffect(aSelectedEffect: Effect.Type?) {
        save(Profile.getInstance())
    }

    fun saveEffectsList(aList: MutableList<Effect.Type>?) {
        save(Profile.getInstance())
    }

    fun saveGameSession(aGameSession: GameSession?) {
        save(Profile.getInstance())
    }

    fun savePortalCheckpoints(aPortalCheckpoints: MutableList<String>?) {
        save(Profile.getInstance())
    }

    fun saveGameMode(aGameMode: Profile.GAME_MODE?) {
        save(Profile.getInstance())
    }

    companion object {

        private const val SAVE_FILE = "save.json"
        private const val SETTINGS_FILE = "settings.json"

        private var sInstance: PersistenceProvider? = null

        @JvmStatic
        fun getInstance(): PersistenceProvider {
            var provider = sInstance
            if (provider == null) {
                provider = PersistenceProvider()
                sInstance = provider
            }
            return provider
        }

        @JvmStatic
        fun isProfileExist(): Boolean = Gdx.files.isLocalStorageAvailable && Gdx.files.local(SAVE_FILE).exists()
    }
}
