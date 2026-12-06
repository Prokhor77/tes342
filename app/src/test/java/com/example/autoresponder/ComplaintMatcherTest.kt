package com.example.autoresponder

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplaintMatcherTest {
    private val matcher = ComplaintMatcher(listOf("чин", "почин"))

    @Test fun matchesRepairRequests() {
        assertTrue(matcher.matches("почините машину"))
        assertTrue(matcher.matches("Чини плиз"))
        assertTrue(matcher.matches("ПОЧИНИ"))
    }

    @Test fun ignoresUnrelatedWords() {
        assertFalse(matcher.matches("помогите"))
        assertFalse(matcher.matches("машина"))
        assertFalse(matcher.matches("причина"))
    }
}
