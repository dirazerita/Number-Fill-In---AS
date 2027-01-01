package com.jodmdia.numberfillin.play

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.ui.Page

/** A number that is being dragged from the list to the grid. Positions are in the play screen. */
@Stable
class NumberDrag {
    var number by mutableStateOf<Int?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set

    fun start(number: Int, at: Offset) {
        this.number = number
        position = at
    }

    fun move(by: Offset) {
        position += by
    }

    fun end(): Pair<Int, Offset>? = number?.let { it to position }.also { number = null }
}

/** All numbers, grouped by length like in a puzzle book. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NumberListPane(
    state: PlayState,
    largePrint: Boolean,
    onNumber: (Int) -> Unit,
    modifier: Modifier = Modifier,
    drag: NumberDrag? = null,
    screen: () -> LayoutCoordinates? = { null },
    onDropped: (Int, Offset) -> Unit = { _, _ -> },
) {
    val numbers = state.puzzle.numbers
    val matching = state.matchingNumbers
    val listState = rememberLazyListState()
    // Bring the right group into view when a slot is selected.
    val length = state.slot?.length
    LaunchedEffect(length) {
        val group = numbers.lengths.indexOf(length)
        if (group >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == group }) listState.animateScrollToItem(group)
    }
    LazyColumn(modifier.testTag("number_list"), listState) {
        items(numbers.lengths, key = { it }) { groupLength ->
            val group = numbers.byLength[groupLength]
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp).semantics(mergeDescendants = true) { heading() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.group_digits, groupLength),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.group_left, group.count { !state.board.isUsed(it) }),
                        style = MaterialTheme.typography.bodySmall,
                        color = Page.colors.softInk,
                    )
                }
                HorizontalDivider(color = Page.colors.rule)
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (number in group) {
                        NumberChip(
                            number = number,
                            used = state.board.isUsed(number),
                            pencilled = state.board.isPencilled(number),
                            selected = state.selectedNumber == number,
                            matching = number in matching,
                            largePrint = largePrint,
                            onClick = { onNumber(number) },
                            modifier = if (drag == null || state.board.isUsed(number)) Modifier else Modifier.dragSource(number, drag, screen, onDropped),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.dragSource(
    number: Int,
    drag: NumberDrag,
    screen: () -> LayoutCoordinates?,
    onDropped: (Int, Offset) -> Unit,
): Modifier {
    var chip by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dropped by rememberUpdatedState(onDropped)
    return onGloballyPositioned { chip = it }.pointerInput(number) {
        detectDragGesturesAfterLongPress(
            onDragStart = { touch ->
                val from = chip
                val to = screen()
                if (from != null && to != null) drag.start(number, to.localPositionOf(from, touch))
            },
            onDrag = { change, amount ->
                change.consume()
                drag.move(amount)
            },
            onDragEnd = { drag.end()?.let { (value, at) -> dropped(value, at) } },
            onDragCancel = { drag.end() },
        )
    }
}

@Composable
private fun NumberChip(
    number: Int,
    used: Boolean,
    pencilled: Boolean,
    selected: Boolean,
    matching: Boolean,
    largePrint: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Page.colors
    val text = number.toString()
    val spoken = text.toList().joinToString(" ")
    val description = when {
        pencilled -> stringResource(R.string.number_pencilled, spoken)
        used -> stringResource(R.string.number_used, spoken)
        matching -> stringResource(R.string.number_possible, spoken)
        else -> spoken
    }
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .then(
                when {
                    selected -> Modifier.background(colors.selection).border(BorderStroke(2.5.dp, colors.ink))
                    matching -> Modifier.background(colors.match).border(BorderStroke(1.5.dp, colors.ink))
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                this.selected = selected
                onClick { onClick(); true }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = if (largePrint) 27.sp else 21.sp,
            lineHeight = if (largePrint) 34.sp else 28.sp,
            fontWeight = if (used) FontWeight.Normal else if (largePrint) FontWeight.Bold else FontWeight.SemiBold,
            color = if (used) colors.softInk else colors.ink,
            textDecoration = if (pencilled) TextDecoration.Underline else if (used) TextDecoration.LineThrough else null,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The number under the finger while it is dragged. */
@Composable
fun DraggedNumber(number: Int, modifier: Modifier = Modifier) {
    Text(
        number.toString(),
        modifier
            .background(Page.colors.selection)
            .border(2.dp, Page.colors.ink)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        color = Page.colors.ink,
    )
}
