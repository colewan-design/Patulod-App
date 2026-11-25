package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun wholePesosDropTheirCentavos() {
        assertEquals("₱100", Money.pesos(100).peso())
    }

    @Test
    fun centavosAreAlwaysTwoDigits() {
        assertEquals("₱289.80", Money(28_980).peso())
        assertEquals("₱5.05", Money(505).peso())
    }

    @Test
    fun thousandsAreGrouped() {
        assertEquals("₱1,250", Money.pesos(1_250).peso())
        assertEquals("₱1,000,000", Money.pesos(1_000_000).peso())
    }

    @Test
    fun zeroIsShownAsZero() {
        assertEquals("₱0", Money.Zero.peso())
    }

    @Test
    fun amountsAdd() {
        assertEquals(Money.pesos(600), Money.pesos(100) + Money.pesos(500))
    }
}
