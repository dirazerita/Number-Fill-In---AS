package com.jodmdia.numberfillin.ads

import org.junit.Assert.assertEquals
import org.junit.Test

class AdPolicyTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val regular = AdHistory(launches = 10, coreTaskDone = true)

    private fun result(moment: AdMoment = AdMoment.AFTER_RESULT, puzzleMillis: Long = 5 * minute, running: Boolean = false, at: Long = now) =
        AdRequestContext(moment, at, loadedAt = at - minute, puzzleMillis = puzzleMillis, taskRunning = running)

    private fun comeBack(away: Long = 30 * minute, running: Boolean = false, age: Long = minute) =
        AdRequestContext(AdMoment.RETURN_TO_APP, now, loadedAt = now - age, awayMillis = away, taskRunning = running)

    private fun hint(age: Long = minute) = AdRequestContext(AdMoment.HINT_REQUEST, now, loadedAt = now - age, taskRunning = true)

    private fun assertBlocked(reason: BlockReason, decision: AdDecision) = assertEquals(AdDecision.Block(reason), decision)

    private fun interstitial(history: AdHistory, request: AdRequestContext) = AdPolicy.decide(FullScreenFormat.INTERSTITIAL, history, request)
    private fun rewarded(history: AdHistory, request: AdRequestContext) = AdPolicy.decide(FullScreenFormat.REWARDED, history, request)
    private fun appOpen(history: AdHistory, request: AdRequestContext) = AdPolicy.decide(FullScreenFormat.APP_OPEN, history, request)

    @Test
    fun `interstitial is allowed after a finished puzzle`() = assertEquals(AdDecision.Allow, interstitial(regular, result()))

    @Test
    fun `no interstitial on launch, exit, back or during a task`() {
        for (moment in AdMoment.entries - AdMoment.AFTER_RESULT) {
            assertBlocked(BlockReason.WRONG_MOMENT, interstitial(regular, result(moment)))
        }
        assertBlocked(BlockReason.TASK_RUNNING, interstitial(regular, result(running = true)))
    }

    @Test
    fun `at most one interstitial in four minutes`() {
        val history = regular.shown(FullScreenFormat.INTERSTITIAL, now).acted().acted()
        assertBlocked(BlockReason.TOO_SOON, interstitial(history, result(at = now + 4 * minute - 1)))
        assertEquals(AdDecision.Allow, interstitial(history, result(at = now + 4 * minute)))
    }

    @Test
    fun `a clock that was set back does not open the gate`() {
        val history = regular.shown(FullScreenFormat.INTERSTITIAL, now).acted().acted()
        assertBlocked(BlockReason.TOO_SOON, interstitial(history, result(at = now - 60 * minute)))
    }

    @Test
    fun `two meaningful actions lie between interstitials`() {
        val one = regular.shown(FullScreenFormat.INTERSTITIAL, now).acted()
        assertBlocked(BlockReason.TOO_FEW_ACTIONS, interstitial(one, result(at = now + 10 * minute)))
        assertEquals(AdDecision.Allow, interstitial(one.acted(), result(at = now + 10 * minute)))
    }

    @Test
    fun `never two full-screen ads in a row, whatever the formats`() {
        for (format in FullScreenFormat.entries) {
            val history = regular.shown(format, now - 60 * minute)
            assertBlocked(BlockReason.TWO_IN_A_ROW, interstitial(history, result()))
            assertBlocked(BlockReason.TWO_IN_A_ROW, rewarded(history, hint()))
            assertBlocked(BlockReason.TWO_IN_A_ROW, appOpen(history, comeBack()))
        }
    }

    @Test
    fun `no full-screen ad in the first session before the first solved puzzle`() {
        val first = AdHistory().launched()
        assertBlocked(BlockReason.FIRST_SESSION, interstitial(first, result()))
        assertBlocked(BlockReason.FIRST_SESSION, rewarded(first, hint()))
        assertBlocked(BlockReason.FIRST_LAUNCHES, appOpen(first, comeBack()))
        assertEquals(AdDecision.Allow, interstitial(first.solved(), result()))
        assertEquals(AdDecision.Allow, rewarded(first.solved(), hint()))
    }

    @Test
    fun `interstitial needs a puzzle of two minutes`() {
        assertBlocked(BlockReason.SHORT_PUZZLE, interstitial(regular, result(puzzleMillis = 2 * minute - 1)))
        assertEquals(AdDecision.Allow, interstitial(regular, result(puzzleMillis = 2 * minute)))
    }

    @Test
    fun `app open ad needs thirty minutes away`() {
        assertBlocked(BlockReason.SHORT_ABSENCE, appOpen(regular, comeBack(away = 30 * minute - 1)))
        assertEquals(AdDecision.Allow, appOpen(regular, comeBack(away = 30 * minute)))
    }

    @Test
    fun `no app open ad on the first three launches`() {
        for (launches in 1..3) assertBlocked(BlockReason.FIRST_LAUNCHES, appOpen(regular.copy(launches = launches), comeBack()))
        assertEquals(AdDecision.Allow, appOpen(regular.copy(launches = 4), comeBack()))
    }

    @Test
    fun `no app open ad over a running task`() = assertBlocked(BlockReason.TASK_RUNNING, appOpen(regular, comeBack(running = true)))

    @Test
    fun `app open ad is not older than four hours`() {
        assertEquals(AdDecision.Allow, appOpen(regular, comeBack(age = 4 * 60 * minute)))
        assertBlocked(BlockReason.AD_TOO_OLD, appOpen(regular, comeBack(age = 4 * 60 * minute + 1)))
    }

    @Test
    fun `app open ad only when returning`() {
        for (moment in AdMoment.entries - AdMoment.RETURN_TO_APP) {
            assertBlocked(BlockReason.WRONG_MOMENT, appOpen(regular, comeBack().copy(moment = moment)))
        }
    }

    @Test
    fun `rewarded ad only when the player asks for hints`() {
        assertEquals(AdDecision.Allow, rewarded(regular, hint()))
        for (moment in AdMoment.entries - AdMoment.HINT_REQUEST) {
            assertBlocked(BlockReason.WRONG_MOMENT, rewarded(regular, hint().copy(moment = moment)))
        }
    }

    @Test
    fun `stale interstitial and rewarded ads are not shown`() {
        val old = 60 * minute + 1
        assertBlocked(BlockReason.AD_TOO_OLD, interstitial(regular, result().copy(loadedAt = now - old)))
        assertBlocked(BlockReason.AD_TOO_OLD, rewarded(regular, hint(age = old)))
    }
}
