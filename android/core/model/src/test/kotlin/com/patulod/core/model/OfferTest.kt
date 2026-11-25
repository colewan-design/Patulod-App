package com.patulod.core.model

import com.patulod.core.model.sample.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfferTest {

    private val open = SampleData.customerErrands.first { it.status == ErrandStatus.Open }
    private val offers = SampleData.offersFor(open)

    @Test
    fun acceptingRecordsTheQuotedFeeAsTheAgreement() {
        val chosen = offers[1]
        val assigned = open.accept(chosen, SampleData.now)!!
        assertEquals(ErrandStatus.Assigned, assigned.status)
        assertEquals(chosen.rider, assigned.rider)
        assertEquals(chosen.fee, assigned.agreedFee)
        assertEquals(SampleData.now.plusMinutes(chosen.minutes.toLong()), assigned.estimatedDoneAt)
    }

    @Test
    fun onlyAnOpenErrandCanBeAccepted() {
        val assigned = open.accept(offers[0], SampleData.now)!!
        assertNull(assigned.accept(offers[1], SampleData.now))
    }

    @Test
    fun anOfferForAnotherErrandIsRefused() {
        val other = SampleData.riderFeed.first()
        assertNull(open.accept(SampleData.offersFor(other)[0], SampleData.now))
    }

    @Test
    fun sampleOffersBelongToTheirErrandAndArePositive() {
        offers.forEach {
            assertEquals(open.id, it.errandId)
            assertTrue(it.fee > Money.Zero)
        }
    }
}
