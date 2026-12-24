package com.patulod.core.motorcycle3d

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * One motorcycle Komyuter has a 3D model of, as `assets/motorcycles/catalog.json`
 * describes it. Lengths are metres in glTF axes: +Y up, +X the rider's right, the
 * bike facing -Z, the origin on the ground midway between the axles.
 */
data class MotorcycleModel(
    val id: String,
    /** "Yamaha Aerox 155" */
    val name: String,
    /**
     * Whole words in a rider's "make and model" that mean this bike: "aerox", "nvx".
     * An entry of several words, "click 125", needs all of them, in any order.
     */
    val matchWords: List<String>,
    /** The first model year that looks like this. A bike from before it, or of unknown year, isn't this one; null matches any year. */
    val minYear: Int?,
    /** Asset paths under `assets/motorcycles/`, most detailed first. */
    val lods: List<String>,
    val shadow: String,
    val boundsMin: FloatArray,
    val boundsMax: FloatArray,
    /** Points on the bike's outline (x, y, z, x, y, z, …), for framing it tightly at any angle. */
    val outline: FloatArray,
    /** sRGB, 0xRRGGBB: the paint before anyone says otherwise. */
    val defaultColor: Int,
    val defaultSecondaryColor: Int,
    val steeringNode: String,
    val steeringLimitDeg: Float,
) {
    override fun equals(other: Any?): Boolean = other is MotorcycleModel && other.id == id
    override fun hashCode(): Int = id.hashCode()
}

/**
 * The 3D models the app carries, and which of them a rider's motorcycle is.
 * Read once from assets; tiny, so it's read on whichever thread asks first.
 */
object MotorcycleCatalog {
    private const val TAG = "Motorcycle3d"
    private const val ROOT = "motorcycles/"

    @Volatile
    private var models: List<MotorcycleModel>? = null

    fun all(context: Context): List<MotorcycleModel> =
        models ?: synchronized(this) {
            models ?: load(context).also { models = it }
        }

    /**
     * The model for what a rider typed as their make and model ("Yamaha Mio Aerox
     * 155", "aerox s"), or null when Komyuter has no 3D model of that bike yet.
     * Where older versions look different ([MotorcycleModel.minYear]) it takes the [year] too.
     */
    fun find(context: Context, makeAndModel: String?, year: Int?): MotorcycleModel? = match(all(context), makeAndModel, year)

    /** A model [makeAndModel] could be, were its [year] known. */
    fun needsYear(context: Context, makeAndModel: String?, year: Int?): Boolean =
        year == null && find(context, makeAndModel, null) == null && find(context, makeAndModel, Int.MAX_VALUE) != null

    internal fun match(models: List<MotorcycleModel>, makeAndModel: String?, year: Int? = null): MotorcycleModel? {
        val words = wordsOf(makeAndModel ?: return null)
        if (words.isEmpty()) return null
        return models.firstOrNull { model ->
            model.matchWords.any { entry -> words.containsAll(entry.split(' ')) } &&
                (model.minYear == null || (year != null && year >= model.minYear))
        }
    }

    internal fun assetPath(relative: String): String = ROOT + relative

    /** Lower-case words, split on anything that isn't a letter or a digit: "Mio-Aerox155" → mio, aerox155, … */
    internal fun wordsOf(text: String): Set<String> {
        val lower = text.lowercase()
        val words = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toMutableSet()
        // "Aerox155" and "Click125i": also the name and the displacement on their own.
        words += Regex("[a-z]{3,}|[0-9]{2,}").findAll(lower).map { it.value }
        return words
    }

    private fun load(context: Context): List<MotorcycleModel> = runCatching {
        val json = context.assets.open(ROOT + "catalog.json").bufferedReader().use { it.readText() }
        val list = JSONObject(json).getJSONArray("motorcycles")
        (0 until list.length()).map { i -> parse(list.getJSONObject(i)) }
    }.getOrElse {
        Log.w(TAG, "No 3D motorcycle catalogue", it)
        emptyList()
    }

    private fun parse(o: JSONObject): MotorcycleModel {
        val lods = o.getJSONObject("lods")
        val bounds = o.getJSONObject("bounds_m")
        val steering = o.getJSONObject("steering")
        return MotorcycleModel(
            id = o.getString("id"),
            name = o.getString("name"),
            matchWords = o.getJSONArray("match_words").strings().map { it.lowercase() },
            minYear = if (o.has("min_year")) o.getInt("min_year") else null,
            lods = lods.keys().asSequence().sorted().map { lods.getJSONObject(it).getString("file") }.toList(),
            shadow = o.getString("shadow"),
            boundsMin = bounds.getJSONArray("min").floats(),
            boundsMax = bounds.getJSONArray("max").floats(),
            outline = o.optJSONArray("outline_m")?.let { points ->
                FloatArray(points.length() * 3) { points.getJSONArray(it / 3).getDouble(it % 3).toFloat() }
            } ?: FloatArray(0),
            defaultColor = hex(o.getString("default_color")),
            defaultSecondaryColor = hex(o.getString("default_secondary_color")),
            steeringNode = steering.getString("node"),
            steeringLimitDeg = steering.getDouble("limit_deg").toFloat(),
        )
    }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
    private fun JSONArray.floats(): FloatArray = FloatArray(length()) { getDouble(it).toFloat() }
    private fun hex(value: String): Int = value.removePrefix("#").toInt(16)
}
