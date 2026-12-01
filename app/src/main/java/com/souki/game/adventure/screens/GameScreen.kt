package com.souki.game.adventure.screens

import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.EntitySystem
import com.badlogic.ashley.core.Family
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.InputProcessor
import com.badlogic.gdx.Screen
import com.badlogic.gdx.assets.AssetManager
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.TimeUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.souki.game.adventure.CharacterMoveController5
import com.souki.game.adventure.Settings
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.InputComponent
import com.souki.game.adventure.entity.systems.CollisionInteractionSystem
import com.souki.game.adventure.entity.systems.CollisionObstacleSystem
import com.souki.game.adventure.entity.systems.InteractionSystem
import com.souki.game.adventure.entity.systems.MovementSystem
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.MainHUD
import com.souki.game.adventure.gui.UIStage
import com.souki.game.adventure.map.GameMap
import com.souki.game.adventure.map.MapTownPortalInfo
import com.souki.game.adventure.quests.QuestManager

/**
 * Created by gwalarn on 16/11/16.
 */
class GameScreen : Screen, GestureDetector.GestureListener, InputProcessor {

    companion object {
        // Public, as the Java's `public final static String TAG` was.
        @Suppress("unused")
        const val TAG = "GameScreen"

        private const val IRIS_DURATION = 1f

        // Left over from the fixed-step physics loop the Java no longer runs: accumulator and
        // physicsDeltaTime below are the other two remnants. Kept so wave 9 can see what is dead.
        @Suppress("unused")
        private const val VELOCITY_ITERATIONS = 6

        @Suppress("unused")
        private const val POSITION_ITERATIONS = 2
    }

    // The Java nested class held three public fields and nothing else, and only ever lived in
    // mLoadMapInfo; a private data holder is the same thing with the same lifetime.
    private class LoadMapInfo {
        var mTargetMapId: String? = null
        var mFromMapId: String? = null
        var mTownPortalInfo: MapTownPortalInfo? = null
    }

    // Public and uninitialised, exactly as the Java had them: both were only ever written by resize()
    // and read by nobody else in the project (checked by find_usages). They had stayed public through
    // wave 7 out of caution for the five move controllers, but those are Kotlin now (wave 8) and do NOT
    // read either field — so these are effectively dead public state. The @JvmField is no longer guarding
    // a Java field access; dropping it, narrowing to private, or deleting the pair is wave 9's call.
    @JvmField
    var viewport: Rectangle? = null

    @JvmField
    var orientation = 0

    private var map: GameMap? = null

    private val camera: OrthographicCamera
    private val uiCamera: OrthographicCamera
    private val bobController: CharacterMoveController5
    private val assetManager: AssetManager
    private val font: BitmapFont
    private val batch: SpriteBatch
    private val pathRenderer: ShapeRenderer

    private var mIsUnloading = false
    private var mLoadMapInfo: LoadMapInfo? = null
    private var mIsIrisRunning = false
    private var mIsIrisReload = false
    private var mIrisTime = 0f
    private val mIrisRenderer: ShapeRenderer
    private var mIrisTriX = Array<Array<Vector3>>()
    private var mIrisTriY = Array<Array<Vector3>>()

    private val mIrisCircleSmoothness = 62 // the higher the more smooth the circle
    private var IRIS_OUTERBOUND = 500f // the higher this is, the further is expands 'out' at its fullest
    private val IRIS_INNERBOUND = 1f
    private var mIrisCurrentBound = IRIS_OUTERBOUND // where it currently is at

    private val mPathSpotRenderer: ShapeRenderer
    private var mSpot: Shape<*>? = null
    private var accumulator = 0.0
    private var currentTime = 0.0

    @Suppress("unused")
    private var physicsDeltaTime = 1.0f / 60.0f

    private val mInputMultiplexer = InputMultiplexer()

    init {
        val w = Gdx.graphics.getWidth()
        val h = Gdx.graphics.getHeight()

        camera = OrthographicCamera()
        // Two integer divisions, exactly as the Java wrote them (15 / (h / 480), both operands int), and
        // just as unused: setToOrtho below takes the literal 10f. Kept to keep the expression reviewable.
        @Suppress("UNUSED_VARIABLE")
        val worldViewPortHeight = (15 / (h / Settings.TARGET_HEIGHT)).toFloat()
        camera.setToOrtho(false, (w / h) * 10f, 10f)

        uiCamera = OrthographicCamera(Settings.TARGET_WIDTH.toFloat(), Settings.TARGET_HEIGHT.toFloat())
        mIrisRenderer = ShapeRenderer()
        createIrisWipe()

        font = BitmapFont()
        batch = SpriteBatch()
        pathRenderer = ShapeRenderer()
        pathRenderer.setAutoShapeType(true)
        pathRenderer.setProjectionMatrix(camera.combined)
        mPathSpotRenderer = ShapeRenderer()
        // 0x80ff00ff is a 32-bit hex literal: Java read it as an Int, Kotlin types it as a Long, so the
        // explicit toInt keeps the same rgba8888 constructor the Java called.
        mPathSpotRenderer.setColor(Color(0x80ff00ff.toInt()))
        mPathSpotRenderer.setAutoShapeType(true)
        mPathSpotRenderer.setProjectionMatrix(camera.combined)

        accumulator = 0.0
        currentTime = TimeUtils.millis() / 1000.0

        QuestManager.getInstance()

        assetManager = AssetManager()

        UIStage.createInstance(
            ExtendViewport(
                Settings.TARGET_WIDTH.toFloat(),
                Settings.TARGET_HEIGHT.toFloat(),
                uiCamera,
            ),
        )

        UIStage.getInstance().setHUD(MainHUD())

        bobController = CharacterMoveController5(camera)
        val gd = GestureDetector(bobController)

        mInputMultiplexer.addProcessor(UIStage.getInstance())
        mInputMultiplexer.addProcessor(gd)
        val gd2 = GestureDetector(this)
        mInputMultiplexer.addProcessor(gd2)

    }

    fun setSpotShape(aSpot: Shape<*>?) {
        mSpot = aSpot
    }

    // Nullable: the four move controllers pass null between taps, and MapAndSpritesRenderer2 — the only
    // Kotlin reader — already tests the result. The Java had no annotation, so it lied either way.
    fun getSpotShape(): Shape<*>? = mSpot

    private fun releaseMap() {
        val currentMap = map
        if (currentMap != null) {
            EventDispatcher.getInstance().onMapUnloaded(currentMap.mapName)
            currentMap.playMusic(false)
            currentMap.destroy()
            EntityEngine.destroyInstance()
            map = null
        }
    }

    fun loadMap(aTargetMapId: String?, aFromMapId: String?, aTownPortalInfo: MapTownPortalInfo?) {
        mIsIrisReload = false
        mIsIrisRunning = true
        mIrisTime = 0f
        mLoadMapInfo = LoadMapInfo().apply {
            mTargetMapId = aTargetMapId
            mFromMapId = aFromMapId
            mTownPortalInfo = aTownPortalInfo
        }
        if (map != null) {
            mIsUnloading = true
            mIsIrisReload = true
            return
        }

        releaseMap()
        internalLoadMap()
    }

    private fun internalLoadMap() {
        val info = mLoadMapInfo ?: return
        val targetMapId = info.mTargetMapId ?: return

        EntityEngine.createInstance()
        EntityEngine.getInstance()!!.addSystem(MovementSystem())
        EntityEngine.getInstance()!!.addSystem(CollisionObstacleSystem())
        EntityEngine.getInstance()!!.addSystem(InteractionSystem())
        EntityEngine.getInstance()!!.addSystem(CollisionInteractionSystem())
        map = GameMap(targetMapId, info.mFromMapId, camera, info.mTownPortalInfo)
        bobController.setMap(map)
        EventDispatcher.getInstance().onMapLoaded(map)
        map!!.playMusic(true)
    }

    override fun show() {

        if (map != null) {
            map!!.playMusic(true)
        }
        Gdx.input.inputProcessor = mInputMultiplexer
        val engine = EntityEngine.getInstance()
        if (engine != null && engine.systems.size() == 0) {
            engine.addSystem(MovementSystem())
            engine.addSystem(CollisionObstacleSystem())
            engine.addSystem(InteractionSystem())
            engine.addSystem(CollisionInteractionSystem())
        }
    }

    override fun hide() {
        if (map != null) {
            map!!.playMusic(false)
        }
        Gdx.input.inputProcessor = null
        val engine = EntityEngine.getInstance()
        if (engine != null) {
            removeSystem(engine, MovementSystem::class.java)
            removeSystem(engine, CollisionObstacleSystem::class.java)
            removeSystem(engine, CollisionInteractionSystem::class.java)
            removeSystem(engine, InteractionSystem::class.java)
        }
    }

    // Ashley's removeSystem wants the instance; the Java fetched each one with getSystem(X.class) inside
    // the call. Same lookup, same order of evaluation, one fewer line of repetition.
    private fun removeSystem(engine: com.badlogic.ashley.core.Engine, systemType: Class<out EntitySystem>) {
        engine.removeSystem(engine.getSystem(systemType))
    }

    fun isUnloading(): Boolean = mIsUnloading

    override fun render(delta: Float) {

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        if (!mIsUnloading) {
            UIStage.getInstance().act(delta)

            EntityEngine.getInstance()?.update(delta /*Time*/)
        }

        val currentMap = map
        currentMap?.render()
        if (!mIsUnloading) {
            pathRenderer.setProjectionMatrix(camera.combined)
            // The Java called map.getPlayer().getHero() with no guards here; a frame rendered between
            // the map being built and the player being added threw, and still does.
            val hero = currentMap!!.getPlayer()!!.getHero()
            val heroPath = hero.getPath()
            val bobPath = bobController.getPath()
            if (heroPath != null) {
                pathRenderer.begin()
                heroPath.render(pathRenderer)
                pathRenderer.end()
            } else if (bobPath != null) {
                pathRenderer.begin()
                bobPath.render(pathRenderer)
                pathRenderer.end()
            }
            batch.begin()
            val spot = mSpot
            if (spot != null) {
                batch.setProjectionMatrix(camera.combined)

                batch.setColor(Color.YELLOW)
                batch.enableBlending()
                hero.renderShadowed(spot.getX(), spot.getY(), batch)
            }

            batch.end()
        }

        UIStage.getInstance().draw()

        if (mIsIrisRunning) {
            mIrisTime += delta
            drawIris(mIrisTime)
            if (mIrisTime >= IRIS_DURATION) {
                if (mIsIrisReload) {
                    mIsIrisReload = false
                    mIrisTime = 0f
                } else {
                    mIsIrisRunning = false
                }
                if (mIsUnloading) {
                    mIsUnloading = false
                    releaseMap()
                    internalLoadMap()
                }
            }
        }
    }

    override fun resize(width: Int, height: Int) {
        val aspectRatio = width.toFloat() / height.toFloat()
        var scale = 1f
        val crop = Vector2(0f, 0f)

        // The parentheses around the subtraction matter: the Java divided the *letterboxed* extent by 2,
        // not the scale term alone.
        if (aspectRatio > Settings.ASPECT_RATIO) {
            scale = height.toFloat() / Settings.TARGET_HEIGHT.toFloat()
            crop.x = (width - Settings.TARGET_WIDTH * scale) / 2f
        } else if (aspectRatio < Settings.ASPECT_RATIO) {
            scale = width.toFloat() / Settings.TARGET_WIDTH.toFloat()
            crop.y = (height - Settings.TARGET_HEIGHT * scale) / 2f
        } else {
            scale = width.toFloat() / Settings.TARGET_WIDTH.toFloat()
        }

        val w = Settings.TARGET_WIDTH * scale
        val h = Settings.TARGET_HEIGHT.toFloat() * scale

        viewport = Rectangle(crop.x, crop.y, w, h)
        orientation = if (height > width) 0 else 1
    }

    override fun pause() = Unit

    override fun resume() = Unit

    @Suppress("unused")
    fun getCamera(): Camera = camera

    fun getMap(): GameMap? = map

    override fun dispose() {

        UIStage.getInstance().removeHUD()

        map?.destroy()
        EntityEngine.destroyInstance()
    }

    override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean = false

    override fun mouseMoved(i: Int, i1: Int): Boolean = false

    override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean = false

    // The Java's switch matched ESCAPE / BACK / MENU and did nothing but a commented-out screen change,
    // then fell through to `return true`. Same here, with the dead switch dropped.
    override fun keyDown(keyCode: Int): Boolean = true

    override fun keyTyped(arg0: Char): Boolean = false

    override fun keyUp(arg0: Int): Boolean = false

    // Signature changed from scrolled(int) to scrolled(float, float) in libGDX 1.10+.
    override fun scrolled(amountX: Float, amountY: Float): Boolean = false

    // New abstract InputProcessor method in libGDX 1.12+.
    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean = false

    override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean = false

    override fun touchDown(x: Float, y: Float, pointer: Int, button: Int): Boolean = false

    override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
        val curr = Vector3()
        camera.unproject(curr.set(x, y, 0f))

        val engine = EntityEngine.getInstance()
        if (engine != null) {
            val inputEntities = engine.getEntitiesFor(Family.all(InputComponent::class.java).get())
            for (i in 0 until inputEntities.size()) {
                val entity: Entity = inputEntities.get(i)
                val input = entity.getComponent(InputComponent::class.java)
                if (input.tap(x, y, count, button)) {
                    return true
                }
            }
        }
        return false
    }

    override fun longPress(x: Float, y: Float): Boolean = false

    override fun fling(velocityX: Float, velocityY: Float, button: Int): Boolean = false

    override fun pan(x: Float, y: Float, deltaX: Float, deltaY: Float): Boolean = false

    override fun panStop(x: Float, y: Float, pointer: Int, button: Int): Boolean = false

    override fun zoom(initialDistance: Float, distance: Float): Boolean = false

    override fun pinch(initialPointer1: Vector2?, initialPointer2: Vector2?, pointer1: Vector2?, pointer2: Vector2?): Boolean = false

    override fun pinchStop() = Unit

    private fun createIrisWipe() {
        /*
         * create two arrays of arrays for circle triangles
         */
        mIrisTriX = Array()
        mIrisTriY = Array()

        /*
         * this is angle "slice" for each triangle that makes up the circle
         */
        val step = 360f / mIrisCircleSmoothness

        var angle = 0f
        while (angle < 360) {
            // first vertex
            val x1 = Math.cos(Math.toRadians(angle.toDouble())).toFloat()
            val y1 = Math.sin(Math.toRadians(angle.toDouble())).toFloat()

            // second vertex
            val x2 = Math.cos(Math.toRadians((angle + step).toDouble())).toFloat()
            val y2 = Math.sin(Math.toRadians((angle + step).toDouble())).toFloat()

            // third vertex
            val x3 = Math.cos(Math.toRadians((angle + step * 2f).toDouble())).toFloat()
            val y3 = Math.sin(Math.toRadians((angle + step * 2f).toDouble())).toFloat()

            // combined, these give the vertices of the triangle to draw later
            val tempTriX = Array<Vector3>()
            tempTriX.add(Vector3(x1, x2, x3))
            mIrisTriX.add(tempTriX)

            val tempTriY = Array<Vector3>()
            tempTriY.add(Vector3(y1, y2, y3))
            mIrisTriY.add(tempTriY)

            angle += step
        }
    }

    private fun drawIris(time: Float) {
        // http://sloppycoding.com/index.php/java-libgdx/iris-wipe/
        mIrisCurrentBound = if (mIsIrisReload) {
            IRIS_OUTERBOUND - (time * (IRIS_OUTERBOUND - IRIS_INNERBOUND) / IRIS_DURATION)
        } else {
            IRIS_INNERBOUND + (time * (IRIS_OUTERBOUND - IRIS_INNERBOUND) / IRIS_DURATION)
        }
        mIrisRenderer.setProjectionMatrix(uiCamera.combined)
        mIrisRenderer.setColor(Color.BLACK)
        mIrisRenderer.begin(ShapeRenderer.ShapeType.Filled)
        val halfScreenWidth = uiCamera.position.x
        val halfScreenHeight = uiCamera.position.y

        val blackColor = Color.BLACK
        for (v in 0 until mIrisTriX.size) {
            // Each entry is a one-element array holding a Vector3 whose x/y/z are the three vertices of
            // one slice — the shape the Java built and, unavoidably, the shape this reads.
            val triX = mIrisTriX.get(v).get(0)
            val triY = mIrisTriY.get(v).get(0)
            mIrisRenderer.triangle(
                triX.x * mIrisCurrentBound + halfScreenWidth,
                triY.x * mIrisCurrentBound + halfScreenHeight,
                triX.y * mIrisCurrentBound + halfScreenWidth,
                triY.y * mIrisCurrentBound + halfScreenHeight,
                triX.y * IRIS_OUTERBOUND + halfScreenWidth,
                triY.y * IRIS_OUTERBOUND + halfScreenHeight,
                blackColor, blackColor, blackColor,
            )

            mIrisRenderer.triangle(
                triX.y * mIrisCurrentBound + halfScreenWidth,
                triY.y * mIrisCurrentBound + halfScreenHeight,
                triX.y * IRIS_OUTERBOUND + halfScreenWidth,
                triY.y * IRIS_OUTERBOUND + halfScreenHeight,
                triX.z * IRIS_OUTERBOUND + halfScreenWidth,
                triY.z * IRIS_OUTERBOUND + halfScreenHeight,
                blackColor, blackColor, blackColor,
            )
        }

        mIrisRenderer.end()
    }
}
