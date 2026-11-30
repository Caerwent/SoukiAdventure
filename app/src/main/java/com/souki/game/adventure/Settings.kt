package com.souki.game.adventure

import kotlinx.serialization.Serializable

// Player preferences, persisted as settings.json.
//
// The four settings stay real fields (@JvmField). They were read and written as fields all over the Java
// side; wave 7 turned SettingsScreen and AboutScreen into Kotlin, which reaches them through the
// generated accessors either way, and the one caller that still needs them as real fields is
// AssetsUtility.java (`getSettings().language = locale.getLanguage()`). Dropping the annotation is wave
// 9's, and has to keep that assignment compiling.
//
// The names are unchanged from the old gdx format on purpose; this file is the one save the app
// re-reads after an upgrade, and Settings is small enough to be worth keeping compatible.
@Serializable
class Settings {

    @JvmField
    var musicVolume: Float = 100F

    @JvmField
    var musicActivated: Boolean = true

    @JvmField
    var language: String? = null

    @JvmField
    var countryCode: String? = null

    companion object {

        // Referenced from six Java files through `import static ... Settings.TARGET_WIDTH`, and used
        // in arithmetic; const val keeps them as real static fields, so those imports are untouched.
        const val TARGET_WIDTH = 800
        const val TARGET_HEIGHT = 480
        const val ASPECT_RATIO = TARGET_WIDTH.toFloat() / TARGET_HEIGHT.toFloat()
    }

    @Serializable
    enum class SupportedLanguages(private val value: String) {
        FR("fr"),
        EN("en");

        fun getValue(): String = value
    }
}
