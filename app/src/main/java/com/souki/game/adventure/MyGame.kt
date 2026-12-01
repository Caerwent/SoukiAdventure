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
    // MyGame.ScreenType.MainGame exactly as the Java reached the nested enum, which is how ~10 Kotlin
    // callers and MainHUD's `import …MyGame.ScreenType.MainGame` already spell it. Moving it into the
    // companion would have worked too but buys nothing.
    enum class ScreenType {
        MainMenu,
        MainGame,
        LoadingGame,
        Settings,
        About
    }

    // lateinit: the Java declared them uninitialised and assigned both in create(), and every read is
    // in create()/dispose(), always after create(). No caller outside the class reads them — checked
    // across .java and .kt, including the five move controllers — because GameScreen and each screen
    // build their own SpriteBatch and BitmapFont. They could therefore be private; they stay public,
    // as the Java had them. (No @JvmField here even though the Java had public fields: the annotation
    // cannot apply to a lateinit property, and with wave 8 there is no Java caller left to serve.)
    lateinit var batch: SpriteBatch

    lateinit var font: BitmapFont

    // Written by the two map-request handlers, read by nobody — dead in the Java as well, where the
    // field existed only to be assigned false twice. Kept so the field list stays reviewable; wave 9
    // can drop it along with the two assignments.
    @Suppress("unused")
    private var mIsGameReadyToBeShown = true
    private var mScreenRequested: Screen? = null
    private var mCurrentScreen: Screen? = null

    private var mMainMenuScreen: MainMenuScreen? = null
    private var mLoadingScreen: LoadingScreen? = null
    private var mGameScreen: GameScreen? = null
    private var mSettingsScreen: SettingsScreen? = null
    private var mAboutScreen: AboutScreen? = null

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
        val gameScreen = mGameScreen
        if (gameScreen != null) {
            mScreenRequested = mLoadingScreen
            mIsGameReadyToBeShown = false
            if (aMapId != null && aMapId.compareTo(FINAL_PORTAL_TARGET_ID) == 0) {
                // unload current map
                gameScreen.loadMap(null, gameScreen.getMap()!!.mapName, aTownPortalInfo)
            } else {
                gameScreen.loadMap(aMapId, gameScreen.getMap()!!.mapName, aTownPortalInfo)
            }
        }
    }

    override fun onMapReloadRequested(aMapId: String?, aFromMapId: String?) {
        val gameScreen = mGameScreen
        if (gameScreen != null) {
            mScreenRequested = mLoadingScreen
            mIsGameReadyToBeShown = false
            gameScreen.loadMap(aMapId, aFromMapId, null)
        }
    }

    override fun onMapLoaded(aMap: GameMap?) {
        mScreenRequested = mGameScreen
        if (aMap != null && aMap.mapName.compareTo(FINAL_MAP) == 0) {
            EventDispatcher.getInstance().onStartDialog(DialogsManager.getInstance().getDialog(FINAL_DIALOG_ID))
        } else if (aMap != null && aMap.mapName.compareTo(ENDED_MAP) == 0) {
            EventDispatcher.getInstance().onStartDialog(DialogsManager.getInstance().getDialog(ENDED_DIALOG_ID))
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
        // The line that used to justify Profile.availableEffects being an ArrayList: MutableList erases
        // to java.util.List for javac, which has no add. Wave 8 removes that reason; the type stays
        // anyway (see Profile), and this call is what a MutableList would need too.
        //
        // !! : Profile.availableEffects is ArrayList<Effect.Type> with non-null elements, while the Java
        // accepted a null into List.add. The interface hands this method a nullable type, so the null
        // case is named here instead of being absorbed. It cannot fire in practice: the only caller is
        // QuestManager, which iterates aQuest.effectsReward (ArrayList<Effect.Type>, non-null elements).
        Profile.getInstance().availableEffects.add(aEffectType!!)
    }

    override fun onNewHelpPage() {
        // Empty in the Java too.
    }

    // The Java's setScreen(ScreenType) sits next to the inherited Game.setScreen(Screen). The overload
    // is kept rather than renamed: ~8 Kotlin call sites (MainHUD, MainMenuScreen, AboutScreen,
    // SettingsScreen) already call it by that name, and Kotlin resolves the two by argument type just
    // as Java's overload resolution did.
    fun setScreen(screenType: ScreenType?) {
        // The Java had a `default:` arm that fell back to the main menu. `when` is not exhaustive over a
        // runtime-null enum (screenType can be null from a Java caller), so the fallback stays explicit.
        when (screenType) {
            ScreenType.MainMenu -> mScreenRequested = mMainMenuScreen
            ScreenType.LoadingGame -> mScreenRequested = mLoadingScreen
            ScreenType.Settings -> mScreenRequested = mSettingsScreen
            ScreenType.About -> mScreenRequested = mAboutScreen
            ScreenType.MainGame -> {
                if (mGameScreen == null) {
                    mScreenRequested = mLoadingScreen
                    mGameScreen = GameScreen()
                    loadDefaultMap()
                } else {
                    mScreenRequested = mGameScreen
                }
            }

            else -> {
                mScreenRequested = mMainMenuScreen
            }
        }
    }

    // Nullable return, which the Java could not express: getScreenType returns null for MainGame until
    // the first MainGame request. The Kotlin callers all cast (`as GameScreen`) or null-test right
    // after, which is what the Java's unchecked cast was doing at runtime.
    fun getScreenType(screenType: ScreenType?): Screen? {
        return when (screenType) {
            ScreenType.MainMenu -> mMainMenuScreen
            ScreenType.LoadingGame -> mLoadingScreen
            ScreenType.MainGame -> mGameScreen
            ScreenType.Settings -> mSettingsScreen
            ScreenType.About -> mAboutScreen
            else -> mMainMenuScreen
        }
    }

    override fun create() {
        Gdx.app.setLogLevel(Application.LOG_DEBUG)

        s_instance = this
        GenericUI.createInstance()
        batch = SpriteBatch()
        //Use LibGDX's default Arial font.
        font = BitmapFont()
        mMainMenuScreen = MainMenuScreen()
        mLoadingScreen = LoadingScreen()
        mSettingsScreen = SettingsScreen()
        mAboutScreen = AboutScreen()
        mCurrentScreen = mMainMenuScreen
        mScreenRequested = mMainMenuScreen

        setScreen(mMainMenuScreen)

        EventDispatcher.getInstance().addSystemEventListener(this)
    }

    override fun render() {
        super.render() //important!
        // === and !== on purpose: the Java compared Screen references with !=, and Kotlin's != would be
        // equals(). No Screen here overrides equals, so both spellings agree — but the reference test is
        // what the game does, and this is the same class of bug as the String comparisons in wave 6c.
        if (mCurrentScreen !== mScreenRequested) {
            mCurrentScreen = mScreenRequested
            setScreen(mCurrentScreen)
        }
        val gameScreen = mGameScreen
        if (mCurrentScreen !== gameScreen && gameScreen != null && gameScreen.isUnloading()) {
            gameScreen.render(Gdx.graphics.getDeltaTime())
        }
    }

    fun newProfile() {
        GameSession.createNewSession()
        Profile.newProfile()
        QuestManager.getInstance().restoreQuestsFromProfile()
        mGameScreen?.dispose()
        mGameScreen = GameScreen()
        loadDefaultMap()
    }

    private fun loadDefaultMap() {
        // mGameScreen!! : every caller of this private function assigned a fresh GameScreen on the line
        // above (setScreen(MainGame) and newProfile()), and the Java dereferenced the field blind.
        val gameScreen = mGameScreen!!
        when (Profile.getInstance().gameMode) {
            Profile.GAME_MODE.MODE_ENDED -> gameScreen.loadMap(ENDED_MAP, null, null)
            Profile.GAME_MODE.MODE_FINAL -> gameScreen.loadMap(FINAL_MAP, null, null)
            else -> {
                // Not null-tested any more than the Java needed: Profile.locationProfile is a
                // non-nullable Kotlin property since wave 2, so only mapId can still be missing. The
                // Java's `location == null` arm was already dead once Profile was converted; the mapId
                // arm is the live one and is kept.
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

        EventDispatcher.getInstance().removeSystemEventListener(this)
        batch.dispose()
        font.dispose()
        mMainMenuScreen!!.dispose()
        mLoadingScreen!!.dispose()
        mSettingsScreen!!.dispose()
        mAboutScreen!!.dispose()
        mGameScreen?.let {
            it.dispose()
            mGameScreen = null
        }
    }

    fun exit() {
        dispose()
        Gdx.app.exit()
    }

    companion object {

        const val SCALE_FACTOR = 1.0F / 32.0F
        const val DEFAULT_MAP_NAME = "village"

        // private + suppressed: the Java had it protected static, and nothing outside this class reads
        // it (checked across .java and .kt). Kept because isDefaultMapOrAssociated is public API and
        // the list is its definition.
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

        private var s_instance: MyGame? = null

        // Non-null return: every Kotlin caller does MyGame.getInstance().setScreen(…) with no test,
        // because create() has always assigned the singleton before anything can ask. Same choice as
        // GenericUI.getInstance().
        @JvmStatic
        fun getInstance(): MyGame = s_instance!!
    }
}
