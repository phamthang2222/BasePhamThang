package com.phamthang.base.render

import android.content.res.AssetManager
import android.view.Surface
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.Gltfio
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.HandsTracker
import com.phamthang.base.render.effect.CIRCLE_MODELS
import com.phamthang.base.render.effect.ENERGY_MODELS
import com.phamthang.base.render.effect.EffectDirector
import com.phamthang.base.render.effect.EffectForm
import com.phamthang.base.render.effect.LIGHTNING_MODELS
import com.phamthang.base.render.effect.LightBatch
import com.phamthang.base.render.effect.STAR_MODELS
import com.phamthang.base.render.effect.ViewSpace
import com.phamthang.base.render.effect.energyForms
import com.phamthang.base.render.effect.lightningForms
import com.phamthang.base.render.effect.magicCircleForms
import com.phamthang.base.render.effect.starForms
import kotlin.math.tan

/** Renders the effects with Filament, as light on a black background. Main thread only. */
class FilamentStage(assets: AssetManager) : EffectProducer {

    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val loader: ModelLoader
    private val lights = LightBatch()
    private val lightMesh: LightMesh
    private val models: Map<Effect, ModelCopies>

    /** One for each hand, so that every hand has its own gesture and its own charge. */
    private val directors: List<EffectDirector>

    private var swapChain: SwapChain? = null
    private var isDestroyed = false
    private var space = ViewSpace(1f, 1f)
    private val startNanos = System.nanoTime()
    private var lastFrameNanos = startNanos

    /** The hands that carry the effect. Each one keeps its place in the list, which is null without it. */
    var hands: List<HandPose?> = emptyList()
    var effect: Effect = Effect.entries.first()

    init {
        Filament.init()
        Gltfio.init()
        engine = Engine.create()
        renderer = engine.createRenderer().apply {
            clearOptions = Renderer.ClearOptions().apply {
                clear = true
                clearColor = doubleArrayOf(0.0, 0.0, 0.0, 1.0)
            }
        }
        scene = engine.createScene()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity).apply {
            lookAt(0.0, 0.0, CAMERA_DISTANCE, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
        }
        view = engine.createView()
        view.scene = scene
        view.camera = camera
        view.bloomOptions = View.BloomOptions().apply {
            enabled = true
            strength = BLOOM_STRENGTH
            threshold = false
        }
        loader = ModelLoader(engine, assets)
        lightMesh = LightMesh(engine, scene, assets, lights.capacity)
        models = Effect.entries.associateWith(::loadModels)
        directors = List(HandsTracker.MAX_HANDS) { EffectDirector(Effect.entries.associateWith(::createForms)) }
    }

    private fun createForms(effect: Effect): Map<HandGesture, EffectForm> {
        val newModel = models.getValue(effect)::take
        return when (effect) {
            Effect.LIGHTNING -> lightningForms(newModel = newModel)
            Effect.ENERGY -> energyForms(newModel = newModel)
            Effect.STARS -> starForms(newModel = newModel)
            Effect.MAGIC_CIRCLE -> magicCircleForms(newModel)
        }
    }

    /** Every effect has its own Blender file, exported under the same name. */
    private fun loadModels(effect: Effect): ModelCopies {
        val (name, modelsPerHand) = when (effect) {
            Effect.LIGHTNING -> "lightning" to LIGHTNING_MODELS
            Effect.ENERGY -> "energy" to ENERGY_MODELS
            Effect.STARS -> "stars" to STAR_MODELS
            Effect.MAGIC_CIRCLE -> "magic_circle" to CIRCLE_MODELS
        }
        return ModelCopies(engine, scene, loader, "models/$name.glb", modelsPerHand * HandsTracker.MAX_HANDS)
    }

    override fun onSurfaceAvailable(surface: Surface, width: Int, height: Int) {
        if (isDestroyed) return
        releaseSwapChain()
        swapChain = engine.createSwapChain(surface)
        view.viewport = Viewport(0, 0, width, height)
        val visibleHeight = 2 * CAMERA_DISTANCE * tan(Math.toRadians(FIELD_OF_VIEW / 2))
        space = ViewSpace((visibleHeight * width / height).toFloat(), visibleHeight.toFloat())
        camera.setProjection(FIELD_OF_VIEW, width.toDouble() / height, NEAR, FAR, Camera.Fov.VERTICAL)
    }

    override fun onFrameRequested() {
        val target = swapChain ?: return
        val now = System.nanoTime()
        val step = ((now - lastFrameNanos) / NANOS_PER_SECOND).coerceAtMost(MAX_STEP_SECONDS)
        lastFrameNanos = now
        lights.clear()
        val time = (now - startNanos) / NANOS_PER_SECOND
        directors.forEachIndexed { index, director ->
            director.update(time, step, hands.getOrNull(index), effect, space, lights)
        }
        if (renderer.beginFrame(target, now)) {
            lightMesh.show(lights)
            renderer.render(view)
            renderer.endFrame()
        }
    }

    override fun onSurfaceDestroyed() = releaseSwapChain()

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        releaseSwapChain()
        models.values.forEach(ModelCopies::destroy)
        lightMesh.destroy()
        loader.destroy()
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }

    private fun releaseSwapChain() {
        val target = swapChain ?: return
        swapChain = null
        engine.destroySwapChain(target)
        // The surface is released right after this, so Filament has to be done with it.
        engine.flushAndWait()
    }

    private companion object {
        const val CAMERA_DISTANCE = 5.0
        const val FIELD_OF_VIEW = 45.0
        const val NEAR = 0.1
        const val FAR = 50.0
        const val BLOOM_STRENGTH = 0.5f
        const val MAX_STEP_SECONDS = 0.1f
        const val NANOS_PER_SECOND = 1_000_000_000f
    }
}
