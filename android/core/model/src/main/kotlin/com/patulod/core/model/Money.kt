package com.patulod.core.model

import kotlin.math.abs

/**
 * An amount in integer centavos (stack.md §5). Never a floating-point peso.
 *
 * Komyuter does not process payments. Every amount in the app is an
 * informational record of what a customer and a rider agreed to settle
 * directly between themselves.
 */
@JvmInline
value class Money(val centavos: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(centavos + other.centavos)

    override fun compareTo(other: Money): Int = centavos.compareTo(other.centavos)

    val isZero: Boolean get() = centavos == 0L

    /**
     * "₱100", "₱1,250", "₱289.80".
     *
     * Whole pesos drop their centavos, because a rider's fee is quoted in
     * whole pesos and "₱100.00" reads as a receipt rather than a price.
     */
    fun peso(): String {
        val sign = if (centavos < 0) "-" else ""
        val magnitude = abs(centavos)
        val whole = magnitude / 100
        val cents = magnitude % 100
        val grouped = whole.toString().reversed().chunked(3).joinToString(",").reversed()
        return if (cents == 0L) {
            "$sign₱$grouped"
        } else {
            "$sign₱$grouped.${cents.toString().padStart(2, '0')}"
        }
    }

    companion object {
        val Zero = Money(0)

        fun pesos(whole: Long): Money = Money(whole * 100)
    }
}
