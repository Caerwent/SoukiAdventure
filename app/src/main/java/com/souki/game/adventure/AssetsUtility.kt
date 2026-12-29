package com.souki.game.adventure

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
import ktx.log.debug

/**
 * Created by gwalarn on 27/11/16.
 */

// A plain object of asset helpers. The function names (loadMapAsset, getMapAsset, …) stay as they
// are: they are accurate, the call syntax reads naturally, and a rename would churn ~26 callers for
// no gain.
object AssetsUtility {

    val assetManager = AssetManager()

    private val TAG: String = AssetsUtility::class.java.simpleName

    private val filePathResolver = InternalFileHandleResolver()

    private var stringsBundle: I18NBundle? = null

    private const val STRINGS_PATH = "strings/strings"

    // Not private: GenericUI reads it, and its comment points here to argue that the value can never
    // be null. const val keeps it a real static field.
    const val UI_SKIN_PATH = "data/skins/ui.json"

    private const val ITEMS_TEXTURE_ATLAS_PATH = "data/items/items.atlas"

    // Built at class-init: the atlas is loaded the first time anything touches this object, and
    // ItemFactory relies on it being there.
    //
    // The SCREAMING_SNAKE name stays — it names a texture atlas constant, which is what the
    // convention is for.
    val ITEMS_TEXTUREATLAS = TextureAtlas(ITEMS_TEXTURE_ATLAS_PATH)

    fun unloadAsset(assetFilenamePath: String?) {
        // once the asset manager is done loading
        if (assetManager.isLoaded(assetFilenamePath)) {
            assetManager.unload(assetFilenamePath)
        } else {
            debug(TAG) { "Asset is not loaded; Nothing to unload: $assetFilenamePath" }
        }
    }

    fun isAssetLoaded(fileName: String?): Boolean {
        return assetManager.isLoaded(fileName)
    }

    // The map TMX path, spelled in one place: GameMap reads its map back through it, and MyGame
    // queues the preload from the target map id it already holds.
    fun mapAssetPath(mapName: String): String = "data/maps/$mapName.tmx"

    // The queued load shared by the blocking getter and the preload; false (and a log) when the
    // file does not exist, and the loader is re-set every time because callers may hand the
    // manager around.
    private fun queueMapAsset(mapFilenamePath: String): Boolean {
        if (!filePathResolver.resolve(mapFilenamePath).exists()) {
            debug(TAG) { "Map doesn't exist!: $mapFilenamePath" }
            return false
        }
        assetManager.setLoader(TiledMap::class.java, TmxMapLoader(filePathResolver))
        /*      TmxMapLoader.Parameters params = new TmxMapLoader.Parameters();
              params.textureMagFilter = Texture.TextureFilter.Linear;
              params.textureMinFilter = Texture.TextureFilter.Linear;
              _assetManager.load(mapFilenamePath, TiledMap.class, params);*/
        assetManager.load(mapFilenamePath, TiledMap::class.java)
        return true
    }

    fun loadMapAsset(mapFilenamePath: String?) {
        if (mapFilenamePath == null || mapFilenamePath.isEmpty()) {
            return
        }

        if (assetManager.isLoaded(mapFilenamePath)) {
            return
        }

        //load asset
        // The missing-file path stops here: finishLoadingAsset on a never-queued name would start
        // a synchronous load of a file that does not exist.
        if (!queueMapAsset(mapFilenamePath)) {
            return
        }
        //Until we add loading screen, just block until we load the map
        assetManager.finishLoadingAsset<TiledMap>(mapFilenamePath)
        debug(TAG) { "Map loaded!: $mapFilenamePath" }
    }

    // Queues the map load without blocking: LoadingScreen pumps it through updateAssetLoading()
    // across the iris transition, so by the time GameMap asks for the map, loadMapAsset hits its
    // isLoaded fast path and the build does not stall the GL thread on file IO + TMX parsing.
    fun preloadMapAsset(mapFilenamePath: String) {
        if (mapFilenamePath.isEmpty() || assetManager.isLoaded(mapFilenamePath)) {
            return
        }
        if (queueMapAsset(mapFilenamePath)) {
            debug(TAG) { "Map preload queued: $mapFilenamePath" }
        }
    }

    // One slice of the queued loads, for a screen's render(); true when the queue drained.
    fun updateAssetLoading(): Boolean = assetManager.update()

    fun hasQueuedAssets(): Boolean = assetManager.queuedAssets > 0

    // Overall queued-load progress, 0f..1f; 1f with an empty queue.
    fun loadingProgress(): Float = assetManager.progress

    // Nullable return: the getter below logs and hands back null when the path was never loaded, and
    // GameMap tests isAssetLoaded() before asking.
    fun getMapAsset(mapFilenamePath: String?): TiledMap? {
        var map: TiledMap? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(mapFilenamePath)) {
            map = assetManager.get(mapFilenamePath, TiledMap::class.java)
        } else {
            debug(TAG) { "Map is not loaded: $mapFilenamePath" }
        }

        return map
    }

    // The `!!` below is a deliberate unchecked dereference: PersistenceProvider.settings is a nullable
    // property, so this throws if settings were never loaded.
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
        // new Locale(lang, "") are different Locales.
        return if (countryCode == null) Locale(savedLanguage)
        else Locale(savedLanguage, countryCode)
    }

    // Private: an object cannot be subclassed, and the only caller anywhere is getString() below.
    private fun loadStrings() {
        val locale = loadLanguage()

        assetManager.load(STRINGS_PATH, I18NBundle::class.java, I18NBundleLoader.I18NBundleParameter(locale))
        //Until we add loading screen, just block until we load the map
        assetManager.finishLoadingAsset<I18NBundle>(STRINGS_PATH)
        debug(TAG) { "Strings loaded!: $STRINGS_PATH" }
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
            debug(TAG) { "Sound loaded!: $soundFilenamePath" }
        } else {
            debug(TAG) { "Sound doesn't exist!: $soundFilenamePath" }
        }
    }

    fun getSoundAsset(soundFilenamePath: String?): Sound? {
        var sound: Sound? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(soundFilenamePath)) {
            sound = assetManager.get(soundFilenamePath, Sound::class.java)
        } else {
            debug(TAG) { "Sound is not loaded: $soundFilenamePath" }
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
            debug(TAG) { "Music loaded!: $musicFilenamePath" }
        } else {
            debug(TAG) { "Music doesn't exist!: $musicFilenamePath" }
        }
    }

    fun getMusicAsset(musicFilenamePath: String?): Music? {
        var music: Music? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(musicFilenamePath)) {
            music = assetManager.get(musicFilenamePath, Music::class.java)
        } else {
            debug(TAG) { "Music is not loaded: $musicFilenamePath" }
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
            debug(TAG) { "Atlas doesn't exist!: $atlasFilenamePath" }
        }
    }

    fun getTextureAtlasAsset(atlasFilenamePath: String?): TextureAtlas? {
        var atlas: TextureAtlas? = null

        if (assetManager.isLoaded(atlasFilenamePath)) {
            atlas = assetManager.get(atlasFilenamePath, TextureAtlas::class.java)
        } else {
            debug(TAG) { "Texture is not loaded: $atlasFilenamePath" }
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
            debug(TAG) { "Texture doesn't exist!: $textureFilenamePath" }
        }
    }

    fun getTextureAsset(textureFilenamePath: String?): Texture? {
        var texture: Texture? = null

        // once the asset manager is done loading
        if (assetManager.isLoaded(textureFilenamePath)) {
            texture = assetManager.get(textureFilenamePath, Texture::class.java)
        } else {
            debug(TAG) { "Texture is not loaded: $textureFilenamePath" }
        }

        return texture
    }
}
