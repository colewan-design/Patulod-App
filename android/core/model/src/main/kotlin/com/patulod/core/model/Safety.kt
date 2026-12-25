package com.patulod.core.model

import java.time.LocalDateTime

/** Which side of an errand someone is on. */
enum class ErrandSide { Customer, Rider }

/**
 * Why someone reports the other side of an errand (plan §5.1, §5.2, §9). The
 * wire names are the API's; each side reads its own words, and a reason that
 * makes no sense from one side has no words there.
 */
enum class ReportReason(val wire: String, private val fromCustomer: String?, private val fromRider: String?) {
    Payment("payment", "Asked for more than we agreed", "Didn't pay what we agreed"),
    NoShow("no_show", "Didn't show up or went silent", "Didn't show up or went silent"),
    Items("items", "Items missing, wrong or damaged", null),
    Prohibited("prohibited", null, "The errand isn't allowed"),
    Harassment("harassment", "Rude or harassing", "Rude or harassing"),
    Unsafe("unsafe", "I felt unsafe", "I felt unsafe"),
    Fake("fake", "Not a real rider", "Fake errand or account"),
    Other("other", "Something else", "Something else"),
    ;

    /** This reason in the words of the side reporting; null when that side can't give it. */
    fun label(side: ErrandSide): String? = if (side == ErrandSide.Customer) fromCustomer else fromRider

    /** The API refuses "something else" without a word about what. */
    val needsDetails: Boolean get() = this == Other

    companion object {
        /**
         * What [side] can choose from. Before anyone was chosen ([matched]
         * false) nobody has failed to pay, show up or bring the right things.
         */
        fun choicesFor(side: ErrandSide, matched: Boolean): List<ReportReason> = entries.filter { reason ->
            reason.label(side) != null && (matched || reason !in setOf(Payment, NoShow, Items))
        }
    }
}

/** Someone this person doesn't want to be matched with again. */
data class BlockedPerson(
    val userId: Long,
    /** Null for a customer blocked from the feed: the rider never saw their name. */
    val name: String?,
    val side: ErrandSide,
    /** The errand they were blocked from. */
    val code: String,
    val at: LocalDateTime,
) {
    val title: String get() = name ?: "A customer"
    val detail: String get() = "${if (side == ErrandSide.Rider) "Rider" else "Customer"} on $code"
}

/** What both apps say about staying safe, and what nobody may ask for (plan §3, §9). */
object SafetyCopy {

    /** The national emergency number. */
    const val EMERGENCY_NUMBER = "911"

    /** Under every report: what to do first, and what Komyuter can't do. */
    const val REPORT_LIMITS = "Komyuter never holds the money, so we can't give refunds or decide who owes whom."

    /** Errands that aren't allowed. The Terms on the website list the same. */
    val notAllowed: List<String> = listOf(
        "Anything illegal to have, sell or carry",
        "Drugs, and medicine that needs a prescription",
        "Weapons, fireworks, fuel and other dangerous things",
        "Cash, jewellery and bank cards",
        "Original IDs, passports and land titles",
        "Alcohol, cigarettes and vapes",
        "Live animals",
        "People, unless you ask for a ride",
        "Anything that needs a license, a permit or a signature the rider can't give",
    )

    fun before(side: ErrandSide): List<String> = when (side) {
        ErrandSide.Customer -> listOf(
            "Look at the rider's profile, stars and reviews before you choose.",
            "Agree how the goods are paid for before the rider buys them.",
            "Check that the person and the plate number match the app.",
        )
        ErrandSide.Rider -> listOf(
            "Read the whole errand before you offer. If it isn't allowed, report it.",
            "You never have to use your own money. Agree how the goods are paid for first.",
            "You may look inside before you take something. If it isn't allowed or safe to carry, say no.",
        )
    }

    fun during(side: ErrandSide): List<String> = when (side) {
        ErrandSide.Customer -> listOf(
            "Keep to messages in Komyuter, so there's a record.",
            "Meet at a gate, a lobby or a store if you'd rather not have someone at your door.",
            "Never share a sign-in code. Komyuter won't ask for one.",
        )
        ErrandSide.Rider -> listOf(
            "Stop somewhere safe before you use your phone.",
            "Keep to messages in Komyuter, so there's a record.",
            "Never share a sign-in code. Komyuter won't ask for one.",
        )
    }

    fun ifItGoesWrong(side: ErrandSide): List<String> {
        val other = if (side == ErrandSide.Customer) "rider" else "customer"
        return listOf(
            "Leave if you feel unsafe. No errand is worth it.",
            "Report the $other from the errand or your conversation. Komyuter looks into it, and they aren't told.",
            "Block them, and you won't be matched again.",
            REPORT_LIMITS,
        )
    }
}
