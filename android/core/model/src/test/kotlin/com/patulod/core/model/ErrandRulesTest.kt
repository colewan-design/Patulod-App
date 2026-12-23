package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ErrandRulesTest {
    private val fees = FeeGuide()

    @Test
    fun theAgreedExamples() {
        assertEquals(Money.pesos(60), fees.suggest(2_000.0, ErrandCategory.Parcel))
        assertEquals(Money.pesos(90), fees.suggest(5_000.0, ErrandCategory.Parcel))
        assertEquals(Money.pesos(120), fees.suggest(5_000.0, ErrandCategory.Pabili))
        assertEquals(Money.pesos(110), fees.suggest(1_200.0, ErrandCategory.Queueing))
    }

    @Test
    fun shortTripsPayTheBaseAndTheRestRoundsUpToFive() {
        assertEquals(Money.pesos(60), fees.suggest(300.0, ErrandCategory.Custom))
        // 60 + 2.3 km × 10 = 83 → 85
        assertEquals(Money.pesos(85), fees.suggest(4_300.0, ErrandCategory.FoodPickup))
    }

    @Test
    fun theServersRatesReplaceTheDefaults() {
        val dearer = FeeGuide(base = Money.pesos(80), baseMeters = 1_000, perKm = Money.pesos(15), extras = emptyMap())
        assertEquals(Money.pesos(110), dearer.suggest(3_000.0, ErrandCategory.Pabili))
    }

    @Test
    fun noDistanceNoSuggestion() {
        assertNull(fees.suggest(0.0, ErrandCategory.Parcel))
        assertNull(fees.suggest(-5.0, ErrandCategory.Parcel))
        assertNull(fees.suggest(Double.NaN, ErrandCategory.Parcel))
    }

    @Test
    fun theLimitsReadAsOneLine() {
        assertEquals("Up to 15 kg and about 45 × 45 × 45 cm, worth up to ₱5,000. Nothing is insured.", ItemLimits().summary)
    }
}
