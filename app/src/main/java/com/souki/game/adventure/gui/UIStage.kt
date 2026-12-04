package com.souki.game.adventure.gui

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.utils.viewport.Viewport
import com.souki.game.adventure.Settings
import com.souki.game.adventure.gui.challenge.ChallengeUI

/**
 * Created by gwalarn on 16/11/16.
 */
class UIStage : Stage {

    companion object {
        private var sInstance: UIStage? = null

        @Synchronized
        @JvmStatic
        fun createInstance(aViewPort: Viewport) {
            sInstance = UIStage(aViewPort)
        }

        // !! as before: the Java returned the field and every caller — InteractionChallenge, MainHUD,
        // the challenge panels — dereferenced it without a test. GameScreen creates the stage before any
        // of them runs.
        @JvmStatic
        fun getInstance(): UIStage = sInstance!!
    }

    private var mChallengeUI: ChallengeUI? = null
    private var mMainHUD: MainHUD? = null

    // The Java called a bare `init()` from all three constructors, and that resolved through
    // `import static com.badlogic.gdx.physics.box2d.Box2D.init` — it is libGDX's compatibility no-op,
    // not a local method (the natives load in Box2D's static initializer). Reproduced as the explicit
    // call it always was, so the stage still touches Box2D at creation.
    private fun initBox2D() {
        Box2D.init()
    }

    constructor() : super() {
        initBox2D()
    }

    /**
     * Creates a stage with the specified viewport. The stage will use its own [Batch] which will be
     * disposed when the stage is disposed.
     */
    constructor(viewport: Viewport) : super(viewport) {
        initBox2D()
    }

    /**
     * Creates a stage with the specified viewport and batch. This can be used to avoid creating a new
     * batch (which can be somewhat slow) if multiple stages are used during an application's life time.
     *
     * @param batch Will not be disposed if [dispose] is called, handle disposal yourself.
     */
    constructor(viewport: Viewport, batch: Batch) : super(viewport, batch) {
        initBox2D()
    }

    @Synchronized
    fun closeChallengeUI() {
        val challengeUI = mChallengeUI
        if (challengeUI != null) {
            root.removeActor(challengeUI)
            mChallengeUI = null
        }
    }

    @Synchronized
    fun getChallengeUIOpened(): ChallengeUI? = mChallengeUI

    @Synchronized
    fun openChallengeUI(aChallengeUI: ChallengeUI?) {
        closeChallengeUI()
        if (aChallengeUI != null) {
            // The parameter in a local: the field is nullable, which is what the four `!!` re-reads of
            // the Java were spelling.
            mChallengeUI = aChallengeUI
            addActor(aChallengeUI)
            aChallengeUI.setSize(
                (Settings.TARGET_WIDTH - 20) / 2f,
                (Settings.TARGET_HEIGHT - 64 - 25).toFloat(),
            )
            aChallengeUI.setPosition((Settings.TARGET_WIDTH / 2 + 10).toFloat(), 64f)
            aChallengeUI.layout()
        }
    }

    fun setHUD(aMainHUD: MainHUD?) {
        removeHUD()
        if (aMainHUD != null) {
            mMainHUD = aMainHUD
            addActor(mMainHUD)
        }
    }

    fun removeHUD() {
        val mainHUD = mMainHUD
        if (mainHUD != null) {
            root.removeActor(mainHUD)
            mainHUD.destroy()
            mMainHUD = null
        }
    }

    fun getMainHUD(): MainHUD? = mMainHUD
}
