package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.Settings

/**
 * Created by vincent on 27/01/2017.
 */
class LoadingScreen : Screen {

    private val _stage: Stage

    init {
        //creation
        _stage = Stage(ExtendViewport(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat()))
        val table = Table()
        table.setFillParent(true)

        val loadGameLabel = Label("Loading Game...", GenericUI.getInstance().getSkin())

        table.add(loadGameLabel).spaceBottom(10f).row()

        _stage.addActor(table)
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
