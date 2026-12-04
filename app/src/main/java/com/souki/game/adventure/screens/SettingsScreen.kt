package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Slider
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.Settings
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.persistence.PersistenceProvider

/**
 * Created by vincent on 17/03/2017.
 */
class SettingsScreen : Screen {

    private val _stage: Stage

    private val mVolumeSlider: Slider
    private val mVolumeActivation: CheckBox
    private val mLanguagesBox: Array<CheckBox>

    init {
        //creation
        _stage = Stage(ExtendViewport(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat()))
        val table = Table()
        table.setFillParent(true)

        val exitButton = TextButton(
            AssetsUtility.getString("ui_settings_close"), GenericUI.getInstance().getSkin(),
        )
        exitButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.instance.setScreen(MyGame.ScreenType.MainMenu)
            }
        })
        val langLabel = Label(
            AssetsUtility.getString("ui_settings_language_label"), GenericUI.getInstance().getSkin(),
        )
        table.add(langLabel).left().spaceTop(10f)
        table.row()

        mLanguagesBox = Array(Settings.SupportedLanguages.entries.size) {
            CheckBox("", GenericUI.getInstance().getSkin())
        }
        // Array indexed by ordinal below, exactly as the Java filled its CheckBox[].
        for ((idx, language) in Settings.SupportedLanguages.entries.withIndex()) {
            val langTab = Table()
            val img = Image()
            img.setDrawable(
                TextureRegionDrawable(
                    GenericUI.getInstance().getTextureAtlas().findRegion("flag_" + language.getValue()),
                ),
            )
            val box = mLanguagesBox[idx]
            // ?. : settings is null only when local storage is unavailable, and then no language can
            // be checked as the saved one (the Java's !! threw here).
            val savedLanguage = PersistenceProvider.getInstance().settings?.language
            if (savedLanguage != null && language.getValue().compareTo(savedLanguage) == 0) {
                box.setChecked(true)
            }
            langTab.add(img)
            langTab.row()
            langTab.add(box)
            table.add(langTab)
            box.addListener(object : InputListener() {
                override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                    // ?. : the touch event carries the checkbox this listener was installed on; with no
                    // event there is no box to select (the Java's event!! was an NPE).
                    val theBox = event?.getListenerActor() as? CheckBox ?: return
                    if (theBox.isChecked) {
                        selectLanguage(theBox)
                    }
                }

                override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean = true
            })
        }
        table.row()
        mVolumeActivation = CheckBox(
            AssetsUtility.getString("ui_settings_activated_music"), GenericUI.getInstance().getSkin(),
        )
        // Null settings leave the checkbox unchecked, the default of a screen with nothing to read.
        mVolumeActivation.setChecked(PersistenceProvider.getInstance().settings?.musicActivated == true)
        mVolumeActivation.addListener(object : InputListener() {
            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                // set value in persistence
                PersistenceProvider.getInstance().settings?.musicActivated = mVolumeActivation.isChecked
                PersistenceProvider.getInstance().saveSettings()
            }

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean = true
        })
        table.add(mVolumeActivation).spaceBottom(10f)
        table.row()
        mVolumeSlider = Slider(0F, 1F, 0.1F, false, GenericUI.getInstance().getSkin())
        val volLabel = Label(
            AssetsUtility.getString("ui_settings_volume"), GenericUI.getInstance().getSkin(),
        )
        val minVolLabel = Label(
            AssetsUtility.getString("ui_settings_volume_min"), GenericUI.getInstance().getSkin(),
        )
        val maxVolLabel = Label(
            AssetsUtility.getString("ui_settings_volume_max"), GenericUI.getInstance().getSkin(),
        )
        table.add(volLabel).left()
        table.row()
        table.add(minVolLabel).padRight(10f)
        table.add(mVolumeSlider).padRight(10f)
        table.add(maxVolLabel).padRight(10f)
        table.row()
        table.add(exitButton).spaceTop(10f).spaceBottom(10f)
        table.row()
        _stage.addActor(table)

        mVolumeSlider.setValue(PersistenceProvider.getInstance().settings?.musicVolume ?: 0f)
        mVolumeSlider.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                val slider = actor as Slider

                val value = slider.value

                // set value in persistence
                PersistenceProvider.getInstance().settings?.musicVolume = value
                PersistenceProvider.getInstance().saveSettings()
            }
        })
    }

    private fun selectLanguage(aBox: CheckBox) {
        for (i in mLanguagesBox.indices) {
            if (mLanguagesBox[i] === aBox) {
                PersistenceProvider.getInstance().settings?.language =
                    Settings.SupportedLanguages.entries[i].getValue()
                PersistenceProvider.getInstance().saveSettings()
                AssetsUtility.reloadStrings()
            } else {
                mLanguagesBox[i].setChecked(false)
            }
        }
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        _stage.act(delta)
        _stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        _stage.viewport.setScreenSize(width, height)
    }

    override fun show() {
        Gdx.input.inputProcessor = _stage
    }

    override fun hide() {
        Gdx.input.inputProcessor = null
    }

    override fun pause() = Unit

    override fun resume() = Unit

    override fun dispose() {
        _stage.dispose()
    }
}
