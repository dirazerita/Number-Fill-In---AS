package com.jodmdia.numberfillin

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jodmdia.numberfillin.calendar.CalendarSamples
import com.jodmdia.numberfillin.calendar.CalendarScreen
import com.jodmdia.numberfillin.data.Settings
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.engine.Technique
import com.jodmdia.numberfillin.home.HomeActions
import com.jodmdia.numberfillin.home.HomeSamples
import com.jodmdia.numberfillin.home.HomeScreen
import com.jodmdia.numberfillin.howto.HowToScreen
import com.jodmdia.numberfillin.library.LibrarySamples
import com.jodmdia.numberfillin.library.LibraryScreen
import com.jodmdia.numberfillin.play.HintPanel
import com.jodmdia.numberfillin.play.PlayActions
import com.jodmdia.numberfillin.play.PlaySamples
import com.jodmdia.numberfillin.play.PlayScreen
import com.jodmdia.numberfillin.play.PlayState
import com.jodmdia.numberfillin.result.ResultScreen
import com.jodmdia.numberfillin.settings.SettingsScreen
import com.jodmdia.numberfillin.stats.StatisticsSamples
import com.jodmdia.numberfillin.stats.StatisticsScreen

/** Every screen with sample state, by name. */
object Screens {
    /** Takes the room of a real banner. */
    private val bannerSpace: @Composable (Modifier) -> Unit = { Box(it.fillMaxWidth().padding(top = 16.dp).height(60.dp)) }

    @Composable
    fun Play(state: PlayState, settings: Settings = Settings()) =
        PlayScreen(state, settings, PlayActions.None, {}, {}, {}, {}, touchExploration = false, banner = bannerSpace)

    private fun hint(technique: Technique, evidence: List<Int>): PlayState {
        val state = PlaySamples.middle()
        val slot = state.slot!!
        return state.copy(panel = HintPanel.Explain(Hint.Next(technique, slot.index, state.puzzle.numberInSlot[slot.index], evidence)), hintsLeft = 2)
    }

    val all: Map<String, @Composable () -> Unit> = linkedMapOf(
        "home" to { HomeScreen(HomeSamples.state(), HomeActions.None) },
        "library" to { LibraryScreen(LibrarySamples.state(), {}, {}, {}, {}, {}, {}, {}) },
        "play" to { Play(PlaySamples.middle()) },
        "play_keypad" to { Play(PlaySamples.middle().copy(keypad = true)) },
        "play_hint_length" to { Play(hint(Technique.ONLY_ONE_OF_LENGTH, emptyList())) },
        "play_hint_digit" to { Play(hint(Technique.DIGIT_MATCH, listOf(1))) },
        "play_hint_pattern" to { Play(hint(Technique.DIGIT_MATCH, listOf(0, 1))) },
        "play_hint_place" to { Play(hint(Technique.ONLY_ONE_PLACE, listOf(0))) },
        "play_hint_elimination" to { Play(hint(Technique.ELIMINATION, emptyList())) },
        "play_hint_look_ahead" to { Play(hint(Technique.LOOK_AHEAD, emptyList())) },
        "play_hint_mistake" to { Play(PlaySamples.middle().copy(panel = HintPanel.Explain(Hint.Mistake(setOf(0))), mistakes = setOf(0))) },
        "play_offer" to { Play(PlaySamples.offer()) },
        "result" to {
            ResultScreen(PuzzleId.Pack(13, Level.HARD, 12), ResultRoute("13-H-12", 701_000, 701_000, true, 1), 4, {}, {}, {})
        },
        "calendar" to { CalendarScreen(CalendarSamples.state(), {}, {}, {}) },
        "statistics" to { StatisticsScreen(StatisticsSamples.some, {}) },
        "settings" to { SettingsScreen(Settings(), {}, { _, _ -> }, {}, {}, onPrivacyOptions = {}, onPrivacyPolicy = {}) },
        "how_to" to { HowToScreen({}, {}) },
    )
}
