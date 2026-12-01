package com.souki.game.adventure

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.utils.ObjectMap

/**
 * @author trey miller
 */
class Styles {

    // ObjectMap rather than a Kotlin Map: it is only ever a private cache between the two methods,
    // filled by addFreeTypeFont and read by styleSkin, and GenericUI — the single caller of this
    // class — never touches it. Keeping gdx' map means the puts and the get below are untouched.
    private val fontMap = ObjectMap<String, BitmapFont>()

    fun addFreeTypeFont(skin: Skin): Skin {
        val generator = FreeTypeFontGenerator(Gdx.files.internal("data/fonts/Roboto-Medium.ttf"))

        var parameter = FreeTypeFontGenerator.FreeTypeFontParameter()
        parameter.size = 20
        parameter.color = Color.WHITE
        val fontDefault = generator.generateFont(parameter)
        skin.add("default-font", fontDefault, BitmapFont::class.java)
        fontMap.put("default-font", fontDefault)

        parameter = FreeTypeFontGenerator.FreeTypeFontParameter()
        parameter.size = 11
        parameter.color = Color.WHITE
        val fontSmall = generator.generateFont(parameter)
        skin.add("small-font", fontSmall, BitmapFont::class.java)
        fontMap.put("small-font", fontSmall)

        parameter = FreeTypeFontGenerator.FreeTypeFontParameter()
        parameter.size = 18
        parameter.color = Color.WHITE
        val fontNormalText = generator.generateFont(parameter)
        skin.add("normal-text-font", fontNormalText, BitmapFont::class.java)
        fontMap.put("normal-text-font", fontNormalText)

        generator.dispose()

        return skin
    }

    fun styleSkin(skin: Skin, atlas: TextureAtlas): Skin {

        // .toInt() on the hex literals: Java read 0x94a9aaff as an Int (it overflows Int and wraps),
        // Kotlin types an unadorned hex literal as a Long, and Color has no Long constructor. The cast
        // reproduces the Java bit pattern exactly — same three colours, not a corrected palette.
        skin.add("background-color-1", Color(0x94a9aaff.toInt()))
        skin.add("background-color-2", Color(0x768a9dff.toInt()))
        skin.add("background-color-3", Color(0x9f9f9Fff.toInt()))

        skin.add("lt-blue", Color(.6f, .8f, 1f, 1f))
        skin.add("lt-green", Color(.6f, .9f, .6f, 1f))
        skin.add("dark-blue", Color(.1f, .3f, 1f, 1f))

        val btn1up = NinePatchDrawable(atlas.createPatch("button_default"))
        val btn1down = NinePatchDrawable(atlas.createPatch("button_pressed"))
        val window1patch: NinePatch = atlas.createPatch("window1")
        val window: NinePatch = atlas.createPatch("window")
        val dialog: NinePatch = atlas.createPatch("dialog")
        val bgpatch: NinePatch = atlas.createPatch("bg")
        val slider2patch: NinePatch = atlas.createPatch("slider2")
        val knobpatch: NinePatch = atlas.createPatch("knob")
        skin.add("btn1up", btn1up)
        skin.add("btn1down", btn1down)
        skin.add("window1", window1patch)
        skin.add("dialog", dialog)
        skin.add("window", window)
        skin.add("bg", bgpatch)
        skin.add("slider2", slider2patch)
        skin.add("knob", knobpatch)

        val tabActive = NinePatchDrawable(atlas.createPatch("tab_active"))
        val tabInactive = NinePatchDrawable(atlas.createPatch("tab_inactive"))
        skin.add("tabActive", tabActive)
        skin.add("tabInactive", tabInactive)

        var tbs = TextButtonStyle(btn1up, btn1down, btn1down, fontMap.get("default-font"))
        tbs.fontColor = skin.getColor("black")
        // Math.round(float) returns Int and Java widened it to the float field silently; Kotlin does
        // not widen, hence the explicit toFloat() — same value, same rounding.
        tbs.pressedOffsetX = Math.round(1f * Gdx.graphics.getDensity()).toFloat()
        // ButtonStyle.pressedOffsetY is a float, so this is the float -1f the Java wrote.
        tbs.pressedOffsetY = tbs.pressedOffsetX * -1f
        skin.add("default", tbs)

        tbs = TextButtonStyle(tabInactive, tabActive, tabActive, fontMap.get("default-font"))
        tbs.fontColor = skin.getColor("black")
        skin.add("tab", tbs)

        return skin
    }
}
