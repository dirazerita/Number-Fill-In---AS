package com.jodmdia.numberfillin.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TcfConsentTest {
    @Test
    fun `outside the GDPR statistics are allowed`() = assertTrue(TcfConsent.allowsStatistics(0, ""))

    @Test
    fun `inside the GDPR both purposes are needed`() {
        assertTrue(TcfConsent.allowsStatistics(1, "1111111111"))
        assertTrue(TcfConsent.allowsStatistics(1, "10000001"))
        assertFalse(TcfConsent.allowsStatistics(1, "01111111"))
        assertFalse(TcfConsent.allowsStatistics(1, "1111111"))
        assertFalse(TcfConsent.allowsStatistics(1, ""))
    }
}
