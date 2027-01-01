package com.jodmdia.drumtuner.tuner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.label
import com.jodmdia.drumtuner.common.rememberSheetState
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.SectionTitle
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.Strike
import com.jodmdia.drumtuner.engine.kit.defaultRange
import com.jodmdia.drumtuner.engine.kit.diameterChoices

private const val SLIDER_LOW = 30f
private const val SLIDER_HIGH = 700f
private const val MIN_WIDTH = 30f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DrumSheet(
    type: DrumType,
    diameter: Int,
    range: SearchRange,
    customRange: Boolean,
    onDrum: (DrumType, Int) -> Unit,
    onRange: (SearchRange?) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss, sheetState = rememberSheetState()) {
        DrumSheetContent(type, diameter, range, customRange, onDrum, onRange, onDismiss)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrumSheetContent(
    type: DrumType,
    diameter: Int,
    range: SearchRange,
    customRange: Boolean,
    onDrum: (DrumType, Int) -> Unit,
    onRange: (SearchRange?) -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
        Arrangement.spacedBy(14.dp),
    ) {
        SectionTitle(stringResource(R.string.choose_drum))
        ChoiceRow(DrumType.entries, type, { next -> onDrum(next, nearestSize(next, diameter)) }) { stringResource(it.label) }
        Text(stringResource(R.string.diameter), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(diameterChoices(type), diameter, { onDrum(type, it) }) { stringResource(R.string.inches, it) }
        SectionTitle(stringResource(R.string.search_range))
        Text(stringResource(R.string.search_range_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var values by remember(range) { mutableStateOf(range.lowHz.toFloat()..range.highHz.toFloat()) }
        Text(stringResource(R.string.range_from_to, hz(values.start.toDouble()), hz(values.endInclusive.toDouble())), style = MaterialTheme.typography.titleMedium)
        val sliderLabel = stringResource(R.string.search_range)
        RangeSlider(
            value = values,
            onValueChange = { if (it.endInclusive - it.start >= MIN_WIDTH) values = it },
            onValueChangeFinished = { onRange(SearchRange(values.start.toDouble(), values.endInclusive.toDouble())) },
            valueRange = SLIDER_LOW..SLIDER_HIGH,
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = sliderLabel }.heightIn(min = 48.dp),
        )
        if (customRange) SecondaryButton(stringResource(R.string.automatic_range), { onRange(null) })
        PrimaryButton(stringResource(R.string.done), onDone, Modifier.fillMaxWidth())
    }
}

private fun nearestSize(type: DrumType, diameter: Int): Int = when (type) {
    DrumType.KICK -> 22
    DrumType.SNARE -> 14
    else -> diameterChoices(type).minBy { kotlin.math.abs(it - diameter) }
}

@Preview(heightDp = 800)
@Composable
private fun DrumSheetPreview() = PreviewFrame {
    DrumSheetContent(DrumType.RACK_TOM, 12, defaultRange(DrumType.RACK_TOM, 12.0, Strike.CENTER), true, { _, _ -> }, {}, {})
}
