package com.souki.game.adventure

import com.badlogic.gdx.Application
import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.souki.game.adventure.dialogs.DialogsManager
import com.souki.game.adventure.effects.Effect
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.events.ISystemEventListener
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.persistence.GameSession
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.quests.QuestManager
import com.souki.game.adventure.screens.AboutScreen
import com.souki.game.adventure.screens.GameScreen
import com.souki.game.adventure.screens.GenericUI
import com.souki.game.adventure.screens.LoadingScreen
import com.souki.game.adventure.screens.MainMenuScreen
import com.souki.game.adventure.screens.SettingsScreen

/**
 * MyGame class that extends Game, which implements
 * ApplicationListener. It will be used as the "Main" libGDX class, the starting
 * point basically, in the core libGDX project. Its VIEWPORT and BATCHER are
 * used by the all screens. The Viewport is updated when the device's
 * orientation is changed. The Batcher is created once since it is memory
 * expensive.
 */
class MyGame : Game(), ISystemEventListener {

    // Nested rather than in the companion object: a nested (non-inner) enum is reached as
    // MyGame.ScreenType.MainGame, which is how ~10 callers and MainHUD's
    // `import …MyGame.ScreenType.MainGame` already spell it. Moving it into the companion
    // would work too but buys nothing.
    enum class ScreenType {
        MainMenu,
        MainGame,
        LoadingGame,
        Settings,
        About
    }

    // lateinit: both are assigned in create(), and every read is in create()/dispose(), always after
    // create(). No caller outside the class reads them — checked across the codebase, including the
    // five move controllers — because GameScreen and each screen build their own SpriteBatch and
    // BitmapFont. They could therefore be private; they stay public.
    lateinit var batch: SpriteBatch

    lateinit var font: BitmapFont

    private var screenRequested: Screen? = null
    private var currentScreen: Screen? = null

    // lateinit: create() assigns all four before any code can read them (the same argument the
    // batch/font fields above already made), and dispose() never nulls them.
    private lateinit var mainMenuScreen: MainMenuScreen
    private lateinit var loadingScreen: LoadingScreen
    private lateinit var settingsScreen: SettingsScreen
    private lateinit var aboutScreen: AboutScreen

    // Stays nullable: the game screen is built on the first MainGame request and nulled again in
    // dispose(), so "not created yet" is a state callers test for.
    private var gameScreen: GameScreen? = null

    /**
     * check if a mapname is the default map or associated (house from village)
     *
     * @param aMapName the map name to test
     * @return true if it's a default map name or associated
     */
    fun isDefaultMapOrAssociated(aMapName: String?): Boolean {
        if (aMapName == null || aMapName.isEmpty())
            return false
        for (name in DEFAULT_MAP_NAME_OR_ASSOCIATED) {
            if (aMapName.compareTo(name) == 0)
                return true
        }

        return false
    }

    override fun onNewMapRequested(aMapId: String?, aTownPortalInfo: MapTownPortalInfo?) {
        // Both guards drop the request when there is no map on screen to move: gameScreen is only
        // built on the first MainGame request (and nulled again by dispose()), and getMap() is null
        // between the map unload and the next load. In both cases the request is dropped and this
        // listener stays quiet.
        val screen = gameScreen ?: return
        val currentMapName = screen.getMap()?.mapName ?: return
        screenRequested = loadingScreen
        preloadTargetMap(aMapId)
        if (aMapId != null && aMapId.compareTo(FINAL_PORTAL_TARGET_ID) == 0) {
            // unload current map
            screen.loadMap(null, currentMapName, aTownPortalInfo)
        } else {
            screen.loadMap(aMapId, currentMapName, aTownPortalInfo)
        }
    }

    override fun onMapReloadRequested(aMapId: String?, aFromMapId: String?) {
        // Same dead end as onNewMapRequested: no game screen yet, no map to reload onto.
        val screen = gameScreen ?: return
        screenRequested = loadingScreen
        preloadTargetMap(aMapId)
        screen.loadMap(aMapId, aFromMapId, null)
    }

    // Queues the target map's TMX load (no FINAL_PORTAL_TARGET pseudo-id, no null/empty id) so the
    // LoadingScreen frames covering this transition can pump it. The final GameMap build stays
    // synchronous — this only takes file IO + TMX parsing off the blocking frame.
    private fun preloadTargetMap(aMapId: String?) {
        val mapId = aMapId?.takeIf { it.isNotEmpty() && it != FINAL_PORTAL_TARGET_ID } ?: return
        AssetsUtility.preloadMapAsset(AssetsUtility.mapAssetPath(mapId))
    }

    override fun onMapLoaded(aMap: GameMap) {
        screenRequested = gameScreen
        when (aMap.mapName) {
            FINAL_MAP -> EventDispatcher.onStartDialog(DialogsManager.getDialog(FINAL_DIALOG_ID))
            ENDED_MAP -> EventDispatcher.onStartDialog(DialogsManager.getDialog(ENDED_DIALOG_ID))
        }
    }

    override fun onMapUnloaded(aMapName: String?) {
        if (aMapName != null && aMapName.compareTo(FINAL_MAP) == 0) {
            Profile.getInstance().gameMode = Profile.GAME_MODE.MODE_ENDED
            setScreen(ScreenType.About)
        }
    }

    override fun onNewSelectedEffect(aEffectType: Effect.Type?) {
        Profile.getInstance().selectedEffect = aEffectType
    }

    override fun onEffectFound(aEffectType: Effect.Type?) {
        // A null effect cannot fire in practice: the only caller is QuestManager, which iterates
        // aQuest.effectsReward (ArrayList<Effect.Type>, non-null elements). The `?: return` names that
        // case instead of asserting it away.
        val effectType = aEffectType ?: return
        Profile.getInstance().availableEffects.add(effectType)
    }

    override fun onNewHelpPage() {
        // Deliberately empty: this listener takes no action on a help-page request.
    }

    // setScreen(ScreenType) sits next to the inherited Game.setScreen(Screen). The overload is kept
    // rather than renamed: ~8 call sites (MainHUD, MainMenuScreen, AboutScreen, SettingsScreen)
    // already call it by that name, and Kotlin resolves the two by argument type.
    fun setScreen(screenType: ScreenType?) {
        // screenType is a nullable parameter, and `when` is not exhaustive over a runtime-null enum
        // without an arm for it, so the main-menu fallback stays explicit.
        when (screenType) {
            ScreenType.MainMenu -> screenRequested = mainMenuScreen
            ScreenType.LoadingGame -> screenRequested = loadingScreen
            ScreenType.Settings -> screenRequested = settingsScreen
            ScreenType.About -> screenRequested = aboutScreen
            ScreenType.MainGame -> {
                if (gameScreen == null) {
                    screenRequested = loadingScreen
                    val newScreen = GameScreen()
                    gameScreen = newScreen
                    loadDefaultMap(newScreen)
                } else {
                    screenRequested = gameScreen
                }
            }

            null -> {
                // A null ScreenType falls back to the main menu. With the null case named, the when is
                // exhaustive over ScreenType? — no else left to hide a new ScreenType in.
                screenRequested = mainMenuScreen
            }
        }
    }

    // Nullable return: getScreenType returns null for MainGame until the first MainGame request.
    // Callers all cast (`as GameScreen`) or null-test right after.
    fun getScreenType(screenType: ScreenType?): Screen? {
        return when (screenType) {
            ScreenType.MainMenu -> mainMenuScreen
            ScreenType.LoadingGame -> loadingScreen
            ScreenType.MainGame -> gameScreen
            ScreenType.Settings -> settingsScreen
            ScreenType.About -> aboutScreen
            null -> mainMenuScreen
        }
    }

    override fun create() {
        Gdx.app.setLogLevel(Application.LOG_DEBUG)

        instance = this
        GenericUI.createInstance()
        batch = SpriteBatch()
        //Use LibGDX's default Arial font.
        font = BitmapFont()
        mainMenuScreen = MainMenuScreen()
        loadingScreen = LoadingScreen()
        settingsScreen = SettingsScreen()
        aboutScreen = AboutScreen()
        currentScreen = mainMenuScreen
        screenRequested = mainMenuScreen

        setScreen(mainMenuScreen)

        EventDispatcher.addSystemEventListener(this)
    }

    override fun render() {
        super.render() //important!
        // === and !== on purpose: these are Screen reference comparisons, and Kotlin's == / != would be
        // equals(). No Screen here overrides equals, so both spellings agree — but the reference test
        // is what the game does.
        if (currentScreen !== screenRequested) {
            currentScreen = screenRequested
            setScreen(currentScreen)
        }
        val screen = gameScreen
        if (currentScreen !== screen && screen != null && screen.isUnloading()) {
            screen.render(Gdx.graphics.getDeltaTime())
        }
    }

    fun newProfile() {
        GameSession.createNewSession()
        Profile.newProfile()
        QuestManager.restoreQuestsFromProfile()
        gameScreen?.dispose()
        val newScreen = GameScreen()
        gameScreen = newScreen
        loadDefaultMap(newScreen)
    }

    private fun loadDefaultMap(gameScreen: GameScreen) {
        // Takes the screen as a parameter: both callers (setScreen(MainGame) and newProfile()) have
        // just built a fresh GameScreen, so this reads a plain non-null argument rather than the
        // nullable field.
        when (Profile.getInstance().gameMode) {
            Profile.GAME_MODE.MODE_ENDED -> gameScreen.loadMap(ENDED_MAP, null, null)
            Profile.GAME_MODE.MODE_FINAL -> gameScreen.loadMap(FINAL_MAP, null, null)
            else -> {
                // Profile.locationProfile is a non-nullable property, so only mapId can still be
                // missing here: the mapId test is the only one this branch needs.
                val location = Profile.getInstance().locationProfile

                if (location.mapId == null) {
                    gameScreen.loadMap(INIT_MAP_START, null, null)
                } else {
                    gameScreen.loadMap(location.mapId, location.fromMapId, null)
                }
            }
        }
    }

    override fun dispose() {

        EventDispatcher.removeSystemEventListener(this)
        batch.dispose()
        font.dispose()
        mainMenuScreen.dispose()
        loadingScreen.dispose()
        settingsScreen.dispose()
        aboutScreen.dispose()
        gameScreen?.let {
            it.dispose()
            gameScreen = null
        }
    }

    fun exit() {
        dispose()
        Gdx.app.exit()
    }

    companion object {

        const val SCALE_FACTOR = 1.0F / 32.0F
        const val DEFAULT_MAP_NAME = "village"

        // private + suppressed: nothing outside this class reads it. Kept because
        // isDefaultMapOrAssociated is public API and the list is its definition.
        @Suppress("const", "unused")
        private val DEFAULT_MAP_NAME_OR_ASSOCIATED = arrayOf(
            DEFAULT_MAP_NAME, "home", "house1", "house2", "house3", "village_tower1", "village_tower2"
        )

        const val INIT_MAP_START = "home"
        const val FINAL_MAP = "village_final"
        const val ENDED_MAP = "ended"
        const val QUEST_START_ID = "quest_start"
        const val QUEST_EFFECT_ID = "quest_obtain_portal"
        const val QUEST_HELP_BOOK_ID = "quest_help_book"
        const val QUEST_FINAL_ID = "quest_final"
        const val FINAL_DIALOG_ID = "final_finished_dialog"
        const val FINAL_PORTAL_TARGET_ID = "FINAL_PORTAL_TARGET"
        const val ENDED_DIALOG_ID = "thats_all_folks_dialog"

        // lateinit: create() assigns it before anything can read it, and touching it earlier is a bug
        // that now says so (UninitializedPropertyAccessException). The setter is private: the instance
        // belongs to the lifecycle of the Application, not to callers.
        lateinit var instance: MyGame
            private set
    }
}
