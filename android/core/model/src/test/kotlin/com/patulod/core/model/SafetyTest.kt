package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SafetyTest {

    @Test
    fun eachSideGetsOnlyItsOwnReasons() {
        val customer = ReportReason.choicesFor(ErrandSide.Customer, matched = true)
        val rider = ReportReason.choicesFor(ErrandSide.Rider, matched = true)

        assertTrue(ReportReason.Items in customer)
        assertFalse(ReportReason.Prohibited in customer)
        assertTrue(ReportReason.Prohibited in rider)
        assertFalse(ReportReason.Items in rider)
        assertNotEquals(ReportReason.Payment.label(ErrandSide.Customer), ReportReason.Payment.label(ErrandSide.Rider))
        assertEquals(ReportReason.Other, customer.last())
    }

    @Test
    fun beforeAnyoneIsChosenNobodyCanHaveBrokenAnAgreement() {
        val browsing = ReportReason.choicesFor(ErrandSide.Rider, matched = false)

        assertEquals(
            listOf(ReportReason.Prohibited, ReportReason.Harassment, ReportReason.Unsafe, ReportReason.Fake, ReportReason.Other),
            browsing,
        )
    }

    @Test
    fun aCustomerBlockedFromTheFeedStaysNameless() {
        val unseen = BlockedPerson(7, name = null, side = ErrandSide.Customer, code = "PT-1004", at = LocalDateTime.now())

        assertEquals("A customer", unseen.title)
        assertEquals("Customer on PT-1004", unseen.detail)
    }
}
