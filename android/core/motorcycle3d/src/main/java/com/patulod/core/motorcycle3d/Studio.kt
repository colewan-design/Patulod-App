package com.patulod.core.motorcycle3d

import android.content.Context
import android.util.Log
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.IBLPrefilterContext
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What every 3D motorcycle on screen shares: one Filament engine, the glTF
 * loaders, the studio's light and the colour grading. Made on first use and
 * kept for the life of the process. Filament isn't thread-safe: [start] and
 * everything after it run on the main thread; [prepare] and [glb] are the
 * slow parts and run anywhere.
 */
internal object Studio {
    private const val TAG = "Motorcycle3d"

    /** False when this device can't run Filament (no OpenGL ES 3.0); callers draw the 2D scooter. */
    var available: Boolean = true
        private set

    /** True once [start] has run, whether or not Filament could start. */
    var started = false
        private set

    lateinit var engine: Engine
        private set
    lateinit var assetLoader: AssetLoader
        private set
    lateinit var resourceLoader: ResourceLoader
        private set
    lateinit var indirectLight: IndirectLight
        private set
    lateinit var colorGrading: ColorGrading
        private set

    /** The key light as a sun, for crisp self-shadowing; the softboxes live in [indirectLight]. */
    var keyLight: Int = 0
        private set

    private var prepared: Boolean? = null
    private var map: StudioMap? = null
    private val files = ConcurrentHashMap<String, ByteArray>()

    /**
     * Loads Filament's native libraries and works out the studio's light: the slow
     * part of starting, safe off the main thread. False if the libraries won't load.
     */
    @Synchronized
    fun prepare(): Boolean = prepared ?: runCatching {
        Gltfio.init() // filament-jni, then gltfio-jni
        Utils.init() // filament-utils-jni
        map = paintStudio()
        true
    }.getOrElse {
        Log.w(TAG, "Filament's native libraries didn't load", it)
        false
    }.also { prepared = it }

    /** Starts Filament if it isn't running. Returns false if it can't run here. Main thread. */
    fun start(): Boolean {
        if (started) return available
        started = true
        available = prepare() && runCatching {
            engine = Engine.create()
            val materials = UbershaderProvider(engine)
            assetLoader = AssetLoader(engine, materials, EntityManager.get())
            resourceLoader = ResourceLoader(engine, true)
            indirectLight = buildStudioLight(engine, checkNotNull(map))
            map = null
            colorGrading = ColorGrading.Builder()
                // Khronos PBR Neutral keeps a paint's hue and lightness close to its name.
                .toneMapper(ToneMapper.PBRNeutralToneMapper())
                .build(engine)
            keyLight = EntityManager.get().create()
            val toKey = normalize(KEY_POSITION)
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(1f, 0.99f, 0.97f)
                .intensity(2.5f)
                .direction(-toKey[0], -toKey[1], -toKey[2])
                .castShadows(true)
                .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 1024 })
                .build(engine, keyLight)
            true
        }.getOrElse {
            Log.w(TAG, "3D motorcycles are off on this device", it)
            false
        }
        return available
    }

    /** A GLB's bytes, read once per process. Safe on any thread. */
    fun glb(context: Context, path: String): ByteArray =
        files.getOrPut(path) { context.assets.open(MotorcycleCatalog.assetPath(path)).use { it.readBytes() } }

    fun direct(bytes: ByteArray): ByteBuffer =
        ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }

    /*
     * The studio the asset library renders its previews in (render_previews.py), as
     * light from every direction: a floor, a slightly cool sky and five softboxes (key
     * front-right high, fill left, rim behind, top, kick low behind-right) placed and
     * sized like its area lights. Brightness is flattened from there (top, rim and kick
     * turned down, the floor and sky lifted) so a bright paint keeps its colour on the
     * faces that catch the most light and black parts still show their shape. Values
     * are radiance; the camera's exposure (MotorcycleRenderer) brings them to the screen.
     */
    private class Softbox(position: FloatArray, val halfWidth: Float, val halfHeight: Float, val radiance: FloatArray) {
        val axis: FloatArray = normalize(floatArrayOf(position[0], position[1] - 0.55f, position[2]))
        val right: FloatArray = normalize(if (abs(axis[1]) > 0.95f) floatArrayOf(1f, 0f, 0f) else cross(floatArrayOf(0f, 1f, 0f), axis))
        val up: FloatArray = cross(axis, right)
    }

    // glTF axes: Blender's (x, y, z) is (x, z, -y) here.
    private val KEY_POSITION = floatArrayOf(2.6f, 2.8f, -2.4f)

    private val softboxes = listOf(
        // Half sizes are angles in radians.
        Softbox(KEY_POSITION, 0.29f, 0.19f, floatArrayOf(11f, 11f, 11f)), // key (the sun adds the rest)
        Softbox(floatArrayOf(-3.0f, 1.6f, -1.0f), 0.42f, 0.29f, floatArrayOf(5.5f, 5.65f, 5.8f)), // fill
        Softbox(floatArrayOf(-0.8f, 2.2f, 3.2f), 0.33f, 0.16f, floatArrayOf(12f, 12f, 12f)), // rim
        Softbox(floatArrayOf(0f, 3.6f, 0.01f), 0.52f, 0.39f, floatArrayOf(3f, 3f, 3f)), // top
        Softbox(floatArrayOf(3.2f, 0.9f, 1.6f), 0.21f, 0.14f, floatArrayOf(10f, 10f, 10f)), // kick
    )

    /** Radiance arriving from direction [d] (unit, world space). */
    private fun environment(d: FloatArray, out: FloatArray) {
        // A ramp from the floor to the sky, as in the asset studio's world.
        val t = ((d[1] * 0.5f + 0.5f - 0.45f) / 0.30f).coerceIn(0f, 1f)
        val s = t * t * (3 - 2 * t)
        out[0] = 0.12f + (0.55f - 0.12f) * s
        out[1] = 0.12f + (0.56f - 0.12f) * s
        out[2] = 0.13f + (0.58f - 0.13f) * s
        for (box in softboxes) {
            val z = dot(d, box.axis)
            if (z <= 0f) continue
            val x = atan2(dot(d, box.right), z)
            val y = atan2(dot(d, box.up), z)
            // Soft edges, a degree or so wide, so highlights don't alias.
            val w = edge(box.halfWidth - abs(x)) * edge(box.halfHeight - abs(y))
            if (w > 0f) {
                out[0] += box.radiance[0] * w
                out[1] += box.radiance[1] * w
                out[2] += box.radiance[2] * w
            }
        }
    }

    private fun edge(inside: Float): Float = (inside / 0.025f + 0.5f).coerceIn(0f, 1f)

    /** The studio as an equirectangular image, and its diffuse light as spherical harmonics. */
    private class StudioMap(val width: Int, val height: Int, val pixels: FloatArray, val sh: FloatArray)

    private fun paintStudio(): StudioMap {
        // Filament's equirectangular layout: u from atan2(x, z), v from the top (+Y) down.
        val width = 512
        val height = 256
        val pixels = FloatArray(width * height * 3)
        val sh = FloatArray(27)
        val dir = FloatArray(3)
        val rgb = FloatArray(3)
        val basis = FloatArray(9)
        for (j in 0 until height) {
            val elevation = (PI / 2 - (j + 0.5) * PI / height).toFloat()
            val solidAngle = (cos(elevation) * (PI / height) * (2 * PI / width)).toFloat()
            for (i in 0 until width) {
                val azimuth = ((i + 0.5) / width * 2 * PI - PI).toFloat()
                dir[0] = cos(elevation) * sin(azimuth)
                dir[1] = sin(elevation)
                dir[2] = cos(elevation) * cos(azimuth)
                environment(dir, rgb)
                rgb.copyInto(pixels, (j * width + i) * 3)
                shBasis(dir, basis)
                for (k in 0 until 9) {
                    val w = basis[k] * solidAngle
                    sh[k * 3] += rgb[0] * w
                    sh[k * 3 + 1] += rgb[1] * w
                    sh[k * 3 + 2] += rgb[2] * w
                }
            }
        }
        // Irradiance in the form Filament's irradiance(3, sh) takes: each band convolved with
        // the cosine lobe (π, 2π/3, π/4), times its basis constant again, over π (Lambert).
        val band = floatArrayOf(1f, 2f / 3f, 2f / 3f, 2f / 3f, 0.25f, 0.25f, 0.25f, 0.25f, 0.25f)
        for (k in 0 until 9) for (c in 0 until 3) sh[k * 3 + c] *= band[k] * SH_K[k]
        return StudioMap(width, height, pixels, sh)
    }

    private fun buildStudioLight(engine: Engine, map: StudioMap): IndirectLight {
        // The prefilter samples the equirect at every mip level, so all of them must exist.
        // Only level 0 is uploaded: Filament 1.75's Java setImage() misreads the buffer size
        // for the levels below it, so the GPU makes them (the format is the one Filament
        // renders its own HDR buffers in, so any device that runs Filament can).
        var levels = 1
        while ((maxOf(map.width, map.height) shr levels) > 0) levels++
        val equirect = Texture.Builder()
            .width(map.width)
            .height(map.height)
            .levels(levels)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.R11F_G11F_B10F)
            .usage(Texture.Usage.SAMPLEABLE or Texture.Usage.UPLOADABLE or Texture.Usage.GEN_MIPMAPPABLE)
            .build(engine)
        val buffer = ByteBuffer.allocateDirect(map.pixels.size * 4).order(ByteOrder.nativeOrder())
        buffer.asFloatBuffer().put(map.pixels)
        equirect.setImage(engine, 0, Texture.PixelBufferDescriptor(buffer, Texture.Format.RGB, Texture.Type.FLOAT))
        equirect.generateMipmaps(engine)

        val context = IBLPrefilterContext(engine)
        val toCubemap = IBLPrefilterContext.EquirectangularToCubemap(context)
        val specular = IBLPrefilterContext.SpecularFilter(context)
        val skybox = toCubemap.run(equirect)
        val reflections = specular.run(skybox)
        engine.destroyTexture(equirect)
        engine.destroyTexture(skybox)
        specular.destroy()
        toCubemap.destroy()
        context.destroy()

        return IndirectLight.Builder()
            .reflections(reflections)
            .irradiance(3, map.sh)
            .intensity(1f)
            .build(engine)
    }

    // The polynomials Filament's irradianceSH() multiplies the coefficients by, in its order.
    private fun shBasis(d: FloatArray, out: FloatArray) {
        val x = d[0]
        val y = d[1]
        val z = d[2]
        out[0] = SH_K[0]
        out[1] = SH_K[1] * y
        out[2] = SH_K[2] * z
        out[3] = SH_K[3] * x
        out[4] = SH_K[4] * y * x
        out[5] = SH_K[5] * y * z
        out[6] = SH_K[6] * (3 * z * z - 1)
        out[7] = SH_K[7] * z * x
        out[8] = SH_K[8] * (x * x - y * y)
    }

    private val SH_K = floatArrayOf(
        0.282095f,
        0.488603f, 0.488603f, 0.488603f,
        1.092548f, 1.092548f, 0.315392f, 1.092548f, 0.546274f,
    )

    private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun normalize(v: FloatArray): FloatArray {
        val l = sqrt(dot(v, v))
        return floatArrayOf(v[0] / l, v[1] / l, v[2] / l)
    }
}
