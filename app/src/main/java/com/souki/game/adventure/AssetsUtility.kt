package com.souki.game.adventure

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.assets.AssetManager
import com.badlogic.gdx.assets.loaders.I18NBundleLoader
import com.badlogic.gdx.assets.loaders.MusicLoader
import com.badlogic.gdx.assets.loaders.SoundLoader
import com.badlogic.gdx.assets.loaders.TextureAtlasLoader
import com.badlogic.gdx.assets.loaders.TextureLoader
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.maps.tiled.TiledMap
import com.badlogic.gdx.maps.tiled.TmxMapLoader
import com.badlogic.gdx.utils.I18NBundle
import com.souki.game.adventure.persistence.PersistenceProvider
import java.util.Locale

/**
 * Created by gwalarn on 27/11/16.
 */

// An object, which is what the Java `final class` of statics already was. The call syntax is
// unchanged on the Kotlin side (AssetsUtility.loadMapAsset(…) reads the same as the Java static), so
// the ~26 Kotlin callers did not move for this conversion — only for the nullability below.
//
// The function names keep their Java spelling (loadMapAsset, getMapAsset, …) rather than being
// renamed to idiomatic verbs; renaming is wave 9 work and would touch every caller twice.
object AssetsUtility {

    val assetManager = AssetManager()

    private val TAG: String = AssetsUtility::class.java.simpleName

    private val filePathResolver = InternalFileHandleResolver()

    private var stringsBundle: I18NBundle? = null

    private const val STRINGS_PATH = "strings/strings"

    // Not private: GenericUI reads it, and its comment points here to argue that the value can never
    // be null. const val keeps it a real static field as the Java `public final static String` was.
    const val UI_SKIN_PATH = "data/skins/ui.json"

    private const val ITEMS_TEXTURE_ATLAS_PATH = "data/items/items.atlas"

    // Built at class-init, exactly as the Java static initialiser did: the atlas is loaded the first
    // time anything touches this object, and ItemFactory relies on it being there.
    //
    // No @JvmField: the only caller (ItemFactory) is Kotlin, and MyGame — the last Java file that
    // could have reached it as a field — never did. The SCREAMING_SNAKE name is the Java's and stays
    // until wave 9 renames it along with the function names.
    val ITEMS_TEXTUREATLAS = TextureAtlas(ITEMS_TEXTURE_ATLAS_PATH)

    fun unloadAsset(assetFilenamePath: String?) {
        // once the asset manager is done loading
        if (assetManager.isLoaded(assetFilenamePath)) {
            assetManager.unload(assetFilenamePath)
        } else {
            Gdx.app.debug(TAG, "Asset is not loaded; Nothing to unload: $assetFilenamePath")
        }
    }

    // The three progress accessors the Java exposed for a loading screen that was never built (the
    // comments scattered through this file all say "until we add loading screen"). Public in the Java
    // too, with no caller. Kept so the surface stays reviewable; wave 9 can drop them.
    @Suppress("unused")
    fun loadCompleted(): Float {
        return assetManager.getProgress()
    }

    @Suppress("unused")
    fun numberAssetsQueued(): Int {
        return assetManager.getQueuedAssets()
    }

    @Suppress("unused")
    fun updateAssetLoading(): Boolean {
        return assetManager.update()
    }

    fun isAssetLoaded(fileName: String?): Boolean {
        return assetManager.isLoaded(fileName)
    }

    fun loadMapAsset(mapFilenamePath: String?) {
        if (mapFilenamePath == null || mapFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(mapFilenamePath)) {
            return
        }

        //load asset
        if (filePathResolver.resolve(mapFilenamePath).exists()) {
            assetManager.setLoader(TiledMap::class.java, TmxMapLoader(filePathResolver))
            /*      TmxMapLoader.Parameters params = new TmxMapLoader.Parameters();
                  params.textureMagFilter = Texture.TextureFilter.Linear;
                  params.textureMinFilter = Texture.TextureFilter.Linear;
                  _assetManager.load(mapFilenamePath, TiledMap.class, params);*/
            assetManager.load(mapFilenamePath, TiledMap::class.java)
            //Until we add loading screen, just block until we load the map
            assetManager.finishLoadingAsset<TiledMap>(mapFilenamePath)
            Gdx.app.debug(TAG, "Map loaded!: $mapFilenamePath")
        } else {
            Gdx.app.debug(TAG, "Map doesn't exist!: $mapFilenamePath")
        }
    }

    // Nullable return: the getter below logs and hands back null when the path was never loaded, and
    // GameMap tests isAssetLoaded() before asking. The Java declared TiledMap with no annotation, so
    // Kotlin callers had a platform type and could not see this.
    fun getMapAsset(mapFilenamePath: String?): TiledMap? {
        var map: TiledMap? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(mapFilenamePath)) {
            map = assetManager.get(mapFilenamePath, TiledMap::class.java)
        } else {
            Gdx.app.debug(TAG, "Map is not loaded: $mapFilenamePath")
        }

        return map
    }

    // Reads and writes Settings.language as a field, which is exactly what kept @JvmField on that
    // property through wave 7. With this file in Kotlin the annotation no longer guards a Java field
    // access, and the same is true of the `!!` below: PersistenceProvider.settings is a nullable
    // Kotlin property, and the Java dereferenced the getter with no test at all.
    fun loadLanguage(): Locale {
        val settings = PersistenceProvider.getInstance().settings!!
        val savedLanguage = settings.language
        if (savedLanguage == null || savedLanguage.compareTo("null") == 0) {
            val locale = Locale.getDefault()
            settings.language = locale.language
            PersistenceProvider.getInstance().saveSettings()
            return locale
        }

        val countryCode = settings.countryCode
        // The two-arg overload only when the country is there: new Locale(lang) and
        // new Locale(lang, "") are different Locales, and the Java picked the first one.
        return if (countryCode == null) Locale(savedLanguage)
        else Locale(savedLanguage, countryCode)
    }

    // private, not the Java's protected: an object cannot be subclassed, and the only caller
    // anywhere is getString() below.
    private fun loadStrings() {
        val locale = loadLanguage()

        assetManager.load(STRINGS_PATH, I18NBundle::class.java, I18NBundleLoader.I18NBundleParameter(locale))
        //Until we add loading screen, just block until we load the map
        assetManager.finishLoadingAsset<I18NBundle>(STRINGS_PATH)
        Gdx.app.debug(TAG, "Strings loaded!: $STRINGS_PATH")
    }

    fun reloadStrings() {
        if (assetManager.isLoaded(STRINGS_PATH)) {
            assetManager.unload(STRINGS_PATH)
        }
    }

    /**
     * Gets the string with the specified key from this bundle or one of its parent after replacing the given arguments if they
     * occur.
     *
     * @param key  the key for the desired string
     * @param args the arguments to be replaced in the string associated to the given key.
     * @return the string for the given key formatted with the given arguments
     * @throws NullPointerException     if `key` is `null`
     * @throws MissingResourceException if no string for the given key can be found
     */
    fun getString(aKey: String?, vararg args: Any?): String? {
        if (aKey == null || aKey.isEmpty()) {
            return null
        }
        val bundle = stringsBundle
        if (bundle != null) {
            return bundle.format(aKey, *args)
        } else if (!assetManager.isLoaded(STRINGS_PATH)) {
            loadStrings()

            val loaded = assetManager.get<I18NBundle>(STRINGS_PATH, I18NBundle::class.java)
            stringsBundle = loaded
            return loaded.format(aKey, *args)
        }
        return null
    }

    fun loadSoundAsset(soundFilenamePath: String?) {
        if (soundFilenamePath == null || soundFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(soundFilenamePath)) {
            return
        }

        //load asset
        if (filePathResolver.resolve(soundFilenamePath).exists()) {
            assetManager.setLoader(Sound::class.java, SoundLoader(filePathResolver))
            assetManager.load(soundFilenamePath, Sound::class.java)
            //Until we add loading screen, just block until we load the map
            assetManager.finishLoadingAsset<Sound>(soundFilenamePath)
            Gdx.app.debug(TAG, "Sound loaded!: $soundFilenamePath")
        } else {
            Gdx.app.debug(TAG, "Sound doesn't exist!: $soundFilenamePath")
        }
    }

    fun getSoundAsset(soundFilenamePath: String?): Sound? {
        var sound: Sound? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(soundFilenamePath)) {
            sound = assetManager.get(soundFilenamePath, Sound::class.java)
        } else {
            Gdx.app.debug(TAG, "Sound is not loaded: $soundFilenamePath")
        }

        return sound
    }

    fun loadMusicAsset(musicFilenamePath: String?) {
        if (musicFilenamePath == null || musicFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(musicFilenamePath)) {
            return
        }

        //load asset
        if (filePathResolver.resolve(musicFilenamePath).exists()) {
            assetManager.setLoader(Music::class.java, MusicLoader(filePathResolver))
            assetManager.load(musicFilenamePath, Music::class.java)
            //Until we add loading screen, just block until we load the map
            assetManager.finishLoadingAsset<Music>(musicFilenamePath)
            Gdx.app.debug(TAG, "Music loaded!: $musicFilenamePath")
        } else {
            Gdx.app.debug(TAG, "Music doesn't exist!: $musicFilenamePath")
        }
    }

    fun getMusicAsset(musicFilenamePath: String?): Music? {
        var music: Music? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(musicFilenamePath)) {
            music = assetManager.get(musicFilenamePath, Music::class.java)
        } else {
            Gdx.app.debug(TAG, "Music is not loaded: $musicFilenamePath")
        }

        return music
    }

    fun loadTextureAtlasAsset(atlasFilenamePath: String?) {
        if (atlasFilenamePath == null || atlasFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(atlasFilenamePath)) {
            return
        }

        //load asset
        if (filePathResolver.resolve(atlasFilenamePath).exists()) {
            assetManager.setLoader(TextureAtlas::class.java, TextureAtlasLoader(filePathResolver))
            assetManager.load(atlasFilenamePath, TextureAtlas::class.java)
            //Until we add loading screen, just block until we load the map
            assetManager.finishLoadingAsset<TextureAtlas>(atlasFilenamePath)
        } else {
            Gdx.app.debug(TAG, "Atlas doesn't exist!: $atlasFilenamePath")
        }
    }

    fun getTextureAtlasAsset(atlasFilenamePath: String?): TextureAtlas? {
        var atlas: TextureAtlas? = null

        if (assetManager.isLoaded(atlasFilenamePath)) {
            atlas = assetManager.get(atlasFilenamePath, TextureAtlas::class.java)
        } else {
            Gdx.app.debug(TAG, "Texture is not loaded: $atlasFilenamePath")
        }

        return atlas
    }

    fun loadTextureAsset(textureFilenamePath: String?) {
        if (textureFilenamePath == null || textureFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(textureFilenamePath)) {
            return
        }

        //load asset
        if (filePathResolver.resolve(textureFilenamePath).exists()) {
            assetManager.setLoader(Texture::class.java, TextureLoader(filePathResolver))
            assetManager.load(textureFilenamePath, Texture::class.java)
            //Until we add loading screen, just block until we load the map
            assetManager.finishLoadingAsset<Texture>(textureFilenamePath)
        } else {
            Gdx.app.debug(TAG, "Texture doesn't exist!: $textureFilenamePath")
        }
    }

    fun getTextureAsset(textureFilenamePath: String?): Texture? {
        var texture: Texture? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(textureFilenamePath)) {
            texture = assetManager.get(textureFilenamePath, Texture::class.java)
        } else {
            Gdx.app.debug(TAG, "Texture is not loaded: $textureFilenamePath")
        }

        return texture
    }
}
