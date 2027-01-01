package com.jodmdia.numberfillin.ads

enum class FullScreenFormat { INTERSTITIAL, REWARDED, APP_OPEN }

/** Where in the app a full-screen ad is asked for. */
enum class AdMoment {
    /** "Next puzzle" on the result screen. The only place for an interstitial. */
    AFTER_RESULT,

    /** The player asked for more hints. */
    HINT_REQUEST,

    /** The app came back to the foreground. */
    RETURN_TO_APP,
    APP_LAUNCH,
    APP_EXIT,
    BACK_BUTTON,
    DURING_TASK,
}

enum class BlockReason {
    WRONG_MOMENT,
    FIRST_SESSION,
    TOO_SOON,
    TOO_FEW_ACTIONS,
    TWO_IN_A_ROW,
    SHORT_PUZZLE,
    SHORT_ABSENCE,
    FIRST_LAUNCHES,
    TASK_RUNNING,
    AD_TOO_OLD,
}

sealed interface AdDecision {
    data object Allow : AdDecision
    data class Block(val reason: BlockReason) : AdDecision
}

/**
 * What the policy has to remember. Times come from a wall clock in milliseconds.
 * [actionsSinceInterstitial] and [actionsSinceFullScreen] count meaningful user actions:
 * opening a puzzle, placing a number, using a hint.
 */
data class AdHistory(
    val launches: Int = 0,
    /** True once any puzzle was ever solved. */
    val coreTaskDone: Boolean = false,
    val lastInterstitialAt: Long? = null,
    val actionsSinceInterstitial: Int = 0,
    val actionsSinceFullScreen: Int? = null,
) {
    fun launched() = copy(launches = launches + 1)

    fun acted() = copy(
        actionsSinceInterstitial = (actionsSinceInterstitial + 1).coerceAtMost(CAP),
        actionsSinceFullScreen = actionsSinceFullScreen?.let { (it + 1).coerceAtMost(CAP) },
    )

    fun solved() = copy(coreTaskDone = true)

    fun shown(format: FullScreenFormat, now: Long) = copy(
        lastInterstitialAt = if (format == FullScreenFormat.INTERSTITIAL) now else lastInterstitialAt,
        actionsSinceInterstitial = if (format == FullScreenFormat.INTERSTITIAL) 0 else actionsSinceInterstitial,
        actionsSinceFullScreen = 0,
    )

    private companion object {
        const val CAP = 1_000
    }
}

/** Facts about this one request. */
data class AdRequestContext(
    val moment: AdMoment,
    val now: Long,
    /** When the preloaded ad arrived. */
    val loadedAt: Long,
    /** Play time of the puzzle that was just finished. */
    val puzzleMillis: Long = 0,
    /** How long the app was in the background. */
    val awayMillis: Long = 0,
    val taskRunning: Boolean = false,
)

/** Every limit on full-screen ads, in one place. Pure logic, so each rule has a unit test. */
object AdPolicy {
    const val MIN_BETWEEN_INTERSTITIALS = 4 * 60_000L
    const val MIN_ACTIONS_BETWEEN_INTERSTITIALS = 2
    const val MIN_PUZZLE_TIME = 2 * 60_000L
    const val MIN_ABSENCE = 30 * 60_000L
    const val LAUNCHES_WITHOUT_APP_OPEN = 3
    const val MAX_APP_OPEN_AGE = 4 * 60 * 60_000L

    /** Interstitial and rewarded ads are only valid for an hour after loading. */
    const val MAX_AD_AGE = 60 * 60_000L

    fun decide(format: FullScreenFormat, history: AdHistory, request: AdRequestContext): AdDecision {
        val reason = when (format) {
            FullScreenFormat.INTERSTITIAL -> interstitial(history, request)
            FullScreenFormat.REWARDED -> rewarded(history, request)
            FullScreenFormat.APP_OPEN -> appOpen(history, request)
        }
        return if (reason == null) AdDecision.Allow else AdDecision.Block(reason)
    }

    /** Rules for every full-screen format. */
    private fun common(history: AdHistory): BlockReason? = when {
        history.launches <= 1 && !history.coreTaskDone -> BlockReason.FIRST_SESSION
        history.actionsSinceFullScreen == 0 -> BlockReason.TWO_IN_A_ROW
        else -> null
    }

    private fun interstitial(history: AdHistory, request: AdRequestContext): BlockReason? {
        if (request.moment != AdMoment.AFTER_RESULT) return BlockReason.WRONG_MOMENT
        if (request.taskRunning) return BlockReason.TASK_RUNNING
        common(history)?.let { return it }
        if (request.puzzleMillis < MIN_PUZZLE_TIME) return BlockReason.SHORT_PUZZLE
        val last = history.lastInterstitialAt
        if (last != null) {
            // A clock that was set back counts as too soon.
            if (request.now - last < MIN_BETWEEN_INTERSTITIALS) return BlockReason.TOO_SOON
            if (history.actionsSinceInterstitial < MIN_ACTIONS_BETWEEN_INTERSTITIALS) return BlockReason.TOO_FEW_ACTIONS
        }
        if (isOlderThan(request, MAX_AD_AGE)) return BlockReason.AD_TOO_OLD
        return null
    }

    private fun rewarded(history: AdHistory, request: AdRequestContext): BlockReason? {
        if (request.moment != AdMoment.HINT_REQUEST) return BlockReason.WRONG_MOMENT
        common(history)?.let { return it }
        if (isOlderThan(request, MAX_AD_AGE)) return BlockReason.AD_TOO_OLD
        return null
    }

    private fun appOpen(history: AdHistory, request: AdRequestContext): BlockReason? {
        if (request.moment != AdMoment.RETURN_TO_APP) return BlockReason.WRONG_MOMENT
        if (request.taskRunning) return BlockReason.TASK_RUNNING
        if (history.launches <= LAUNCHES_WITHOUT_APP_OPEN) return BlockReason.FIRST_LAUNCHES
        common(history)?.let { return it }
        if (request.awayMillis < MIN_ABSENCE) return BlockReason.SHORT_ABSENCE
        if (isOlderThan(request, MAX_APP_OPEN_AGE)) return BlockReason.AD_TOO_OLD
        return null
    }

    private fun isOlderThan(request: AdRequestContext, limit: Long): Boolean =
        request.now - request.loadedAt !in 0..limit
}
