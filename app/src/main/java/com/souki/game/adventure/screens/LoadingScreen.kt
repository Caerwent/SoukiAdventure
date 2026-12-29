package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.Settings
import ktx.app.KtxScreen

/**
 * Created by vincent on 27/01/2017.
 */
class LoadingScreen : KtxScreen {

    private val _stage: Stage
    private val _loadGameLabel: Label

    init {
        //creation
        _stage = Stage(ExtendViewport(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat()))
        val table = Table()
        table.setFillParent(true)

        _loadGameLabel = Label("Loading Game...", GenericUI.getInstance().getSkin())

        table.add(_loadGameLabel).spaceBottom(10f).row()

        _stage.addActor(table)
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        // This screen is on screen for the whole iris transition, so it pumps the map load that
        // MyGame queued on the request: GameMap then finds the TMX loaded and its build no longer
        // stalls the GL thread on file IO + parsing. update() runs on the GL thread and loads no
        // texture, so no GL-context rule is broken.
        AssetsUtility.updateAssetLoading()
        // The percent is only while something is queued: the first-map load queues nothing and
        // the label stays on its plain text.
        if (AssetsUtility.hasQueuedAssets()) {
            _loadGameLabel.setText("Loading Game... ${Math.round(AssetsUtility.loadingProgress() * 100f)}%")
        }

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



    override fun dispose() {
        _stage.dispose()
    }
}
