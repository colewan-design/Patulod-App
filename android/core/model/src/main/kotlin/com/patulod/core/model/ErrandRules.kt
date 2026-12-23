package com.patulod.core.model

/**
 * The fee suggestion's rates and the item limits. The API sends them
 * (`config/patulod.php`), so they can change without an app update; the
 * defaults here serve until it answers.
 */
data class ErrandRules(
    val fees: FeeGuide = FeeGuide(),
    val items: ItemLimits = ItemLimits(),
)

/** What one errand may carry. */
data class ItemLimits(
    val maxWeightKg: Int = 15,
    val maxSideCm: Int = 45,
    val maxValue: Money = Money.pesos(5_000),
    val maxPurchaseBudget: Money = Money.pesos(3_000),
) {
    /** One line for the post form. */
    val summary: String
        get() = "Up to $maxWeightKg kg and about $maxSideCm × $maxSideCm × $maxSideCm cm, worth up to ${maxValue.peso()}. Nothing is insured."
}

/**
 * The fee the app suggests for a road distance. Only a starting point: the
 * customer can change it, riders quote their own price, and Komyuter never
 * sets one. The total is rounded up to the next ₱5, as fares are quoted.
 */
data class FeeGuide(
    /** Covers the first [baseMeters] by road. */
    val base: Money = Money.pesos(60),
    val baseMeters: Int = 2_000,
    val perKm: Money = Money.pesos(10),
    /** Added on top, by category. */
    val extras: Map<ErrandCategory, Money> = mapOf(
        ErrandCategory.Pabili to Money.pesos(30),
        ErrandCategory.Queueing to Money.pesos(50),
    ),
) {
    /** The suggestion for [distanceMeters], or null for a distance that can't be an errand. */
    fun suggest(distanceMeters: Double, category: ErrandCategory): Money? {
        if (distanceMeters.isNaN() || distanceMeters <= 0.0) return null
        val beyond = (distanceMeters.toLong() - baseMeters).coerceAtLeast(0)
        val centavos = base.centavos + beyond * perKm.centavos / 1_000 + (extras[category]?.centavos ?: 0)
        return Money((centavos + STEP - 1) / STEP * STEP)
    }

    private companion object {
        const val STEP = 500L
    }
}
