package com.souki.game.adventure.map

import com.badlogic.ashley.core.ComponentMapper
import com.badlogic.ashley.core.Entity
import com.badlogic.ashley.core.Family
import com.badlogic.ashley.utils.ImmutableArray
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Sprite
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.maps.Map
import com.badlogic.gdx.maps.MapObject
import com.badlogic.gdx.maps.MapProperties
import com.badlogic.gdx.maps.objects.PolygonMapObject
import com.badlogic.gdx.maps.objects.PolylineMapObject
import com.badlogic.gdx.maps.objects.RectangleMapObject
import com.badlogic.gdx.maps.objects.TextureMapObject
import com.badlogic.gdx.maps.tiled.TiledMap
import com.badlogic.gdx.math.Polygon
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.GdxRuntimeException
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.audio.AudioEvent
import com.souki.game.adventure.audio.AudioManager
import com.souki.game.adventure.box2d.PathHero
import com.souki.game.adventure.box2d.PathMap
import com.souki.game.adventure.box2d.PolygonShape
import com.souki.game.adventure.box2d.Shape
import com.souki.game.adventure.box2d.ShapeUtils
import com.souki.game.adventure.entity.EntityEngine
import com.souki.game.adventure.entity.components.CollisionEffectComponent
import com.souki.game.adventure.entity.components.CollisionInteractionComponent
import com.souki.game.adventure.entity.components.CollisionObstacleComponent
import com.souki.game.adventure.entity.components.ICollisionObstacleHandler
import com.souki.game.adventure.entity.components.InteractionComponent
import com.souki.game.adventure.entity.components.LightComponent
import com.souki.game.adventure.entity.components.PathComponent
import com.souki.game.adventure.entity.components.TransformComponent
import com.souki.game.adventure.entity.components.VelocityComponent
import com.souki.game.adventure.entity.components.VisualComponent
import com.souki.game.adventure.events.EventDispatcher
import com.souki.game.adventure.gui.challenge.ChallengeUI
import com.souki.game.adventure.interactions.IInteraction
import com.souki.game.adventure.interactions.InteractionChallenge
import com.souki.game.adventure.interactions.InteractionFactory
import com.souki.game.adventure.interactions.InteractionMapping
import com.souki.game.adventure.interactions.InteractionMappingManager
import com.souki.game.adventure.interactions.InteractionPortal
import com.souki.game.adventure.persistence.LocationProfile
import com.souki.game.adventure.persistence.MapProfile
import com.souki.game.adventure.persistence.PersistenceProvider
import com.souki.game.adventure.persistence.Profile
import com.souki.game.adventure.player.Player
import com.souki.game.adventure.quests.QuestManager
import net.dermetfan.gdx.math.BayazitDecomposer
import net.dermetfan.gdx.math.GeometryUtils
import java.util.Arrays

/**
 * Created by vincent on 20/01/2017.
 */

// One loaded Tiled map: its tiles, its collision and z-index shapes, its paths, the items on the
// ground and the interactions standing on it, plus the light pass drawn over it all. A map is built
// from scratch on every arrival (GameScreen.loadMap), it is not kept in memory between visits.
//
// CONVERTED AS A CONSTRUCTOR-WORKING CLASS — the Java constructor loads the map, builds everything and
// can bail out halfway. See the note on the init block.
//
// The constructor of the Java version could `return` early when the .tmx failed to load, leaving every
// field after that point null and mIsInitialized false. A Kotlin init block cannot return, so the same
// early exit is written as the if/else below: same statements, same order, and in the failure path the
// same fields stay null. Order matters here — getMapProfile/updateMapProfile write save.json before the
// assets are touched, and buildMapInteractions must run before the portals are placed.
//
// getMapName() is the `mapName` property (its generated getter is exactly the Java signature, and
// Kotlin callers such as Interaction read `.mapName`). getPlayer/getFromMapId stay functions because a
// property named after them would collide with the hand-written accessor the Java callers use, and the
// backing fields keep their m-prefixed names.
class GameMap(aMapName: String, aFromMap: String?, aCamera: OrthographicCamera, aTownPortalInfo: MapTownPortalInfo?) :
    ICollisionObstacleHandler {

    private var map: TiledMap? = null

    var mapName: String = aMapName
        private set

    private var mFromMapId: String? = aFromMap

    private var renderer: MapAndSpritesRenderer2? = null

    // Assigned after the load guard, exactly where the Java assigned it, so a map that failed to load
    // leaves it null there too.
    private var mCamera: OrthographicCamera? = null

    private val mBodiesZindex: HashMap<String, Array<Shape<*>>> = HashMap()
    private var mBodiesCollision: Array<Shape<*>> = Array()

    private val mCollisions: Array<CollisionObstacleComponent> = Array()
    private var mItems: Array<IItemInteraction> = Array()
    private var mInteractions: Array<IInteraction> = Array()
    private var mPaths: HashMap<String, PathMap> = HashMap()
    private val mInteractionMappingManager = InteractionMappingManager()

    private var mIsInitialized = false

    private var mPlayer: Player? = null
    private var mMusic: String? = null

    private var mMapWidth = 0
    private var mMapTileWidth = 0
    private var mMapHeight = 0
    private var mMapTileHeight = 0

    private var mIsZoomOut = false
    private var mCamXBeforeZoomOut = 0f
    private var mCamYBeforeZoomOut = 0f

    private var mLightTexture: Texture? = null
    private var mLightSprite: Sprite? = null
    private var mLightFrameBuffer: FrameBuffer? = null
    private var mLightSpriteBatch: SpriteBatch? = null
    private val cm: ComponentMapper<LightComponent> = ComponentMapper.getFor(LightComponent::class.java)

    init {
        var firstMapEntrance = false
        var mapProfile = Profile.getInstance().getMapProfile(mapName)
        if (mapProfile == null) {
            firstMapEntrance = true
            mapProfile = MapProfile()
            Profile.getInstance().updateMapProfile(mapName, mapProfile)
        }
        val filename = "data/maps/$mapName.tmx"
        AssetsUtility.loadMapAsset(filename)
        if (AssetsUtility.isAssetLoaded(filename)) {
            map = AssetsUtility.getMapAsset(filename)
        } else {
            Gdx.app.debug(TAG, "Map not loaded")
        }

        if (map != null) {
            mCamera = aCamera
            val mapProperties = map!!.getProperties()
            // Integer::class.java and not Int::class.java: gdx checks the read value with
            // type.isInstance(value), and int.class.isInstance(aBoxedInteger) is false — asking for the
            // primitive type makes every one of these four lookups throw. The .toInt() is the unboxing
            // Java did implicitly.
            mMapWidth = mapProperties.get("width", Integer::class.java).toInt()
            mMapTileWidth = mapProperties.get("tilewidth", Integer::class.java).toInt()
            mMapHeight = mapProperties.get("height", Integer::class.java).toInt()
            mMapTileHeight = mapProperties.get("tileheight", Integer::class.java).toInt()
            mMapWidth = (mMapWidth * mMapTileWidth * MyGame.SCALE_FACTOR).toInt()
            mMapHeight = (mMapHeight * mMapTileHeight * MyGame.SCALE_FACTOR).toInt()

            if (PersistenceProvider.getInstance().settings!!.musicActivated) {
                mMusic = mapProperties.get("music", String::class.java)
                val music = mMusic
                if (music != null && music.isNotEmpty()) {
                    // The key is a lookup into the strings bundle, not a file name.
                    val musicKey = AssetsUtility.getString(music)!!
                    mMusic = musicKey
                    AudioManager.getInstance().onAudioEvent(AudioEvent(AudioEvent.Type.MUSIC_LOAD, musicKey))
                }
            }
            mPlayer = Player(this)
            mPlayer!!.getHero().setCamera(mCamera)
            mPlayer!!.getHero().setPath(null)
            mPaths = buildPaths(map!!, "path")
            mItems = buildItems(map!!, "items")
            mInteractionMappingManager.loadMappingFile("data/interactions/${mapName}_interactions_mapping.json")
            buildMapInteractions(map!!, "interactions")

            val isMapBackWithTownPortal =
                aTownPortalInfo != null && aTownPortalInfo.originMap!!.compareTo(mapName) == 0 && !aTownPortalInfo.isCheckpoint
            val isCurrentMapIsDefault = mapName.compareTo(MyGame.DEFAULT_MAP_NAME) == 0
            val isCheckpointPortal = aTownPortalInfo != null && aTownPortalInfo.isCheckpoint

            val locationProfile = LocationProfile()
            locationProfile.mapId = mapName

            if (isMapBackWithTownPortal) {
                sTownPortalInfo = null
                // set hero at the town portal position
                mPlayer!!.getHero().setPosition(aTownPortalInfo.x, aTownPortalInfo.y)
                tryToSetCameraAtPosition(aTownPortalInfo.x, aTownPortalInfo.y)
                mPlayer!!.getHero().launchTownPortalArrivalEffect(aTownPortalInfo)
            }
            if (isCheckpointPortal) {
                for (interaction in mInteractions) {
                    if (interaction.getType() == IInteraction.Type.CHALLENGE &&
                        // getChallengeType() with parentheses: InteractionChallenge is Kotlin now, so its
                        // hand-written getter is a plain function and the property syntax no longer exists.
                        (interaction as InteractionChallenge).getChallengeType() == ChallengeUI.ChallengeType.PORTAL_CHECKPOINT
                    ) {
                        sTownPortalInfo = null
                        mPlayer!!.getHero().setPosition(interaction.getX(), interaction.getY())
                        tryToSetCameraAtPosition(interaction.getX(), interaction.getY())
                        mPlayer!!.getHero().launchTownPortalArrivalEffect(aTownPortalInfo)
                    }
                }
            }
            if (aTownPortalInfo == null) {
                locationProfile.fromMapId = aFromMap
            }
            Profile.getInstance().locationProfile = locationProfile

            var defaultPortal: InteractionPortal? = null
            var arrivalPortal: InteractionPortal? = null
            for (control in mInteractions) {
                if (control.getType() == IInteraction.Type.PORTAL) {
                    val portal = control as InteractionPortal

                    if (portal.isDefaultStart()) {
                        defaultPortal = portal
                    }
                    val isDefaultCase = aFromMap == null && portal.isDefaultStart()
                    val isPortalToPortalCase = aTownPortalInfo == null && aFromMap != null &&
                            portal.getTargetMapId() != null && portal.getTargetMapId()!!.compareTo(aFromMap) == 0
                    val isDefaultMapArrivalFromTownPortal =
                        aTownPortalInfo != null && isCurrentMapIsDefault && portal.isDefaultStart()
                    if (isDefaultCase || isPortalToPortalCase || isDefaultMapArrivalFromTownPortal) {
                        mPlayer!!.getHero().setPosition(control.getX(), control.getY())
                        tryToSetCameraAtPosition(control.getX(), control.getY())
                        if (isDefaultMapArrivalFromTownPortal) {
                            sTownPortalInfo = aTownPortalInfo
                            mPlayer!!.getHero().launchTownPortalArrivalEffect(aTownPortalInfo)
                        } else if (isPortalToPortalCase && MyGame.getInstance().isDefaultMapOrAssociated(mapName) && sTownPortalInfo != null) {
                            mPlayer!!.getHero().setTownPortalInfo(sTownPortalInfo)
                        } else {
                            sTownPortalInfo = null
                        }
                        arrivalPortal = portal
                        portal.setActivated(false)

                        activatePortalQuest(portal)
                    } else if (aTownPortalInfo != null) {
                        // check hero is not on the portal
                        portal.setActivated(
                            !ShapeUtils.overlaps(
                                mPlayer!!.getHero().getShapeInteraction(), portal.getShapeInteraction()
                            )
                        )
                    } else {
                        portal.setActivated(true)
                    }
                }
            }
            if (arrivalPortal == null && defaultPortal != null && !isMapBackWithTownPortal && !isCheckpointPortal) {
                mPlayer!!.getHero().setPosition(defaultPortal.getX(), defaultPortal.getY())
                tryToSetCameraAtPosition(defaultPortal.getX(), defaultPortal.getY())

                defaultPortal.setActivated(false)

                activatePortalQuest(defaultPortal)
            }

            if (mMapWidth <= mCamera!!.viewportWidth) {
                mCamera!!.position.x = mMapWidth / 2f
                mCamera!!.update()
            }
            if (mMapHeight <= mCamera!!.viewportHeight) {
                mCamera!!.position.y = mMapHeight / 2f
                mCamera!!.update()
            }

            renderer = MapAndSpritesRenderer2(this, MyGame.SCALE_FACTOR)
            // A "zindex_<name>" layer names a depth band the renderer can push sprites behind; the plain
            // "zindex" layer is the fallback for every layer without one.
            for (layer in map!!.getLayers()) {
                when {
                    layer.getName().startsWith("zindex_") -> mBodiesZindex.put(
                        layer.getName().substring("zindex_".length), buildShapes(map!!, layer.getName())
                    )

                    layer.getName().compareTo("zindex") == 0 -> mBodiesZindex.put(
                        "zindex", buildShapes(map!!, layer.getName())
                    )
                }
            }
            if (!mBodiesZindex.containsKey("zindex")) {
                mBodiesZindex.put("zindex", Array())
            }
            mBodiesCollision = buildShapes(map!!, "collision")

            if (mPaths.containsKey("hero") && firstMapEntrance) {
                mPlayer!!.getHero().setPath(PathHero(mPaths.getValue("hero")))
            }
            mPlayer!!.getHero().startToInteract()
            mIsInitialized = true

            buildLight(map!!)
        }
    }

    // A portal can be what starts a quest: the one the player arrives from, or the default start of the
    // map when nothing else placed the hero. Same two call sites as in the Java.
    private fun activatePortalQuest(portal: InteractionPortal) {
        val questId = portal.getQuestId() ?: return
        val theQuest = QuestManager.getInstance().getQuestFromId(questId)
        if (theQuest != null && !theQuest.isCompleted()) {
            theQuest.setActivated(true)
            EventDispatcher.getInstance().onQuestActivated(theQuest)
        }
    }

    private fun buildLight(map: Map) {
        // hasLight defaults to false, and the light pass is simply absent when the map has no lamps.
        if (!map.getProperties().get("hasLight", false, Boolean::class.java)) {
            mLightSpriteBatch = null
        } else {
            mLightSpriteBatch = SpriteBatch()
            AssetsUtility.loadTextureAsset(LIGHT_TEXTURE)
            mLightTexture = AssetsUtility.getTextureAsset(LIGHT_TEXTURE)
            mLightSprite = Sprite(mLightTexture)
            mLightSprite!!.setSize(6f, 6f)
            val frameWidth = mMapWidth * mMapTileWidth
            val frameHeight = mMapHeight * mMapTileHeight
            val frameBuffer = mLightFrameBuffer
            if (frameBuffer != null && (frameBuffer.getWidth() != frameWidth || frameBuffer.getHeight() != frameHeight)) {
                frameBuffer.dispose()
                mLightFrameBuffer = null
            }

            if (mLightFrameBuffer == null) {
                mLightFrameBuffer = try {
                    FrameBuffer(Pixmap.Format.RGBA8888, frameWidth, frameHeight, false)
                } catch (e: GdxRuntimeException) {
                    FrameBuffer(Pixmap.Format.RGB565, frameWidth, frameHeight, false)
                }
            }
        }
    }

    fun zoomOut(isZoomOut: Boolean) {
        val camera = mCamera!!
        if (isZoomOut) {
            val xZoom = mMapWidth / camera.viewportWidth
            val yZoom = mMapHeight / camera.viewportHeight

            val zoom = Math.max(xZoom, yZoom)
            mIsZoomOut = true
            camera.zoom = zoom
            mCamXBeforeZoomOut = camera.position.x
            mCamYBeforeZoomOut = camera.position.y
            camera.position.x = mMapWidth / 2f
            camera.position.y = mMapHeight / 2f
        } else {
            mIsZoomOut = false
            camera.zoom = 1f
            camera.position.x = mCamXBeforeZoomOut
            camera.position.y = mCamYBeforeZoomOut
        }
        camera.update()
    }

    // Keeps the hero on screen: the camera follows them until the map edge would show, and then stops.
    protected fun tryToSetCameraAtPosition(x: Float, y: Float) {
        val camera = mCamera!!
        if (mIsZoomOut) {
            mIsZoomOut = false
            camera.zoom = 1f
        }
        camera.position.x = x
        camera.position.y = y

        if (x + (camera.viewportWidth / 2) > mMapWidth) {
            camera.position.x = mMapWidth - (camera.viewportWidth / 2)
        } else if (x - (camera.viewportWidth / 2) < 0) {
            camera.position.x = camera.viewportWidth / 2
        }
        if (y + (camera.viewportHeight / 2) > mMapHeight) {
            camera.position.y = mMapHeight - (camera.viewportHeight / 2)
        } else if (y - (camera.viewportHeight / 2) < 0) {
            camera.position.y = camera.viewportHeight / 2
        }
        camera.update()
    }

    fun getFromMapId(): String? = mFromMapId

    fun getPlayer(): Player? = mPlayer

    fun isInitialized(): Boolean = mIsInitialized

    fun playMusic(aPlay: Boolean) {
        val music = mMusic
        if (music != null && music.isNotEmpty()) {
            AudioManager.getInstance().onAudioEvent(
                AudioEvent(
                    if (aPlay) AudioEvent.Type.MUSIC_PLAY_LOOP else AudioEvent.Type.MUSIC_STOP,
                    music
                )
            )
        }
    }

    fun destroy() {
        val entities: ImmutableArray<Entity> = EntityEngine.getInstance()!!.getEntitiesFor(
            Family.one(
                CollisionObstacleComponent::class.java, CollisionInteractionComponent::class.java,
                CollisionEffectComponent::class.java, InteractionComponent::class.java,
                PathComponent::class.java, TransformComponent::class.java,
                VelocityComponent::class.java, VisualComponent::class.java
            ).get()
        )
        // Back to front: removing an entity while walking the family forward would skip entries.
        val size = entities.size()
        for (i in size - 1 downTo 0) {
            EntityEngine.getInstance()!!.removeEntity(entities.get(i))
        }
        for (it in mInteractions) {
            it.destroy()
        }
        for (it in mItems) {
            it.destroy()
        }
        mBodiesCollision.clear()
        mItems.clear()
        mBodiesZindex.clear()
        mInteractions.clear()
        val filename = "data/maps/$mapName.tmx"
        AssetsUtility.unloadAsset(filename)
        if (mLightTexture != null) {
            AssetsUtility.unloadAsset(LIGHT_TEXTURE)
        }
    }

    fun render() {
        if (!mIsInitialized) return

        val mapProperties = map!!.getProperties()
        var mapWidth = mapProperties.get("width", Integer::class.java).toInt()
        val mapTileWidth = mapProperties.get("tilewidth", Integer::class.java).toInt()
        var mapHeight = mapProperties.get("height", Integer::class.java).toInt()
        val mapTileHeight = mapProperties.get("tileheight", Integer::class.java).toInt()
        mapWidth = (mapWidth * mapTileWidth * MyGame.SCALE_FACTOR).toInt()
        mapHeight = (mapHeight * mapTileHeight * MyGame.SCALE_FACTOR).toInt()

        val camera = mCamera!!
        val heroPosition = mPlayer!!.getHero().getPosition()
        if (heroPosition.x > camera.viewportWidth / 2 && heroPosition.x < mapWidth - (camera.viewportWidth / 2)) {
            if (mIsZoomOut) mCamXBeforeZoomOut = heroPosition.x else camera.position.x = heroPosition.x
        }
        if (heroPosition.y > camera.viewportHeight / 2 && heroPosition.y < mapHeight - (camera.viewportHeight / 2)) {
            if (mIsZoomOut) mCamYBeforeZoomOut = heroPosition.y else camera.position.y = heroPosition.y
        }

        camera.update()
        renderer!!.setView(camera)
        renderer!!.render()
        renderLight()
    }

    // The light pass: everything the lamps touch is drawn into an offscreen buffer and then multiplied
    // over the frame, which is what darkens the rest of the map.
    private fun renderLight() {
        val spriteBatch = mLightSpriteBatch
        if (spriteBatch != null) {
            val frameBuffer = mLightFrameBuffer!!
            val sprite = mLightSprite!!
            val camera = mCamera!!
            frameBuffer.begin()

            Gdx.gl.glClearColor(.3f, .3f, .3f, 1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

            spriteBatch.setProjectionMatrix(camera.combined)
            spriteBatch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE)
            spriteBatch.begin()
            sprite.setSize(6f, 6f)
            val heroShape = mPlayer!!.getHero().getShapeInteraction()!!
            sprite.setCenterX(heroShape.getX() + heroShape.getWidth() / 2)
            sprite.setCenterY(heroShape.getY() + heroShape.getHeight() / 2)

            sprite.setColor(Color.WHITE)
            sprite.draw(spriteBatch)

            val entities: ImmutableArray<Entity> =
                EntityEngine.getInstance()!!.getEntitiesFor(Family.all(LightComponent::class.java).get())
            for (entity in entities) {
                val col: LightComponent = cm.get(entity)
                sprite.setSize(col.getRadius(), col.getRadius())
                sprite.setCenterX(col.position.x)
                sprite.setCenterY(col.position.y)
                sprite.setColor(col.getColor())

                sprite.draw(spriteBatch)
            }

            spriteBatch.end()

            frameBuffer.end()

            spriteBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

            spriteBatch.setProjectionMatrix(spriteBatch.getProjectionMatrix().idt())

            spriteBatch.setBlendFunction(GL20.GL_ZERO, GL20.GL_SRC_COLOR)
            spriteBatch.begin()

            spriteBatch.draw(frameBuffer.getColorBufferTexture(), -1f, 1f, 2f, -2f)
            spriteBatch.end()
        }
    }

    fun getTiledMap(): TiledMap? = map

    fun getZindexCount(): Int = mBodiesZindex.size

    // The "zindex" band is the fallback for any layer that declares no band of its own — which includes
    // a layer named null, since a map's object layer names come from Tiled and may be absent.
    fun getBodiesZindex(aLayerName: String?): Array<Shape<*>> {
        val bodies = if (aLayerName != null) mBodiesZindex[aLayerName] else null
        return bodies ?: mBodiesZindex.getValue("zindex")
    }

    fun getBodiesCollision(): Array<Shape<*>> = mBodiesCollision

    fun getItems(): Array<IItemInteraction> = mItems

    fun getInteractions(): Array<IInteraction> = mInteractions

    fun getPaths(): HashMap<String, PathMap> = mPaths

    override fun onCollisionObstacleStart(aEntity: CollisionObstacleComponent, aIsPrediction: Boolean): Boolean = false

    override fun onCollisionObstacleStop(aEntity: CollisionObstacleComponent): Boolean = false

    override fun getCollisionObstacle(): Array<CollisionObstacleComponent> = mCollisions

    // Every object of the layer becomes a polygon, and a collision layer additionally becomes a set of
    // convex obstacles on the entity engine. Tiled polygons are not guaranteed convex, so they are split
    // with Bayazit before the SAT in ShapeUtils ever sees them.
    private fun buildShapes(map: Map, layerName: String): Array<Shape<*>> {
        val isCollision = !layerName.contains("zindex")

        var bodies = Array<Shape<*>>()
        if (map.getLayers().get(layerName) == null) return bodies

        val objects = map.getLayers().get(layerName).getObjects()

        for (tmapObject in objects) {

            if (tmapObject is TextureMapObject) {
                continue
            }

            var polygon: Polygon? = null

            if (tmapObject is RectangleMapObject) {
                val rect = tmapObject.getRectangle()
                polygon = Polygon(
                    floatArrayOf(
                        0f, 0f,
                        rect.getWidth() * MyGame.SCALE_FACTOR, 0f,
                        rect.getWidth() * MyGame.SCALE_FACTOR, rect.getHeight() * MyGame.SCALE_FACTOR,
                        0f, rect.getHeight() * MyGame.SCALE_FACTOR
                    )
                )
                polygon.setPosition(rect.x * MyGame.SCALE_FACTOR, rect.y * MyGame.SCALE_FACTOR)
            } else if (tmapObject is PolygonMapObject) {
                val mapVertices = tmapObject.getPolygon().getTransformedVertices()
                val vertices = FloatArray(mapVertices.size) // last point is the first
                for (i in vertices.indices) {
                    vertices[i] = mapVertices[i] * MyGame.SCALE_FACTOR
                }
                polygon = Polygon(vertices)
            } else {
                continue
            }
            if (isCollision && polygon != null) {

                BayazitDecomposer.maxPolygonVertices =
                    Math.max(BayazitDecomposer.maxPolygonVertices, polygon.getVertices().size / 2)
                val convexPolys = GeometryUtils.decompose(polygon.getTransformedVertices())
                for (currPolyId in convexPolys.indices) {
                    val convexPolygon = Polygon(convexPolys[currPolyId])
                    val shape = PolygonShape()
                    shape.setShape(convexPolygon)
                    bodies.add(shape)
                    val entity = Entity()
                    entity.add(
                        CollisionObstacleComponent(
                            CollisionObstacleComponent.OBSTACLE, shape, tmapObject.getName(), this, this
                        )
                    )
                    EntityEngine.getInstance()!!.addEntity(entity)
                }
            } else {
                val shape = PolygonShape()
                shape.setShape(polygon)
                bodies.add(shape)
            }
        }
        // Painter's order for the renderer: the lowest shape is drawn last, so it ends up in front.
        val sortedShapes = bodies.toArray(Shape::class.java)
        Arrays.sort(sortedShapes) { lhs, rhs ->
            val lhsY = lhs!!.getBounds().getY()
            val rhsY = rhs!!.getBounds().getY()
            when {
                lhsY == rhsY -> 0
                lhsY < rhsY -> 1
                else -> -1
            }
        }
        bodies.clear()
        bodies = Array(sortedShapes)
        return bodies
    }

    // Named polylines the monsters and the hero walk; a path is just an ordered list of points with the
    // loop flags read off the object's properties.
    private fun buildPaths(map: Map, layerName: String): HashMap<String, PathMap> {
        val paths = HashMap<String, PathMap>()

        if (map.getLayers().get(layerName) == null) return paths
        val objects = map.getLayers().get(layerName).getObjects()

        for (tmapObject in objects) {

            if (tmapObject is PolylineMapObject) {
                val mapVertices = tmapObject.getPolyline().getTransformedVertices()
                val vertices = FloatArray(mapVertices.size)
                val path = PathMap(tmapObject.getName())
                for (i in 0 until vertices.size - 1 step 2) {
                    path.addPoint(mapVertices[i] * MyGame.SCALE_FACTOR, mapVertices[i + 1] * MyGame.SCALE_FACTOR)
                }
                var isLoop = false
                if (tmapObject.getProperties().containsKey("isLoop")) {
                    isLoop = tmapObject.getProperties().get("isLoop", Boolean::class.java)
                    path.setLoop(isLoop)
                }
                if (tmapObject.getProperties().containsKey("isLoopReversing")) {
                    isLoop = tmapObject.getProperties().get("isLoopReversing", Boolean::class.java)
                    path.setLoopReversing(isLoop)
                }

                paths[tmapObject.getName()] = path
            }
        }
        return paths
    }

    private fun buildMapInteractions(map: Map, layerName: String) {
        mInteractions = Array()
        if (map.getLayers().get(layerName) == null) {
            return
        }
        val objects = map.getLayers().get(layerName).getObjects()

        for (tmapObject in objects) {

            // Only the two object kinds libGDX gives a position to can host an interaction.
            if (tmapObject is TextureMapObject) {
                val x = tmapObject.getX() * MyGame.SCALE_FACTOR
                val y = tmapObject.getY() * MyGame.SCALE_FACTOR
                val mapping = mInteractionMappingManager.getInterationMapping(tmapObject.getName())
                    ?: continue

                val interaction = InteractionFactory.getInstance()
                    .createInteractionInstance(x, y, mapping, tmapObject.getProperties(), this)
                if (interaction != null) {
                    interaction.setCamera(mCamera)
                    mInteractions.add(interaction)
                }
            } else if (tmapObject is RectangleMapObject) {
                val x = tmapObject.getRectangle().getX() * MyGame.SCALE_FACTOR
                val y = tmapObject.getRectangle().getY() * MyGame.SCALE_FACTOR
                val mapping = mInteractionMappingManager.getInterationMapping(tmapObject.getName())
                    ?: continue

                val interaction = InteractionFactory.getInstance()
                    .createInteractionInstance(x, y, mapping, tmapObject.getProperties(), this)
                if (interaction != null) {
                    interaction.setCamera(mCamera)
                    mInteractions.add(interaction)
                }
            }
        }
        // Two passes on purpose: an interaction can reference another by id in its events, so none of
        // them may start reacting before all of them exist.
        val interactions = mInteractions.toArray(IInteraction::class.java)

        for (i in interactions.indices) {
            interactions[i]!!.startToInteract()
        }
    }

    // An item already picked up in a previous visit does not appear again: its position was written into
    // the map profile by removeItem().
    private fun buildItems(map: Map, layerName: String): Array<IItemInteraction> {
        val interactions = Array<IItemInteraction>()
        if (map.getLayers().get(layerName) == null) {
            return interactions
        }
        val objects = map.getLayers().get(layerName).getObjects()

        val mapProfile = Profile.getInstance().getMapProfile(mapName)
        for (tmapObject in objects) {

            if (tmapObject is TextureMapObject || tmapObject is RectangleMapObject) {
                var x = 0f
                var y = 0f
                var type: String?
                var name: String?
                if (tmapObject is TextureMapObject) {
                    x = tmapObject.getX() * MyGame.SCALE_FACTOR
                    y = tmapObject.getY() * MyGame.SCALE_FACTOR
                    type = tmapObject.getProperties().get("type", String::class.java)
                    name = tmapObject.getName()
                } else if (tmapObject is RectangleMapObject) {
                    x = tmapObject.getRectangle().getX() * MyGame.SCALE_FACTOR
                    y = tmapObject.getRectangle().getY() * MyGame.SCALE_FACTOR
                    type = tmapObject.getProperties().get("type", String::class.java)
                    name = tmapObject.getName()
                } else {
                    type = null
                    name = null
                }
                if (type == null) {
                    continue
                }
                if (type.compareTo(IItemInteraction.Type.ITEM.name) == 0) {
                    var itemAlreadyFound = false
                    if (mapProfile != null) {
                        val itemsFound = mapProfile.items[name]
                        if (itemsFound != null) {
                            for (v in itemsFound) {
                                if (Math.abs(v.x - x) <= 0.2 && Math.abs(v.y - y) <= 0.2) {
                                    itemAlreadyFound = true
                                    break
                                }
                            }
                        }
                    }
                    // The instance is built and dropped, exactly as in the Java: ItemInteraction adds
                    // itself to the entity engine from its own constructor, which is the whole point.
                    // The array this method returns stays empty. name!! — an item object without a name
                    // had nothing to look its texture up by anyway.
                    if (!itemAlreadyFound) {
                        ItemInteraction(x, y, name!!, this)
                    }
                }
            }
        }
        return interactions
    }

    fun removeItem(aItem: ItemInteraction) {
        mItems.removeValue(aItem, true)
        val mapProfile = Profile.getInstance().getMapProfile(mapName)!!
        var itemsFound = mapProfile.items[aItem.id]
        if (itemsFound == null) {
            itemsFound = ArrayList()
        }
        var itemAlreadyFound = false
        for (v in itemsFound) {
            if (Math.abs(v.x - aItem.getX()) <= 0.2 && Math.abs(v.y - aItem.getY()) <= 0.2) {
                itemAlreadyFound = true
                break
            }
        }
        if (!itemAlreadyFound) {
            itemsFound.add(Vector2(aItem.getX(), aItem.getY()))
        }
        mapProfile.items[aItem.id] = itemsFound
        Profile.getInstance().updateMapProfile(mapName, mapProfile)
    }

    companion object {

        const val TAG: String = "GameMap"

        private const val LIGHT_TEXTURE = "data/maps/light.png"

        // The town portal the player last arrived through, kept across the map change so a chain of
        // portals can hand it on; package-private static in the Java.
        private var sTownPortalInfo: MapTownPortalInfo? = null
    }
}
