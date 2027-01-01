package com.jodmdia.numberfillin

import com.jodmdia.numberfillin.review.ReviewPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPolicyTest {
    private val now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1_000L

    private fun ask(solved: Int = 3, last: Long? = null, ad: Boolean = false, error: Boolean = false) =
        ReviewPolicy.mayAsk(solved, last, now, ad, error)

    @Test
    fun `asks after the third solved puzzle`() {
        assertFalse(ask(solved = 2))
        assertTrue(ask(solved = 3))
    }

    @Test
    fun `asks at most once in 90 days`() {
        assertFalse(ask(last = now - 90 * day + 1))
        assertTrue(ask(last = now - 90 * day))
        assertFalse(ask(last = now + day))
    }

    @Test
    fun `never right after an ad or an error`() {
        assertFalse(ask(ad = true))
        assertFalse(ask(error = true))
    }
}
