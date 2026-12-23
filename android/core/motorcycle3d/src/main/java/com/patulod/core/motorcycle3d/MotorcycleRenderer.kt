package com.patulod.core.motorcycle3d

import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.Colors
import com.google.android.filament.EntityManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Where the camera is: degrees round the bike from its nose, degrees above the ground, and a zoom factor. */
internal data class Pose(val yaw: Float, val pitch: Float, val zoom: Float = 1f, val steer: Float = 0f)

/**
 * One motorcycle drawn into one [TextureView]: its own scene, camera and copy
 * of the model (so each can wear its own paint), lit by the shared [Studio].
 * Frames are drawn only when something changed, so a still bike costs nothing.
 * Main thread only.
 */
internal class MotorcycleRenderer(
    val textureView: TextureView,
    private val model: MotorcycleModel,
    glb: ByteArray,
    shadowGlb: ByteArray,
    /** True for the big turnable view: ambient occlusion, and framing that fits every angle. */
    private val showcase: Boolean,
) : Choreographer.FrameCallback {
    private val engine = Studio.engine
    private val renderer: Renderer = engine.createRenderer()
    private val scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val asset: FilamentAsset = load(glb)
    private val shadow: FilamentAsset = load(shadowGlb)
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)

    private var swapChain: SwapChain? = null
    private var width = 0
    private var height = 0
    private var pose = Pose(yaw = 60f, pitch = 8f)
    private var paint: MotorcyclePaint? = null
    private var paintApplied = false
    private var framesWanted = 0
    private var scheduled = false
    private var drewFirstFrame = false
    private var destroyed = false

    /** Called once, after the first frame is drawn, so the view can fade in rather than pop. */
    var onFirstFrame: (() -> Unit)? = null

    private val center = FloatArray(3) { (model.boundsMin[it] + model.boundsMax[it]) / 2f }

    /** What must stay in frame: the outline from the catalogue, or the bounding box's corners. */
    private val framing: List<DoubleArray> = if (model.outline.size >= 3) {
        (0 until model.outline.size / 3).map { i -> DoubleArray(3) { (model.outline[i * 3 + it] - center[it]).toDouble() } }
    } else {
        (0 until 8).map { corner ->
            DoubleArray(3) { axis ->
                val bound = if (corner shr axis and 1 == 0) model.boundsMin[axis] else model.boundsMax[axis]
                (bound - center[axis]).toDouble()
            }
        }
    }
    private var fitAspect = -1.0
    private var fitPitch = Float.NaN
    private var fitYaw = Float.NaN
    private var fitDistance = 4.0

    private val steering = asset.getFirstEntityByName(model.steeringNode).takeIf { it != 0 }
    private val steeringRest = FloatArray(16).also { rest ->
        steering?.let { engine.transformManager.getTransform(engine.transformManager.getInstance(it), rest) }
    }

    init {
        // The shadow is painted on, not cast: keep it out of the sun's shadow map.
        val renderables = engine.renderableManager
        shadow.renderableEntities.forEach {
            val instance = renderables.getInstance(it)
            renderables.setCastShadows(instance, false)
            renderables.setReceiveShadows(instance, false)
        }
        scene.indirectLight = Studio.indirectLight
        scene.addEntity(Studio.keyLight)
        scene.addEntities(shadow.entities)
        scene.addEntities(asset.entities)

        view.scene = scene
        view.camera = camera
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.colorGrading = Studio.colorGrading
        view.antiAliasing = View.AntiAliasing.NONE
        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply {
            enabled = true
            sampleCount = 4
        }
        view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
            enabled = showcase
            radius = 0.12f
            intensity = 0.9f
            quality = View.QualityLevel.MEDIUM
        }
        renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true
            clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        }
        // Exposure as a plain factor on radiance. Not setExposure(float): in Filament 1.75 that
        // sets ISO 100 / e, which comes out as an exposure of 1 / e.
        camera.setExposure(1f, 1.2f, 100f * EXPOSURE)

        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
                requestFrames()
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    // The surface goes away when this returns; Filament must be done with it.
                    engine.flushAndWait()
                }
                swapChain = null
            }

            override fun onResized(width: Int, height: Int) {
                this@MotorcycleRenderer.width = width
                this@MotorcycleRenderer.height = height
                view.viewport = Viewport(0, 0, width, height)
                updateCamera()
                requestFrames()
            }
        }
        uiHelper.attachTo(textureView)
        updateCamera()
    }

    fun setPaint(paint: MotorcyclePaint?) {
        if (paintApplied && paint == this.paint) return
        this.paint = paint
        paintApplied = true
        val p = paint ?: MotorcyclePaint(model.defaultColor)
        for (material in asset.instance.materialInstances) {
            when (material.name) {
                "MAT_BODY_PRIMARY" -> material.paint(p.primary, p.finish.roughness, p.finish.metallic, p.finish.clearCoat, p.finish.clearCoatRoughness)
                // A second colour is a two-tone paint in the same finish; without one, the
                // accent panels keep the model's own dark grey, as authored.
                "MAT_BODY_SECONDARY" -> if (p.secondary != null) {
                    material.paint(p.secondary, p.finish.roughness, p.finish.metallic, p.finish.clearCoat, p.finish.clearCoatRoughness)
                } else {
                    material.paint(model.defaultSecondaryColor, 0.42f, 0f, 0.6f, 0.1f)
                }
            }
        }
        requestFrames()
    }

    fun setPose(pose: Pose) {
        if (pose == this.pose) return
        val steered = pose.steer != this.pose.steer
        this.pose = pose
        if (steered) steer(pose.steer)
        updateCamera()
        requestFrames()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        Choreographer.getInstance().removeFrameCallback(this)
        uiHelper.detach()
        scene.removeEntities(asset.entities)
        scene.removeEntities(shadow.entities)
        scene.removeEntity(Studio.keyLight)
        Studio.assetLoader.destroyAsset(asset)
        Studio.assetLoader.destroyAsset(shadow)
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
    }

    override fun doFrame(frameTimeNanos: Long) {
        scheduled = false
        if (destroyed) return
        val chain = swapChain ?: return // asked again once the surface arrives
        if (width == 0 || height == 0 || !uiHelper.isReadyToRender) return
        if (renderer.beginFrame(chain, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
            framesWanted--
            if (!drewFirstFrame) {
                drewFirstFrame = true
                onFirstFrame?.invoke()
            }
        }
        if (framesWanted > 0) schedule()
    }

    /** A change shows within a couple of frames: one to draw it, one more for the swap. */
    private fun requestFrames() {
        framesWanted = max(framesWanted, 2)
        schedule()
    }

    private fun schedule() {
        if (scheduled || destroyed) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun load(bytes: ByteArray): FilamentAsset {
        val asset = Studio.assetLoader.createAsset(Studio.direct(bytes)) ?: error("not a GLB Filament can read")
        Studio.resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        return asset
    }

    private fun MaterialInstance.paint(rgb: Int, roughness: Float, metallic: Float, clearCoat: Float, clearCoatRoughness: Float) {
        setParameter(
            "baseColorFactor",
            Colors.RgbaType.SRGB,
            (rgb shr 16 and 0xFF) / 255f,
            (rgb shr 8 and 0xFF) / 255f,
            (rgb and 0xFF) / 255f,
            1f,
        )
        val m = material
        if (m.hasParameter("roughnessFactor")) setParameter("roughnessFactor", roughness)
        if (m.hasParameter("metallicFactor")) setParameter("metallicFactor", metallic)
        if (m.hasParameter("clearCoatFactor")) setParameter("clearCoatFactor", clearCoat)
        if (m.hasParameter("clearCoatRoughnessFactor")) setParameter("clearCoatRoughnessFactor", clearCoatRoughness)
    }

    /** Turns the bars about the steering axis (the pivot's local +Y, tilted back by the caster). */
    private fun steer(degrees: Float) {
        val entity = steering ?: return
        val limit = model.steeringLimitDeg
        val rotation = FloatArray(16)
        Matrix.setRotateM(rotation, 0, degrees.coerceIn(-limit, limit), 0f, 1f, 0f)
        val local = FloatArray(16)
        Matrix.multiplyMM(local, 0, steeringRest, 0, rotation, 0)
        engine.transformManager.setTransform(engine.transformManager.getInstance(entity), local)
    }

    private fun updateCamera() {
        if (width == 0 || height == 0) return
        val aspect = width.toDouble() / height
        camera.setProjection(FOV_DEGREES, aspect, 0.05, 30.0, Camera.Fov.VERTICAL)
        // A thumbnail is framed tight for its one angle; the turnable view is framed so the
        // bike fits at every angle, and the distance doesn't pump as it turns.
        val fitFor = if (showcase) Float.NaN else pose.yaw
        if (aspect != fitAspect || pose.pitch != fitPitch || (!showcase && fitFor != fitYaw)) {
            fitAspect = aspect
            fitPitch = pose.pitch
            fitYaw = fitFor
            val yaws = if (showcase) (0 until 360 step 10).map { it.toFloat() } else listOf(pose.yaw)
            fitDistance = yaws.maxOf { distanceToFit(it, pose.pitch, aspect) }
        }
        val d = fitDistance / pose.zoom
        val w = towardCamera(pose.yaw, pose.pitch)
        camera.lookAt(
            center[0] + d * w[0], center[1] + d * w[1], center[2] + d * w[2],
            center[0].toDouble(), center[1].toDouble(), center[2].toDouble(),
            0.0, 1.0, 0.0,
        )
    }

    /** How far back the camera must stand for the whole bike to sit inside the frame. */
    private fun distanceToFit(yaw: Float, pitch: Float, aspect: Double): Double {
        val w = towardCamera(yaw, pitch)
        // Camera basis: right = up × w, up' = w × right.
        val right = normalize(doubleArrayOf(w[2], 0.0, -w[0]))
        val up = doubleArrayOf(
            w[1] * right[2] - w[2] * right[1],
            w[2] * right[0] - w[0] * right[2],
            w[0] * right[1] - w[1] * right[0],
        )
        val tanV = tan(Math.toRadians(FOV_DEGREES / 2)) * FILL
        val tanH = tanV * aspect
        var needed = 0.0
        for (q in framing) {
            val along = q[0] * w[0] + q[1] * w[1] + q[2] * w[2]
            val x = abs(q[0] * right[0] + q[1] * right[1] + q[2] * right[2])
            val y = abs(q[0] * up[0] + q[1] * up[1] + q[2] * up[2])
            needed = max(needed, max(along + x / tanH, along + y / tanV))
        }
        return needed
    }

    /** Unit vector from the bike's centre to the camera. Yaw 0 looks at the nose (-Z); 90 at its right side (+X). */
    private fun towardCamera(yaw: Float, pitch: Float): DoubleArray {
        val a = Math.toRadians(yaw.toDouble())
        val e = Math.toRadians(pitch.toDouble())
        return doubleArrayOf(cos(e) * sin(a), sin(e), -cos(e) * cos(a))
    }

    private fun normalize(v: DoubleArray): DoubleArray {
        val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        return doubleArrayOf(v[0] / l, v[1] / l, v[2] / l)
    }

    private companion object {
        /** A short telephoto, as product shots use: little perspective stretch. */
        const val FOV_DEGREES = 24.0

        /** How much of the frame the bike may take, leaving room for its shadow. */
        const val FILL = 0.9

        /** Scales the studio's radiance to the screen; tuned against the asset library's renders. */
        const val EXPOSURE = 0.34f
    }
}
