package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileModelTest {

    @Test
    fun contactPreferenceReadsTheApisNamesAndDefaultsToCallsOrMessages() {
        assertEquals(ContactPreference.MessageOnly, ContactPreference.fromWire("message_only"))
        assertEquals(ContactPreference.CallOrMessage, ContactPreference.fromWire("call_or_message"))
        // A value this build doesn't know, or none, must not stop anyone from being called.
        assertEquals(ContactPreference.CallOrMessage, ContactPreference.fromWire("carrier_pigeon"))
        assertEquals(ContactPreference.CallOrMessage, ContactPreference.fromWire(null))
    }
}
