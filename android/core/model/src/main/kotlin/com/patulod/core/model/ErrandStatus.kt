package com.patulod.core.model

/**
 * The errand lifecycle from the plan, §4. The wire values are the API's.
 *
 * Rides use the same steps. `picked_up_or_purchased` means the rider has
 * reached the pickup point, and `delivering_or_in_progress` means the
 * passenger is on board. ErrandCopy words them that way.
 */
enum class ErrandStatus(val wire: String) {
    Open("open"),
    Assigned("assigned"),
    OnTheWay("on_the_way"),
    PickedUpOrPurchased("picked_up_or_purchased"),
    DeliveringOrInProgress("delivering_or_in_progress"),
    Completed("completed"),
    Cancelled("cancelled"),
    Expired("expired"),
    Reported("reported"),
    ;

    /** A rider has been chosen and the errand is not finished. */
    val isInProgress: Boolean
        get() = this == Assigned || this == OnTheWay || this == PickedUpOrPurchased || this == DeliveringOrInProgress

    val isTerminal: Boolean
        get() = this == Completed || this == Cancelled || this == Expired || this == Reported

    /** Where the rider's "slide to confirm" moves the errand. Null where there is no forward step. */
    val next: ErrandStatus?
        get() = when (this) {
            Assigned -> OnTheWay
            OnTheWay -> PickedUpOrPurchased
            PickedUpOrPurchased -> DeliveringOrInProgress
            DeliveringOrInProgress -> Completed
            else -> null
        }

    companion object {
        /** The steps drawn on the progress track, in order. */
        val TRACK: List<ErrandStatus> = listOf(
            Assigned,
            OnTheWay,
            PickedUpOrPurchased,
            DeliveringOrInProgress,
            Completed,
        )

        fun fromWire(value: String?): ErrandStatus? = entries.firstOrNull { it.wire == value }
    }
}
