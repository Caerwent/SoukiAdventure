package com.souki.game.adventure

import kotlinx.serialization.Serializable

// Player preferences, persisted as settings.json.
//
// The four settings are plain Kotlin properties, with no @JvmField. The four keys are pinned by
// SaveRoundTripTest.settingsKeepTheirFourKeysWithoutJvmField rather than by eye: whether kotlinx still
// writes them without a backing field is not something the compiler checks.
//
// The names match the settings.json keys on purpose; Settings is small enough to be worth keeping
// compatible across upgrades.
@Serializable
class Settings {

    var musicVolume: Float = 100F

    var musicActivated: Boolean = true

    var language: String? = null

    var countryCode: String? = null

    companion object {

        // const val because these are compile-time constants used in arithmetic all over gui/ and
        // screens/ (24 sites); the const stays for the compile-time inlining.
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
