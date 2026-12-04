package com.souki.game.adventure.gui

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup
import com.badlogic.gdx.scenes.scene2d.ui.HorizontalGroup
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ActorGestureListener
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.MyGame.ScreenType.MainGame
import com.souki.game.adventure.Settings
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.effects.EffectFactory
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.IQuestListener
import com.souki.game.adventure.events.ISystemEventListener
import com.souki.game.adventure.gui.challenge.MiniEffects
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.quests.Quest
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.quests.QuestTask
import com.souki.game.adventure.screens.GameScreen
import com.souki.game.adventure.screens.GenericUI

/**
 * Created by gwalarn on 16/11/16.
 */
class MainHUD : Group(), ISystemEventListener, IQuestListener {

    companion object {
        private val DIALOG_W = Settings.TARGET_WIDTH / 4 * 3
        private val DIALOG_H = Settings.TARGET_HEIGHT / 3
    }

    private val mHud = HorizontalGroup()

    private val mMainPanel = Table()
    private val mTabsPanel = HorizontalGroup()
    private val mContentPanel = Table()
    private val mTabInventory: Button
    private val mInventorySlotTable = InventoryTable()
    private val mTabEffects: Button
    private val mEffectsPanel = EffectsPanel()
    private val mTabHelp: Button
    private val mHelpPanel = HelpPanel()
    private val mDialogTable = DialogTable(DIALOG_W, DIALOG_H)
    private val mInventoryButton: Image
    private val mSpellButton: Image
    private val mHomeButton: Image
    private val mZoomOutButton: Image
    private var mCurrentEffectType: Effect.Type? = null

    private val mMiniEffects: MiniEffects

    private var mZoomPressedPointer = -1

    // Every field above is private: UIStage only ever reaches this class through getMainHUD() and then
    // getItemDragAndDrop()/destroy(), and a `grep` over the remaining .java files found no field access.

    init {
        mHud.setSize(Settings.TARGET_WIDTH.toFloat(), 64f)
        mHud.fill()
        addActor(mHud)

        EventDispatcher.addSystemEventListener(this)

        mZoomOutButton = Image()
        mZoomOutButton.setScaling(Scaling.fit)
        mZoomOutButton.setAlign(Align.center)
        mZoomOutButton.setSize(64f, 64f)
        mZoomOutButton.setDrawable(
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("zoomOut")),
        )
        mHud.addActor(mZoomOutButton)

        mZoomOutButton.addListener(object : ClickListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean =
                if (mZoomPressedPointer == -1) {
                    mZoomPressedPointer = pointer
                    // ?. : the button is live while the screen has a map, and pressing it in the gap
                    // between two maps zooms nothing (the Java's getMap()!! was an NPE).
                    gameScreen().getMap()?.zoomOut(true)
                    true
                } else {
                    false
                }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                if (pointer == mZoomPressedPointer) {
                    mZoomPressedPointer = -1
                    gameScreen().getMap()?.zoomOut(false)
                }
            }
        })
        mZoomOutButton.setTouchable(Touchable.enabled)

        mInventoryButton = Image()
        mInventoryButton.setScaling(Scaling.fit)
        mInventoryButton.setAlign(Align.center)
        mInventoryButton.setSize(64f, 64f)
        mInventoryButton.setDrawable(
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("bag")),
        )
        mHud.addActor(mInventoryButton)

        mSpellButton = Image()
        mSpellButton.setScaling(Scaling.fit)
        mSpellButton.setAlign(Align.center)
        mSpellButton.setSize(64f, 64f)

        mHud.addActor(mSpellButton)

        mMiniEffects = MiniEffects()
        mHud.addActor(mMiniEffects)
        mMiniEffects.setVisible(false)

        mHomeButton = Image()
        mHomeButton.setScaling(Scaling.fill)
        mHomeButton.setAlign(Align.center)
        mHomeButton.setSize(56f, 56f)
        // Anchored to the right edge of the actual stage, minus its own width. The Java wrote
        // `setPosition(TARGET_WIDTH, 0)`, which only lands on the edge when the world is exactly
        // TARGET_WIDTH wide — but the stage runs on an ExtendViewport, so on a screen wider than 5:3 the
        // world extends past TARGET_WIDTH (2340x1080 gives 1040 units) and the button stranded itself
        // ~240 units short of the edge, floating in the middle-right of the screen.
        //
        // It is placed here, before addActor: Stage.addActor sizes a child Group to the viewport when it
        // has none, and a bare Group reports width 0 — so the stage width is read from the viewport
        // rather than from this group's own width, which is still unset at this point.
        val uiStage = UIStage.getInstance()
        mHomeButton.setPosition(uiStage.viewport.getWorldWidth() - 56f, 0f)
        mHomeButton.setDrawable(
            TextureRegionDrawable(GenericUI.getInstance().getTextureAtlas().findRegion("close")),
        )
        addActor(mHomeButton)

        mMainPanel.setSize(
            (Settings.TARGET_WIDTH / 2).toFloat(),
            (Settings.TARGET_HEIGHT - 64 - 25).toFloat(),
        )
        mMainPanel.setPosition(10f, 64f)
        mMainPanel.setVisible(false)
        addActor(mMainPanel)

        mTabInventory = TextButton(
            AssetsUtility.getString("ui_tab_inventory"), GenericUI.getInstance().getSkin(), "tab",
        )
        mTabEffects = TextButton(
            AssetsUtility.getString("ui_tab_effect"), GenericUI.getInstance().getSkin(), "tab",
        )
        mTabHelp = TextButton(
            AssetsUtility.getString("ui_tab_help"), GenericUI.getInstance().getSkin(), "tab",
        )

        mTabsPanel.addActor(mTabInventory)
        mTabsPanel.addActor(mTabEffects)
        mTabsPanel.addActor(mTabHelp)

        // Listen to changes in the tab button checked states
        // Set visibility of the tab content to match the checked state
        val tabListener = object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                mInventorySlotTable.setVisible(mTabInventory.isChecked)
                mEffectsPanel.setVisible(mTabEffects.isChecked)
                mHelpPanel.setVisible(mTabHelp.isChecked)
            }
        }
        mTabInventory.addListener(tabListener)
        mTabEffects.addListener(tabListener)
        mTabHelp.addListener(tabListener)

        // Let only one tab button be checked at a time
        val tabs = ButtonGroup<Button>()
        tabs.setMinCheckCount(1)
        tabs.setMaxCheckCount(1)
        tabs.add(mTabInventory)
        tabs.add(mTabHelp)
        tabs.add(mTabEffects)

        mTabInventory.isChecked = true

        mMainPanel.add(mTabsPanel).top().left().padBottom(-1f).padLeft(15f)
        mMainPanel.row()
        val stack = Stack()
        mMainPanel.add(mContentPanel).top().left().fill().expand()
        mMainPanel.row()
        mContentPanel.add(stack).top().left().fill().expand()
        mContentPanel.row()
        mContentPanel.setBackground(GenericUI.getInstance().getSkin().getDrawable("window"))
        stack.add(mInventorySlotTable)
        mInventorySlotTable.setPosition(0f, 0f)
        // ?. … == true where the Java dereferenced getQuestFromId: an id that quests.json does not list
        // left the HUD throwing at construction, and here it simply keeps the button hidden and the
        // quest listener registered.
        if (QuestManager.getQuestFromId(MyGame.QUEST_START_ID)?.isCompleted() == true) {
            mInventoryButton.setVisible(true)
        } else {
            EventDispatcher.addQuestListener(this)
            mInventoryButton.setVisible(false)
        }
        stack.add(mEffectsPanel)
        mEffectsPanel.setPosition(0f, 0f)
        stack.add(mHelpPanel)
        mHelpPanel.setPosition(0f, 0f)

        mDialogTable.setPosition(((Settings.TARGET_WIDTH - DIALOG_W) / 2).toFloat(), 0f)
        mDialogTable.setVisible(false)
        addActor(mDialogTable)
        mInventoryButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                mMainPanel.setVisible(!mMainPanel.isVisible)
            }
        })
        mInventoryButton.setTouchable(Touchable.enabled)

        if (QuestManager.getQuestFromId(MyGame.QUEST_EFFECT_ID)?.isCompleted() == true) {
            mSpellButton.setVisible(true)
            mTabEffects.setVisible(true)
        } else {
            mSpellButton.setVisible(false)
            mTabEffects.setVisible(false)
            EventDispatcher.addQuestListener(this)
        }
        mSpellButton.addListener(object : ActorGestureListener() {
            override fun tap(event: InputEvent?, x: Float, y: Float, count: Int, button: Int) {
                val effectType = mCurrentEffectType
                if (effectType != null) {
                    // No map or no hero, nothing to cast on (the Java's chain of !! was an NPE).
                    gameScreen().getMap()?.getPlayer()?.getHero()
                        ?.launchEffect(EffectFactory.getNewInstanceEffect(effectType))
                }
            }

            /** If true is returned, additional gestures will not be triggered. No event is provided
             * because this event is triggered by time passing, not by an InputEvent. */
            override fun longPress(actor: Actor?, x: Float, y: Float): Boolean =
                if (mCurrentEffectType != null) {
                    mMiniEffects.setVisible(!mMiniEffects.isVisible)
                    true
                } else {
                    false
                }
        })

        mSpellButton.setTouchable(Touchable.enabled)

        val selectedEffect = Profile.getInstance().selectedEffect
        if (selectedEffect != null) {
            onNewSelectedEffect(selectedEffect)
        } else if (Profile.getInstance().availableEffects.size > 0) {
            onNewSelectedEffect(Profile.getInstance().availableEffects[0])
        } else {
            mEffectsPanel.update()
            mMiniEffects.update()
        }

        if (QuestManager.getQuestFromId(MyGame.QUEST_HELP_BOOK_ID)?.isCompleted() == true) {
            mTabHelp.setVisible(true)
            mHelpPanel.update()
        } else {
            mTabHelp.setVisible(false)
            EventDispatcher.addQuestListener(this)
        }

        mHomeButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                MyGame.instance.setScreen(MyGame.ScreenType.MainMenu)
            }
        })
        mHomeButton.setTouchable(Touchable.enabled)
    }

    // The Java repeated this cast four times: the HUD reaches the live map through the game's screen
    // table rather than holding a reference. Same unguarded cast, same throw if the screen changed.
    private fun gameScreen(): GameScreen =
        MyGame.instance.getScreenType(MainGame) as GameScreen

    override fun onNewMapRequested(aMapId: String?, aTownPortalInfo: MapTownPortalInfo?) {
        UIStage.getInstance().closeChallengeUI()
    }

    override fun onMapReloadRequested(aMapId: String?, aFromMapId: String?) {
        UIStage.getInstance().closeChallengeUI()
    }

    override fun onMapLoaded(aMap: GameMap) = Unit

    override fun onMapUnloaded(aMapName: String?) = Unit

    override fun onNewSelectedEffect(aEffectType: Effect.Type?) {
        mCurrentEffectType = aEffectType
        if (mCurrentEffectType != null) {
            // The button keeps its previous drawable when the effect is unknown (the Java's !! was an
            // NPE) or a known effect has no icon, where the Java set an empty one; the panels refresh.
            EffectFactory.getEffect(mCurrentEffectType)?.getIcon()?.let { icon ->
                mSpellButton.setDrawable(TextureRegionDrawable(icon))
            }
            mEffectsPanel.update()
            mMiniEffects.update()
        }
    }

    override fun onEffectFound(aEffectType: Effect.Type?) {
        mEffectsPanel.update()
        mMiniEffects.update()
    }

    override fun onNewHelpPage() {
        mHelpPanel.update()
    }

    fun getItemDragAndDrop(): DragAndDrop = mInventorySlotTable.getDragAndDrop()

    fun destroy() {
        EventDispatcher.removeQuestListener(this)
        EventDispatcher.removeSystemEventListener(this)
    }

    override fun onQuestActivated(aQuest: Quest?) = Unit

    override fun onQuestCompleted(aQuest: Quest?) {
        // `id` and not getId(): Quest is Kotlin since wave 6a and its `var id` is a property here.
        // A callback with no quest or no id is not one the HUD can react to; the Java made it an NPE.
        val questId = aQuest?.id ?: return
        // compareTo == 0 rather than equals: identical here (both compare the same way for equal
        // strings), kept literal because the Java chose it.
        when {
            questId.compareTo(MyGame.QUEST_START_ID) == 0 -> {
                mInventoryButton.setVisible(true)
                if (mSpellButton.isVisible) {
                    EventDispatcher.removeQuestListener(this)
                }
            }

            questId.compareTo(MyGame.QUEST_EFFECT_ID) == 0 -> {
                mSpellButton.setVisible(true)
                mTabEffects.setVisible(true)
                if (mInventoryButton.isVisible && mTabHelp.isVisible) {
                    EventDispatcher.removeQuestListener(this)
                }
            }

            questId.compareTo(MyGame.QUEST_HELP_BOOK_ID) == 0 -> {
                mTabHelp.setVisible(true)
                if (mInventoryButton.isVisible && mTabEffects.isVisible) {
                    EventDispatcher.removeQuestListener(this)
                }
            }
        }
    }

    override fun onQuestTaskCompleted(aQuest: Quest?, aTask: QuestTask?) = Unit
}
