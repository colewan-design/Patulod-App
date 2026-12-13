package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FareGuideTest {

    @Test
    fun shortRidesPayTheBaseFare() {
        assertEquals(Money.pesos(50), FareGuide.suggest(800.0))
        assertEquals(Money.pesos(50), FareGuide.suggest(2_000.0))
    }

    @Test
    fun theMiddleStretchAddsTenPesosAKmRoundedUpToFive() {
        // 50 + 2.3 km × 10 = 73 → 75
        assertEquals(Money.pesos(75), FareGuide.suggest(4_300.0))
        // 50 + 5 km × 10
        assertEquals(Money.pesos(100), FareGuide.suggest(7_000.0))
    }

    @Test
    fun beyondSevenKmEachKmCostsFifteen() {
        // SM City Baguio to Benguet State University by road, about 12.4 km: 50 + 50 + 5.4 × 15 = 181 → 185
        assertEquals(Money.pesos(185), FareGuide.suggest(12_400.0))
    }

    @Test
    fun noDistanceNoSuggestion() {
        assertNull(FareGuide.suggest(0.0))
        assertNull(FareGuide.suggest(-5.0))
        assertNull(FareGuide.suggest(Double.NaN))
    }
}
