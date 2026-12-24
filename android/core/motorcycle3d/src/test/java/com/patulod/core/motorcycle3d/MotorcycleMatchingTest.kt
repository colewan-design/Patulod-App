package com.patulod.core.motorcycle3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MotorcycleMatchingTest {
    private val aerox = MotorcycleModel(
        id = "yamaha_aerox_155_v2",
        name = "Yamaha Aerox 155",
        matchWords = listOf("aerox", "nvx"),
        minYear = null,
        lods = listOf("a/lod0.glb"),
        shadow = "a/shadow.glb",
        boundsMin = floatArrayOf(-0.35f, 0f, -0.94f),
        boundsMax = floatArrayOf(0.35f, 1.24f, 1.04f),
        outline = FloatArray(0),
        defaultColor = 0xE8E8E8,
        defaultSecondaryColor = 0x33363B,
        steeringNode = "STEERING_PIVOT",
        steeringLimitDeg = 35f,
    )
    private val click = aerox.copy(id = "honda_click_125_2026", name = "Honda Click125", matchWords = listOf("click 125", "vario 125"))
    private val adv = aerox.copy(id = "honda_adv_160_2026", name = "Honda ADV160", matchWords = listOf("adv 160"))
    private val nmax = aerox.copy(id = "yamaha_nmax_155_v3", name = "Yamaha NMAX 155", matchWords = listOf("nmax", "n max"), minYear = 2025)
    private val models = listOf(adv, click, aerox, nmax)

    @Test
    fun `an ADV160 matches, and the other ADVs don't`() {
        listOf("Honda ADV160", "honda adv 160", "ADV-160 ABS").forEach { assertEquals(it, adv, MotorcycleCatalog.match(models, it)) }
        listOf("Honda ADV 150", "ADV350", "Honda ADV").forEach { assertNull(it, MotorcycleCatalog.match(models, it)) }
    }

    @Test
    fun `an NMAX is the new one only from 2025`() {
        listOf("Yamaha NMAX", "nmax155", "N-Max 155 Turbo").forEach {
            assertEquals(it, nmax, MotorcycleCatalog.match(models, it, 2025))
            assertEquals(it, nmax, MotorcycleCatalog.match(models, it, 2026))
            assertNull(it, MotorcycleCatalog.match(models, it, 2024))
            assertNull(it, MotorcycleCatalog.match(models, it, null))
        }
        // The others don't depend on the year.
        assertEquals(aerox, MotorcycleCatalog.match(models, "Aerox", 2019))
    }

    @Test
    fun `riders' own ways of writing the Aerox all match`() {
        listOf("Yamaha Mio Aerox 155", "aerox", "AEROX S", "Mio-Aerox155", "Yamaha NVX 155", "Aerox 155 Connected ABS")
            .forEach { assertEquals(it, aerox, MotorcycleCatalog.match(models, it)) }
    }

    @Test
    fun `riders' own ways of writing the Click 125 all match`() {
        listOf("Honda Click 125i", "click125", "Honda Click125i", "HONDA CLICK 125 SE", "Click-125", "Honda Vario 125")
            .forEach { assertEquals(it, click, MotorcycleCatalog.match(models, it)) }
    }

    @Test
    fun `other motorcycles and near misses don't`() {
        listOf("Honda Click", "Honda Click 160", "Click 150i", "Honda Wave 125", "Yamaha NMAX", "Yamaha Mio i 125", "Aeroxx", "", "   ", null)
            .forEach { assertNull(it, MotorcycleCatalog.match(models, it)) }
    }

    @Test
    fun `colour names read in English and Tagalog`() {
        assertEquals(0xC0121E, MotorcyclePaint.parse("Red")?.primary)
        assertEquals(0xC0121E, MotorcyclePaint.parse("pula")?.primary)
        assertEquals(0x151619, MotorcyclePaint.parse("Itim")?.primary)
        assertEquals(0x6E7277, MotorcyclePaint.parse("Gray")?.primary)
        assertEquals(0x2150C8, MotorcyclePaint.parse("Racing Blue")?.primary)
    }

    @Test
    fun `finish words set the finish, and some colours bring their own`() {
        assertEquals(PaintFinish.Matte, MotorcyclePaint.parse("Matte black")?.finish)
        assertEquals(PaintFinish.Matte, MotorcyclePaint.parse("doff red")?.finish)
        assertEquals(PaintFinish.Gloss, MotorcyclePaint.parse("Red")?.finish)
        assertEquals(PaintFinish.Metallic, MotorcyclePaint.parse("Silver")?.finish)
        assertEquals(PaintFinish.Metallic, MotorcyclePaint.parse("pearl blue")?.finish)
    }

    @Test
    fun `a second colour is the accent`() {
        val paint = MotorcyclePaint.parse("Matte Black/Red")
        assertNotNull(paint)
        assertEquals(0x151619, paint!!.primary)
        assertEquals(0xC0121E, paint.secondary)
        assertEquals(PaintFinish.Matte, paint.finish)
        assertEquals(0x151619, MotorcyclePaint.parse("pula at itim")?.secondary)
        assertNull(MotorcyclePaint.parse("red red")?.secondary)
    }

    @Test
    fun `two-word names win over their parts`() {
        assertEquals(0x79AEE0, MotorcyclePaint.parse("light blue")?.primary)
        assertEquals(0x3B3E42, MotorcyclePaint.parse("Dark grey")?.primary)
        assertEquals(0x556032, MotorcyclePaint.parse("Army green")?.primary)
        // "dark" with a colour that has no two-word name of its own darkens it.
        val darkRed = MotorcyclePaint.parse("dark red")!!.primary
        assert((darkRed shr 16 and 0xFF) < 0xC0)
    }

    @Test
    fun `hex codes and unknown words`() {
        assertEquals(0x1F4FB4, MotorcyclePaint.parse("#1F4FB4")?.primary)
        assertEquals(0xFF0000, MotorcyclePaint.parse("#f00")?.primary)
        assertNull(MotorcyclePaint.parse("Chameleon"))
        assertNull(MotorcyclePaint.parse(""))
        assertNull(MotorcyclePaint.parse(null))
    }

    @Test
    fun `every swatch reads back as a colour`() {
        MotorcyclePaint.Swatches.forEach { assertNotNull(it, MotorcyclePaint.parse(it)) }
    }
}
