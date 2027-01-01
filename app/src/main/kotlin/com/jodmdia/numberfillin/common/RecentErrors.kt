package com.jodmdia.numberfillin.common

import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Remembers when the player last saw that something did not work, so the app does not ask for a review then. */
@Singleton
class RecentErrors @Inject constructor(private val clock: Clock) {
    private var lastAt: Long? = null

    fun note() {
        lastAt = clock.millis()
    }

    fun justShown(): Boolean = lastAt?.let { clock.millis() - it in 0..WINDOW } == true

    private companion object {
        const val WINDOW = 2 * 60_000L
    }
}
