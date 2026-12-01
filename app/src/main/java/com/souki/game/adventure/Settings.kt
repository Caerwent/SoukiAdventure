package com.souki.game.adventure

import kotlinx.serialization.Serializable

// Player preferences, persisted as settings.json.
//
// The four settings are plain Kotlin properties. They stayed real fields (@JvmField) through waves 2 to 7
// because Java callers reached them as fields — the last was AssetsUtility's
// `getSettings().language = locale.getLanguage()`, and wave 8 converted that file, so the annotation was
// guarding nothing by then. The four keys are pinned by SaveRoundTripTest.settingsKeepTheirFourKeysWithoutJvmField
// rather than by eye: whether kotlinx still writes them without a backing Java field is not something the
// compiler checks, and the same question sank Chest in wave 3.
//
// The names are unchanged from the old gdx format on purpose; this file is the one save the app
// re-reads after an upgrade, and Settings is small enough to be worth keeping compatible.
@Serializable
class Settings {

    var musicVolume: Float = 100F

    var musicActivated: Boolean = true

    var language: String? = null

    var countryCode: String? = null

    companion object {

        // const val because these are compile-time constants used in arithmetic all over gui/ and
        // screens/ (24 sites). The wave 2 comment justified them by six `import static` Java files; those
        // are all Kotlin now, and const val stays for the inlining rather than for any Java import.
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
