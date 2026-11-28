package com.patulod.core.model

import java.time.LocalDateTime

/**
 * One entry of the in-app history (plan §5, notifications): an offer, a
 * choice, a step, a closing. [errandId] opens the errand it is about.
 */
data class Notice(
    val id: String,
    val title: String,
    val body: String,
    val errandId: String?,
    val code: String?,
    val read: Boolean,
    val at: LocalDateTime,
)

/** A place the customer keeps to fill a stop in one tap: "Home", "Lola's house". */
data class SavedPlace(
    val id: String,
    val name: String,
    val label: String,
    val address: String,
    val landmark: String?,
    val locality: String?,
    val serviceAreaId: Long,
    /** "Sto. Tomas, Baguio City". */
    val area: String,
    val point: GeoPoint?,
)

/** How someone likes to be reached about an errand. The wire names are the API's. */
enum class ContactPreference(val wire: String, val label: String) {
    CallOrMessage("call_or_message", "Calls or messages"),
    MessageOnly("message_only", "Messages only"),
    ;

    companion object {
        fun fromWire(value: String?): ContactPreference = entries.firstOrNull { it.wire == value } ?: CallOrMessage
    }
}
