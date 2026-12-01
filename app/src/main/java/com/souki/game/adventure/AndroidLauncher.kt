package com.souki.game.adventure

import android.os.Bundle
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

/**
 * Since we are using libGDX, the engine allows us deploying the application to
 * different platforms. Therefore, this class is the corresponding launcher of
 * an Android application. It initialises the game as such.
 */
class AndroidLauncher : AndroidApplication() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration()
        initialize(MyGame(), config)
        // setCatchBackKey / setCatchMenuKey were removed from the Input interface in libGDX 1.10.
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.setCatchKey(Input.Keys.MENU, true)
    }

    // The FQN is unchanged by the conversion (com.souki.game.adventure.AndroidLauncher), so the
    // manifest entry `.AndroidLauncher` still resolves and neither the launcher shortcut nor the
    // activity is affected.
    //
    // The order matters and is the Java's. AndroidApplication.exit() does not call Gdx.app.exit():
    // it only posts finish() on the looper (gdx 1.13.5, AndroidApplication L.385-392). So this
    // queues a finish that the killProcess below — running right here, on the calling thread —
    // pre-empts. MyGame.exit() is therefore never reached from here, which is also what the Java did.
    // Nothing is "fixed": no Gdx.app.exit() is added and killProcess is not deferred.
    override fun exit() {
        super.exit()
        android.os.Process.killProcess(android.os.Process.myPid())
    }
}
