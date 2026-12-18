package io.github.mohnstollen.timer.ui

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

/**
 * Scrollrad zur Zahlenauswahl. Rastet auf die mittlere Zeile ein, [loop] = endlos drehbar
 * (z. B. Minuten 59 → 0). [onSelected] wird bei jedem Wechsel der mittleren Zahl aufgerufen.
 */
@Composable
fun WheelPicker(
    range: IntRange,
    selected: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    loop: Boolean = false,
    itemHeight: Dp = 48.dp,
    visibleItems: Int = 5,
    format: (Int) -> String = { "%02d".format(it) },
) {
    val values = remember(range) { range.toList() }
    val size = values.size
    // Für die Endlos-Variante viele Wiederholungen; man startet in der Mitte.
    val count = if (loop) size * LOOP_REPEATS else size
    val startIndex = remember {
        val idx = values.indexOf(selected).coerceAtLeast(0)
        if (loop) size * (LOOP_REPEATS / 2) + idx else idx
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val fling = rememberSnapFlingBehavior(state, SnapPosition.Center)
    val haptics = LocalHapticFeedback.current
    val currentOnSelected by rememberUpdatedState(onSelected)

    val centerIndex by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: startIndex
        }
    }
    LaunchedEffect(state) {
        var first = true
        snapshotFlow { centerIndex }.distinctUntilChanged().collect { i ->
            if (!first) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            first = false
            currentOnSelected(values[i % size])
        }
    }

    val pad = itemHeight * (visibleItems / 2)
    Box(modifier.height(itemHeight * visibleItems), contentAlignment = Alignment.Center) {
        // Markierung der ausgewählten Zeile
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(itemHeight),
        ) {}
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = pad),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(count) { i ->
                val dist = abs(i - centerIndex)
                Box(Modifier.height(itemHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        format(values[i % size]),
                        style = if (dist == 0) MaterialTheme.typography.headlineMedium
                        else MaterialTheme.typography.titleLarge,
                        color = if (dist == 0) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alpha(
                            when (dist) {
                                0 -> 1f
                                1 -> 0.6f
                                else -> 0.3f
                            },
                        ),
                    )
                }
            }
        }
    }
}

private const val LOOP_REPEATS = 1000

/** Zwei Scrollräder für Stunden (0–[maxHours]) und Minuten (0–59, endlos). */
@Composable
fun DurationWheels(
    hours: Int,
    minutes: Int,
    onChange: (hours: Int, minutes: Int) -> Unit,
    modifier: Modifier = Modifier,
    maxHours: Int = 23,
) {
    val h by rememberUpdatedState(hours)
    val m by rememberUpdatedState(minutes)
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.hours), style = MaterialTheme.typography.labelLarge)
            WheelPicker(
                0..maxHours, hours, { onChange(it, m) },
                format = { it.toString() },
                modifier = Modifier.width(88.dp).padding(top = 4.dp).testTag("wheel_hours"),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.minutes), style = MaterialTheme.typography.labelLarge)
            WheelPicker(
                0..59, minutes, { onChange(h, it) },
                loop = true,
                modifier = Modifier.width(88.dp).padding(top = 4.dp).testTag("wheel_minutes"),
            )
        }
    }
}
