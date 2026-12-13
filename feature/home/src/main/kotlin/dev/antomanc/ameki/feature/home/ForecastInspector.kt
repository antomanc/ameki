package dev.antomanc.ameki.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Position zero restores the overview. Navigate actual readings, not gaps in a partial forecast. */
internal fun Modifier.forecastInspector(
    title: String,
    description: String,
    indices: List<Int>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
): Modifier = semantics {
    contentDescription = title
    stateDescription = description
    if (indices.isNotEmpty()) {
        val cursor = if (selected == null) 0 else indices.indexOf(selected) + 1
        progressBarRangeInfo = ProgressBarRangeInfo(cursor.toFloat(), 0f..indices.size.toFloat(), indices.size - 1)
        setProgress { requested ->
            val to = requested.roundToInt().coerceIn(0, indices.size)
            if (to == cursor) false else {
                onSelect(indices.getOrNull(to - 1))
                true
            }
        }
    }
}

/** Fixed space for the gesture hint and its inverse. Avoid moving the graph under the finger. */
@Composable
internal fun InspectHint(selected: Boolean, enabled: Boolean, clear: () -> Unit) {
    Box(Modifier.widthIn(max = 112.dp).heightIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
        if (selected) {
            TextButton(onClick = clear) { Text(stringResource(R.string.close)) }
        } else if (enabled) {
            Text(
                stringResource(R.string.chart_scrub_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

/** Take up changes in the instrument, never interpolate the text of a real observation. */
@Composable
internal fun instrumentReading(value: Float): State<Float> =
    animateFloatAsState(value, tween(320), label = "instrument-reading")
