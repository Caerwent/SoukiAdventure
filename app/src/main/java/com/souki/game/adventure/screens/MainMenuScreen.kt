package com.souki.game.adventure.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Dialog
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.items.Item
import com.souki.game.adventure.items.ItemFactory
import com.souki.game.adventure.persistence.PersistenceProvider
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.Settings

/**
 * Created by vincent on 23/01/2017.
 */
class MainMenuScreen : Screen {

    private val _stage: Stage

    private val mLoadGameButton: TextButton

    init {
        //creation
        _stage = Stage(ExtendViewport(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat()))
        val table = Table()
        table.setFillParent(true)

        mLoadGameButton = TextButton(
            AssetsUtility.getString("ui_continue_game"), GenericUI.getInstance().getSkin(),
        )
        val newGameButton = TextButton(
            AssetsUtility.getString("ui_new_game"), GenericUI.getInstance().getSkin(),
        )
        val settingsButton = TextButton(
            AssetsUtility.getString("ui_settings"), GenericUI.getInstance().getSkin(),
        )
        val exitButton = TextButton(AssetsUtility.getString("ui_exit"), GenericUI.getInstance().getSkin())
        val aboutButton = TextButton(AssetsUtility.getString("ui_about"), GenericUI.getInstance().getSkin())

        val debugButton = TextButton("DEBUG", GenericUI.getInstance().getSkin())

        //Layout

        table.add(mLoadGameButton).spaceBottom(10f).row()
        if (!PersistenceProvider.isProfileExist()) {
            mLoadGameButton.setVisible(false)
        }
        table.add(newGameButton).spaceBottom(10f).row()
        table.add(settingsButton).spaceBottom(10f).row()
        table.add(aboutButton).spaceBottom(10f).row()

        table.add(debugButton).spaceBottom(10f).row()

        table.add(exitButton).spaceBottom(10f).row()

        _stage.addActor(table)

        //Listeners
        newGameButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                if (PersistenceProvider.getInstance().hasProfile()) {
                    object : Dialog("", GenericUI.getInstance().getSkin(), "dialog") {
                        override fun result(obj: Any?) {
                            if (obj is Boolean) {
                                if (obj) {
                                    MyGame.getInstance().newProfile()
                                    MyGame.getInstance().setScreen(MyGame.ScreenType.MainGame)
                                }
                            }
                        }
                    }.text(AssetsUtility.getString("ui_dialog_new_profile_msg"))
                        .button(AssetsUtility.getString("ui_dialog_continue"), true)
                        .button(AssetsUtility.getString("ui_dialog_cancel"), false)
                        .key(Input.Keys.ENTER, true)
                        .key(Input.Keys.ESCAPE, false).show(_stage)
                } else {
                    MyGame.getInstance().newProfile()
                    MyGame.getInstance().setScreen(MyGame.ScreenType.MainGame)
                    mLoadGameButton.setVisible(true)
                }
            }
        })

        mLoadGameButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.getInstance().setScreen(MyGame.ScreenType.MainGame)
            }
        })
        settingsButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.getInstance().setScreen(MyGame.ScreenType.Settings)
            }
        })
        aboutButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.getInstance().setScreen(MyGame.ScreenType.About)
            }
        })

        exitButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                MyGame.getInstance().exit()
            }
        })
        debugButton.setVisible(false)
        debugButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                AudioManager.getInstance().onAudioEvent(AudioManager.UI_CLIC_SOUND)
                return true
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                onDebug()
            }
        })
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

    // Reached only from the DEBUG button, which the constructor hides. Kept as-is: it is the developer
    // hook the original carried, and deleting it would drop the only way to re-arm quest_malo.
    @Suppress("unused")
    private fun onDebug() {

        /*CHANGE QUEST STATE*/

        val quest = QuestManager.getInstance().getQuestFromId("quest_malo")!!
        quest.setActivated(false)
        quest.setCompleted(false)
        for (task in quest.tasks!!) {
            task.setCompleted(false)
        }
        Profile.getInstance().updateQuestProfile("quest_malo", quest)

        /* CHANGE ITEMS*/

        val inventory = Array<Item>()
        val savedInventory = Profile.getInstance().inventory

        for (itemId in savedInventory) {
            inventory.add(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.valueOf(itemId)))
        }
        inventory.add(ItemFactory.getInstance().getInventoryItem(Item.ItemTypeID.Hammer))
        Profile.getInstance().updateInventory(inventory)
    }
}
