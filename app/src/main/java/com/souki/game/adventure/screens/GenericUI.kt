package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.Styles

/**
 * Created by vincent on 23/01/2017.
 */
class GenericUI {

    companion object {
        private var sInstance: GenericUI? = null

        // A function and not a property, so every caller says getInstance(): MyGame (Kotlin since wave 8)
        // calls GenericUI.getInstance() and the ~20 callers in interactions/, effects/ and gui/ were
        // written against that name. A `val instance` would rename all of them to `.instance`.
        @Synchronized
        @JvmStatic
        fun createInstance() {
            sInstance = GenericUI()
        }

        @JvmStatic
        fun getInstance(): GenericUI = sInstance!!
    }

    // m-prefixed fields rather than properties named atlas/skin: a `val skin` would generate a
    // getSkin() of its own and clash with the accessor below, which is the name the ~40 callers use.
    protected lateinit var mAtlas: TextureAtlas
    protected lateinit var mSkin: Skin

    fun getTextureAtlas(): TextureAtlas = mAtlas

    fun getSkin(): Skin = mSkin

    init {
        init()
    }

    protected fun atlasPath(): String = "data/skins/ui.atlas"

    // Non-null: AssetsUtility.UI_SKIN_PATH is a `public final static String` literal, so the null
    // guard the Java put around skin.load() could never fire.
    protected fun skinPath(): String = AssetsUtility.UI_SKIN_PATH

    protected fun init() {
        mAtlas = TextureAtlas(atlasPath())
        var loadedSkin = Skin()
        val skinPath = skinPath()
        val style = Styles()
        loadedSkin = style.addFreeTypeFont(loadedSkin)
        loadedSkin.addRegions(mAtlas)
        loadedSkin.load(Gdx.files.internal(skinPath))
        mSkin = style.styleSkin(loadedSkin, mAtlas)
    }
}
