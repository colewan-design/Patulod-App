package com.patulod.core.motorcycle3d

/** How the body panels catch the light. */
enum class PaintFinish(
    internal val roughness: Float,
    internal val metallic: Float,
    internal val clearCoat: Float,
    internal val clearCoatRoughness: Float,
) {
    /** Factory gloss under clear coat: the asset's own MAT_BODY_PRIMARY. */
    Gloss(0.30f, 0f, 1f, 0.04f),

    /** "Matte black": no clear coat, a soft sheen. */
    Matte(0.62f, 0f, 0f, 0.30f),

    /** Silver, gold, candy and pearl paints: metal flake under clear coat. */
    Metallic(0.36f, 0.55f, 1f, 0.05f),
}

/**
 * A body colour as the 3D model wears it: the main panels and, for two-tone
 * paint ("Black/Red"), the accent panels. Colours are sRGB 0xRRGGBB.
 */
data class MotorcyclePaint(
    val primary: Int,
    val finish: PaintFinish = PaintFinish.Gloss,
    val secondary: Int? = null,
) {
    companion object {
        /**
         * Reads what a rider typed as their motorcycle's colour: "Red", "matte
         * black", "Racing blue", "Itim", "pula at itim", "Black/Red", "#1F4FB4".
         * English and Tagalog names; a finish word anywhere ("matte", "metallic",
         * "pearl") applies to the whole bike. Null when no colour is recognised,
         * so the caller can keep the model's own paint rather than guess.
         */
        fun parse(text: String?): MotorcyclePaint? {
            if (text.isNullOrBlank()) return null
            val tokens = text.lowercase().split(Regex("[^a-z0-9#]+")).filter { it.isNotEmpty() }
            var finish: PaintFinish? = null
            val found = mutableListOf<Named>()
            var shade = 0 // -1 darker, +1 lighter, for the next colour named
            var i = 0
            while (i < tokens.size) {
                val token = tokens[i]
                val pair = if (i + 1 < tokens.size) "$token ${tokens[i + 1]}" else null
                val named = pair?.let { NAMES[it] }
                when {
                    named != null -> {
                        found += named.shaded(shade); shade = 0; i += 2; continue
                    }
                    token.startsWith("#") -> hex(token)?.let { found += Named(it); shade = 0 }
                    token in FINISHES -> finish = FINISHES.getValue(token)
                    token in DARKER -> shade = -1
                    token in LIGHTER -> shade = 1
                    else -> NAMES[token]?.let { found += it.shaded(shade); shade = 0 }
                }
                i++
            }
            val first = found.firstOrNull() ?: return null
            val second = found.drop(1).firstOrNull { it.rgb != first.rgb }
            return MotorcyclePaint(
                primary = first.rgb,
                finish = finish ?: first.finish ?: PaintFinish.Gloss,
                secondary = second?.rgb,
            )
        }

        /**
         * Colours a rider can pick with one tap, in the words the parser reads
         * back. The first few are the Aerox's own factory colours.
         */
        val Swatches: List<String> = listOf(
            "Matte black", "Matte red", "Racing blue", "Cyan", "Yellow", "White",
            "Black", "Grey", "Silver", "Red", "Blue", "Green", "Orange", "Maroon",
        )

        private class Named(val rgb: Int, val finish: PaintFinish? = null) {
            fun shaded(shade: Int): Named = when (shade) {
                -1 -> Named(mix(rgb, 0x000000, 0.45f), finish)
                1 -> Named(mix(rgb, 0xFFFFFF, 0.45f), finish)
                else -> this
            }
        }

        private fun mix(a: Int, b: Int, t: Float): Int {
            fun ch(shift: Int) = ((a shr shift and 0xFF) * (1 - t) + (b shr shift and 0xFF) * t).toInt().coerceIn(0, 255)
            return (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }

        private fun hex(token: String): Int? {
            val digits = token.removePrefix("#")
            return when {
                digits.length == 6 -> digits.toIntOrNull(16)
                digits.length == 3 -> digits.toIntOrNull(16)?.let { v ->
                    val r = v shr 8 and 0xF; val g = v shr 4 and 0xF; val b = v and 0xF
                    (r * 17 shl 16) or (g * 17 shl 8) or (b * 17)
                }
                else -> null
            }
        }

        private val FINISHES: Map<String, PaintFinish> = buildMap {
            listOf("matte", "matt", "mat", "flat", "doff", "dop", "satin", "frosted").forEach { put(it, PaintFinish.Matte) }
            listOf("metallic", "metalik", "metal", "candy", "pearl", "perlas", "chrome", "kromo").forEach { put(it, PaintFinish.Metallic) }
            listOf("gloss", "glossy", "shiny", "makintab").forEach { put(it, PaintFinish.Gloss) }
        }
        private val DARKER = setOf("dark", "deep", "madilim", "matingkad")
        private val LIGHTER = setOf("light", "pale", "baby", "maputla", "mapusyaw")

        private val NAMES: Map<String, Named> = buildMap {
            fun name(rgb: Int, vararg words: String, finish: PaintFinish? = null) = words.forEach { put(it, Named(rgb, finish)) }
            // Whites, blacks and greys
            name(0xE8E8E8, "white", "puti", "blanco")
            name(0xEFEDE6, "pearl white", "perlas puti")
            name(0xE6DCC3, "cream", "ivory", "krema", "beige", "off white")
            name(0x151619, "black", "itim", "negro", "jet black")
            name(0x6E7277, "grey", "gray", "abo", "abuhin", "kulay abo")
            name(0x3B3E42, "charcoal", "graphite", "dark grey", "dark gray")
            name(0x4A4F55, "gunmetal", "gun metal", finish = PaintFinish.Metallic)
            name(0x8A8D8F, "nardo", "cement")
            name(0xB8BBC0, "silver", "pilak", finish = PaintFinish.Metallic)
            // Reds and pinks
            name(0xC0121E, "red", "pula")
            name(0xB00D1E, "candy red", finish = PaintFinish.Metallic)
            name(0x6B1220, "maroon", "wine", "burgundy", "marun")
            name(0xE56A9A, "pink", "rosas")
            name(0xC2185B, "magenta", "fuchsia")
            // Blues and greens
            name(0x1F4FB4, "blue", "asul", "bughaw", "azul")
            name(0x2150C8, "racing blue", "yamaha blue", "gp blue")
            name(0x1D3FA0, "royal blue")
            name(0x15254D, "navy", "navy blue", "midnight blue")
            name(0x79AEE0, "sky blue", "light blue", "baby blue")
            name(0x18A8C8, "cyan", "aqua")
            name(0x117C82, "teal", "tosca")
            name(0x22B8B0, "turquoise")
            name(0x1F7A3E, "green", "berde", "luntian", "verde")
            name(0x556032, "army green", "olive", "military green", "army")
            name(0x8CC63F, "lime", "lime green", "neon green")
            name(0x0F7C4F, "emerald")
            name(0x98D8B9, "mint", "mint green")
            // Yellows, oranges, browns, metals
            name(0xF2C200, "yellow", "dilaw")
            name(0xC9A227, "mustard")
            name(0xE8661C, "orange", "kahel", "dalandan")
            name(0x5A3A24, "brown", "kayumanggi", "tsokolate", "chocolate", "coffee")
            name(0x8C6239, "bronze", "tanso", finish = PaintFinish.Metallic)
            name(0xA0522D, "copper", finish = PaintFinish.Metallic)
            name(0xC9A13B, "gold", "ginto", finish = PaintFinish.Metallic)
            name(0xD5C29B, "champagne", finish = PaintFinish.Metallic)
            name(0xC99582, "rose gold", finish = PaintFinish.Metallic)
            // Purples
            name(0x5B2C83, "purple", "violet", "lila", "ube", "biyoleta")
            name(0xB39DDB, "lilac", "lavender")
        }
    }
}
