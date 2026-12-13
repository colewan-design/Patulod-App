package com.patulod.core.model

import kotlin.math.ceil

/**
 * The fare the ride planner suggests for a road distance. Only a starting
 * point: the customer can change it, riders quote their own price, and
 * Komyuter never sets one.
 *
 * The rates are a placeholder until Komyuter settles its own: the 2019
 * motorcycle-taxi pilot matrix for Metro Manila (₱50 for the first 2 km,
 * ₱10 a km up to 7 km, ₱15 a km after that). The total is rounded up to the
 * next ₱5, as fares are quoted.
 */
object FareGuide {
    const val BASE_PESOS = 50
    const val BASE_KM = 2.0
    const val MIDDLE_PESOS_PER_KM = 10
    const val MIDDLE_UNTIL_KM = 7.0
    const val LONG_PESOS_PER_KM = 15

    /** The suggested fare for [distanceMeters] by road, or null for a distance that can't be a ride. */
    fun suggest(distanceMeters: Double): Money? {
        if (distanceMeters.isNaN() || distanceMeters <= 0.0) return null
        val km = distanceMeters / 1000.0
        val middle = (km.coerceAtMost(MIDDLE_UNTIL_KM) - BASE_KM).coerceAtLeast(0.0) * MIDDLE_PESOS_PER_KM
        val long = (km - MIDDLE_UNTIL_KM).coerceAtLeast(0.0) * LONG_PESOS_PER_KM
        val pesos = BASE_PESOS + middle + long
        return Money.pesos((ceil(pesos / 5.0) * 5).toLong())
    }
}
