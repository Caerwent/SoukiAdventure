package com.souki.game.adventure.effects

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.ParticleEffect
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import com.souki.game.adventure.AssetsUtility
import com.souki.game.adventure.MyGame
import com.souki.game.adventure.screens.GenericUI
import com.souki.game.adventure.serialization.FlexFloatSerializer
import com.souki.game.adventure.serialization.FlexIntSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

// A spell effect: its animation frames or particle file, how long it lasts, and what it does to the
// target. Loaded from data/effects/effects.json by EffectFactory.
//
// The data fields are @JvmField, so they stay real Java fields: Interaction, the monsters and the GUI
// panels read and write about thirty of them directly (mEffectLaunched.distance, mEffectAction.id =
// Effect.Type.BURN), and a Kotlin property would hide them behind accessors those call sites cannot
// see. kotlinx reads the field itself, exactly as it did for Settings in wave 2.
//
// The nullables are ArrayDeque-backed generics rather than boxed primitives, so nullable Int/Float is
// not on the table here; the data always carries every key, and a genuine gap reads as 0 / null just as
// a missing gdx field did.
//
// Every numeric field in that file is quoted — "particuleScale":"0.5", "distance": "2", "fps": "10".
// gdx coerced those strings to the field type; kotlinx does not, so they carry FlexFloatSerializer /
// FlexIntSerializer, which accept both shapes. See FlexibleSerializers.kt.
//
// The runtime fields (atlas, animation, particle effect, playback clock) are @Transient: gdx only ever
// read this class and never wrote it, so it did not care that they would not survive a round trip.
// kotlinx serialises everything it is not told to skip, so they have to be marked, and marked with a
// default — a @Transient property without one keeps its zero value and silently reports itself as
// initialised.
@Serializable
class Effect {

    enum class Type {
        FREEZE,
        BURN,
        PORTAL,
        WAVE
    }

    @JvmField
    var id: Type? = null

    @JvmField
    var atlasFile: String? = null

    @JvmField
    var particuleFile: String? = null

    @JvmField
    @Serializable(with = FlexFloatSerializer::class)
    var particuleScale: Float = 0f

    @JvmField
    @Serializable(with = FlexFloatSerializer::class)
    var distance: Float = 0f

    @JvmField
    @Serializable(with = FlexFloatSerializer::class)
    var duration: Float = 0f

    @JvmField
    var targetState: String? = null

    // 0 => the effect lasts as long as the collision, -1 => as long as the target state, >0 that many seconds.
    @JvmField
    @Serializable(with = FlexFloatSerializer::class)
    var targetDuration: Float = 0f

    @JvmField
    var description: String? = null

    @JvmField
    var sound: String? = null

    @JvmField
    @Serializable(with = FlexIntSerializer::class)
    var fps: Int = 0

    @JvmField
    var frames: ArrayList<String>? = null

    @JvmField
    var icon: String? = null

    // mEffect is the field name Java callers see; @SerialName keeps it out of the JSON, where gdx never
    // wrote it either (it was not a field gdx could have read: the file has no "mEffect" key).
    @Transient
    @SerialName("mEffect")
    var mEffect: ParticleEffect = ParticleEffect()

    @Transient
    private var mAtlas: TextureAtlas? = null

    @Transient
    private var mAnimation: Animation<TextureRegion>? = null

    @Transient
    private var mFixRegion: TextureRegion? = null

    @Transient
    private var mIsParticule: Boolean = false

    @Transient
    private var mLastEffectTime: Float = 0f

    @Transient
    private var isEfectInit: Boolean = false

    fun init() {
        initialise(true)
    }

    // Private and only reached from init() and clone(): the Java class exposed a no-arg init() and a
    // protected init(boolean), but the only callers anywhere are EffectFactory (which wanted a public
    // entry) and clone(). Those two are Kotlin now, so the public entry can be an internal function and
    // the two shapes collapse into one default — a protected overload across packages was never really
    // usable from outside anyway.
    internal fun initialise(decodeString: Boolean = true) {
        if (decodeString) {
            description = AssetsUtility.getString(description)
        }

        mAtlas = TextureAtlas("data/effects/" + atlasFile)

        val particule = particuleFile
        if (particule != null && particule.isNotEmpty()) {
            mEffect = ParticleEffect()
            mEffect.load(
                Gdx.files.internal("data/effects/" + particule),
                Gdx.files.internal("data/effects")
            )
            mIsParticule = true
        }

        val frames = this.frames ?: return
        if (frames.isEmpty()) return

        val atlas = mAtlas ?: return

        if (fps == 0 || frames.size == 1) {
            mFixRegion = atlas.findRegion(frames[0])
        } else {
        val regions = Array<TextureRegion>()
        for (key in frames) {
            val reg = atlas.findRegion(key)
            if (reg != null) {
                regions.add(reg)
            }
        }

        val animation = Animation(1F / fps.toFloat(), regions)
        animation.setPlayMode(Animation.PlayMode.LOOP)
        mAnimation = animation
        }
    }

    fun getTextureRegion(aTime: Float): TextureRegion? {
        val fixRegion = mFixRegion
        if (fixRegion != null) return fixRegion
        return mAnimation?.getKeyFrame(aTime, true)
    }

    // Keeps the Java name getIcon(): EffectsPanel, MainHUD and MiniEffects call it in Java and take a
    // TextureRegion, while the serialized field of the same name is the String key. The property cannot
    // be `val icon: TextureRegion? get() = …` — that would collide with the String field on the JVM.
    fun getIcon(): TextureRegion? =
        GenericUI.getInstance().getTextureAtlas().findRegion(icon)

    @Suppress("UNCHECKED_CAST")
    fun getAnimation(): Animation<TextureRegion>? = mAnimation

    fun setPlayMode(playMode: Animation.PlayMode) {
        mAnimation?.setPlayMode(playMode)
    }

    fun getPlayMode(): Animation.PlayMode? = mAnimation?.getPlayMode()

    fun renderEffect(
        aBatch: Batch,
        srcWidth: Int,
        srcHeight: Int,
        x: Float,
        y: Float,
        scale: Float,
        deltaT: Float
    ) {
        getTextureRegion(deltaT)?.let { effectRegion ->
            val width = effectRegion.regionWidth.toFloat()
            val height = effectRegion.regionHeight.toFloat()
            val offsetX = scale * (srcWidth / 2 - effectRegion.regionWidth / 2)
            val offsetY = scale * (srcHeight / 2 - effectRegion.regionHeight / 2)

            var effectScale = distance
            if (effectScale <= 0) {
                effectScale = 1f
            }
            aBatch.draw(
                effectRegion,
                x, y,
                offsetX, offsetY,
                width, height,
                scale * effectScale, scale * effectScale,
                0f
            )
        }

        if (mIsParticule) {
            val offsetX = scale * (srcWidth / 2)
            val offsetY = scale * (srcHeight / 2)

            if (!isEfectInit) {
                isEfectInit = true
                mEffect.start()
                mEffect.scaleEffect(MyGame.SCALE_FACTOR * particuleScale)
            }
            mEffect.setPosition(x + offsetX, y + offsetY)

            mEffect.draw(aBatch, deltaT - mLastEffectTime)
            mLastEffectTime = deltaT

            // The particle emitter leaves the batch in an additive blend; put the batch back the way the
            // rest of the frame expects it.
            aBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        }
    }

    // A fresh effect for something that animates: same data, but its own atlas and its own playback
    // state. init(false) reloads the atlas without re-resolving the description, which the template
    // already resolved.
    fun clone(): Effect {
        val clone = Effect()
        clone.id = id
        clone.atlasFile = atlasFile
        clone.distance = distance
        clone.duration = duration
        clone.targetState = targetState
        clone.targetDuration = targetDuration
        clone.description = description
        clone.sound = sound
        clone.fps = fps
        clone.frames = frames
        clone.icon = icon
        clone.particuleFile = particuleFile
        clone.particuleScale = particuleScale

        clone.initialise(false)

        return clone
    }
}
