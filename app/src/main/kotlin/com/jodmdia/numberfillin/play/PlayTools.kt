package com.jodmdia.numberfillin.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.NumberList
import com.jodmdia.numberfillin.engine.Technique
import com.jodmdia.numberfillin.ui.InkButton
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageIcons
import com.jodmdia.numberfillin.ui.PaperButton

private class ToolSpec(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val on: Boolean = false,
    val enabled: Boolean = true,
    val description: String = label,
)

/** Row of tools between the grid and the list. */
@Composable
fun ToolRow(state: PlayState, actions: PlayActions, leftHanded: Boolean, modifier: Modifier = Modifier) {
    val open = !state.solved
    val tools = listOf(
        ToolSpec(PageIcons.Undo, stringResource(R.string.undo), actions::undo, enabled = state.session.canUndo && open),
        ToolSpec(PageIcons.Redo, stringResource(R.string.redo), actions::redo, enabled = state.session.canRedo && open),
        ToolSpec(
            PageIcons.Pencil, stringResource(R.string.pencil), actions::togglePencil, on = state.pencil,
            description = stringResource(if (state.pencil) R.string.pencil_on else R.string.pencil_off),
        ),
        ToolSpec(PageIcons.Erase, stringResource(R.string.erase), actions::erase, enabled = state.cursor != null && open),
        ToolSpec(PageIcons.Hint, stringResource(R.string.hint), actions::askHint, enabled = open),
        ToolSpec(
            PageIcons.Keypad, stringResource(R.string.keypad), actions::toggleKeypad, on = state.keypad, enabled = open,
            description = stringResource(if (state.keypad) R.string.number_list else R.string.keypad),
        ),
    )
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.labelSmall
    BoxWithConstraints(modifier.fillMaxWidth().testTag("tools")) {
        // The largest label size at which every label fits. With a large system font the icons stand alone.
        val room = constraints.maxWidth / tools.size - with(LocalDensity.current) { 4.dp.roundToPx() }
        val labelStyle = LABEL_SIZES.map { base.copy(fontSize = it.sp, lineHeight = (it + 3).sp) }.firstOrNull { style ->
            tools.all { measurer.measure(it.label, style, softWrap = false).size.width <= room }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            (if (leftHanded) tools.asReversed() else tools).forEach { Tool(it, labelStyle, Modifier.weight(1f)) }
        }
    }
}

private val LABEL_SIZES = listOf(14, 13, 12, 11)

@Composable
private fun Tool(tool: ToolSpec, labelStyle: TextStyle?, modifier: Modifier) {
    Column(
        modifier
            .heightIn(min = 52.dp)
            .then(if (tool.on) Modifier.background(Page.colors.selection).border(1.5.dp, Page.colors.ink) else Modifier)
            .clickable(enabled = tool.enabled, onClick = tool.onClick)
            .clearAndSetSemantics {
                contentDescription = tool.description
                role = Role.Button
                if (tool.enabled) onClick { tool.onClick(); true } else disabled()
            }
            .alpha(if (tool.enabled) 1f else 0.38f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tool.icon, contentDescription = null, Modifier.size(26.dp))
        if (labelStyle != null) Text(tool.label, style = labelStyle, maxLines = 1, softWrap = false)
    }
}

/** Digits for writing cell by cell. */
@Composable
fun Keypad(onDigit: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("keypad"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in listOf(1..5, 6..10)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in row) {
                    val digit = value % 10
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .background(Page.colors.sheet)
                            .border(1.5.dp, Page.colors.ink)
                            .clickable(role = Role.Button) { onDigit(digit) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(digit.toString(), fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Explains the next step before it gives anything away, or offers more hints. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HintPanelView(state: PlayState, panel: HintPanel, actions: PlayActions, onWatchAd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Page.colors.sheet)
            .border(1.5.dp, Page.colors.ink)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 14.dp)
            .testTag("hint_panel")
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.hint), style = MaterialTheme.typography.titleLarge)
            if (panel is HintPanel.Explain && panel.hint is Hint.Next) {
                Text(stringResource(R.string.hints_left, state.hintsLeft), style = MaterialTheme.typography.bodyMedium, color = Page.colors.softInk)
            }
        }
        HorizontalDivider(color = Page.colors.rule)
        when (panel) {
            is HintPanel.Explain -> {
                Text(explain(state, panel.hint), style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (panel.hint is Hint.Next) {
                        InkButton(stringResource(R.string.hint_place), actions::placeHint)
                        PaperButton(stringResource(R.string.hint_try_myself), actions::closePanel)
                    } else {
                        InkButton(stringResource(R.string.close), actions::closePanel)
                    }
                }
            }
            is HintPanel.Offer -> {
                Text(stringResource(R.string.hint_none_left), style = MaterialTheme.typography.bodyLarge)
                panel.message?.let {
                    Text(
                        stringResource(if (it == OfferMessage.NO_AD) R.string.no_ad_now else R.string.ad_closed_early),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkButton(stringResource(R.string.watch_ad), onWatchAd, enabled = !panel.waiting)
                    PaperButton(stringResource(R.string.close), actions::closePanel)
                }
            }
        }
    }
}

@Composable
private fun explain(state: PlayState, hint: Hint): String {
    if (hint !is Hint.Next) return stringResource(R.string.hint_mistake)
    val length = state.puzzle.pattern.slots[hint.slot].length
    return when (hint.technique) {
        Technique.ONLY_ONE_OF_LENGTH -> stringResource(R.string.hint_only_one_of_length, length)
        Technique.ONLY_ONE_PLACE -> stringResource(R.string.hint_only_place, length)
        Technique.DIGIT_MATCH -> {
            val position = hint.evidence.singleOrNull()
            if (position != null) {
                val digit = NumberList.digitOf(hint.number, length, position)
                stringResource(R.string.hint_one_digit, digit, stringArrayResource(R.array.ordinals)[position])
            } else {
                // Non-breaking spaces keep the pattern on one line.
                val pattern = (0 until length).joinToString("\u00A0") {
                    if (it in hint.evidence) NumberList.digitOf(hint.number, length, it).toString() else "_"
                }
                stringResource(R.string.hint_pattern, pattern)
            }
        }
        Technique.ELIMINATION -> stringResource(R.string.hint_elimination)
        Technique.LOOK_AHEAD -> stringResource(R.string.hint_look_ahead)
    }
}

@Composable
fun noteText(note: Note): String = when (note) {
    Note.GridIsRight -> stringResource(R.string.check_good)
    is Note.GridIsWrong -> stringResource(R.string.check_bad, note.digits)
    Note.NothingToCheck -> stringResource(R.string.check_empty)
    is Note.DoesNotFit -> stringResource(R.string.number_does_not_fit, note.number.toString())
    is Note.WrongLength -> stringResource(R.string.number_wrong_length, note.number.toString(), note.length)
    Note.AlreadySolved -> stringResource(R.string.already_solved)
    Note.HintsAdded -> stringResource(R.string.hints_added)
}

/** Centre text for a list header or an empty page. */
@Composable
fun QuietText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = Page.colors.softInk, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start)
}
