package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.Settings
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.persistence.PersistenceProvider

/**
 * Created by vincent on 27/01/2017.
 */
class AboutScreen : Screen {

    companion object {
        private const val CREDITS_PATH = "strings/credits_"
    }

    private val _stage: Stage
    private val mScrollPane: ScrollPane
    private val mContent: Table

    init {
        //creation
        _stage = Stage(ExtendViewport(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat()))
        mContent = Table()
        mContent.setFillParent(true)

        AssetsUtility.loadLanguage()
        // Gdx.files.internal() does not throw for a missing file, it only builds a handle: the file
        // has to be checked explicitly, otherwise readString() below throws on any language whose
        // credits file is not bundled (only credits_fr.txt is).
        var file = Gdx.files.internal(
            CREDITS_PATH + PersistenceProvider.getInstance().settings!!.language + ".txt",
        )
        if (!file.exists()) {
            file = Gdx.files.internal(CREDITS_PATH + "fr.txt")
        }
        val textString = file.readString()
        val textLabel = Label(textString, GenericUI.getInstance().getSkin())
        textLabel.setWrap(true)
        mScrollPane = ScrollPane(textLabel, GenericUI.getInstance().getSkin(), "inventoryPane")

        mScrollPane.setScrollingDisabled(true, false)
        mScrollPane.setFadeScrollBars(false)
        mScrollPane.setFlickScroll(true)
        mScrollPane.setForceScroll(false, true)

        mContent.add(mScrollPane).top().left().pad(10f).expand().fill().row()

        val exitButton = TextButton(AssetsUtility.getString("ui_exit"), GenericUI.getInstance().getSkin())
        mContent.add(exitButton).spaceBottom(10f).row()
        exitButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.getInstance().setScreen(MyGame.ScreenType.MainMenu)
            }
        })
        _stage.addActor(mContent)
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
