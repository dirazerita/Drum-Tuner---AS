package com.jodmdia.drumtuner.tuner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.audio.MicProblem
import com.jodmdia.drumtuner.common.KeepScreenOn
import com.jodmdia.drumtuner.common.ListeningEffect
import com.jodmdia.drumtuner.common.LocalNoteDisplay
import com.jodmdia.drumtuner.common.MicrophonePanel
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.cents
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.drumName
import com.jodmdia.drumtuner.common.formatHz
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.label
import com.jodmdia.drumtuner.common.noteLabel
import com.jodmdia.drumtuner.core.ads.AdPlacement
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.ui.component.ConfidenceMeter
import com.jodmdia.drumtuner.core.ui.component.DrumView
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import com.jodmdia.drumtuner.core.ui.component.Strike
import com.jodmdia.drumtuner.engine.hit.HitReading
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.hit.StableReading
import com.jodmdia.drumtuner.engine.hit.confidenceLevel
import com.jodmdia.drumtuner.engine.kit.DriftState
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.drift
import com.jodmdia.drumtuner.engine.note.nearestNote
import com.jodmdia.drumtuner.core.ui.R as UiR

/** Everything the Tuner can do, so that previews and tests need no view model. */
data class TunerActions(
    val onGranted: (Boolean) -> Unit = {},
    val onPause: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onHold: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onDrum: (DrumType, Int) -> Unit = { _, _ -> },
    val onLeaveKit: () -> Unit = {},
    val onRange: (SearchRange?) -> Unit = {},
    val onVoice: (Boolean) -> Unit = {},
    val onStoreTuning: () -> Unit = {},
    val onStoreCheck: () -> Unit = {},
    val onExpand: (Boolean) -> Unit = {},
    val onSettings: () -> Unit = {},
)

@Composable
fun TunerRoute(expanded: Boolean, onExpand: (Boolean) -> Unit, onSettings: () -> Unit, viewModel: TunerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spoken by viewModel.spoken.collectAsStateWithLifecycle()
    ListeningEffect(viewModel::onVisible, viewModel::onGranted)
    KeepScreenOn(state.keepScreenOn && state.listening)
    BackHandler(expanded) { onExpand(false) }

    val reading = spoken
    if (reading != null) {
        val display = LocalNoteDisplay.current
        val note = noteLabel(reading.frequencyHz, display).replace("♯", stringResource(R.string.voice_sharp))
        val text = stringResource(R.string.voice_reading, note, formatHz(reading.frequencyHz, currentLocale()))
        LaunchedEffect(reading.id) { viewModel.say(text) }
    }

    TunerScreen(
        state,
        expanded,
        TunerActions(
            onGranted = viewModel::onGranted, onPause = viewModel::togglePause, onRetry = viewModel::retryMicrophone,
            onHold = viewModel::toggleHold, onClear = viewModel::clear, onDrum = viewModel::chooseDrum,
            onLeaveKit = viewModel::leaveKitDrum, onRange = viewModel::chooseRange, onVoice = viewModel::setVoice,
            onStoreTuning = viewModel::storeTuning, onStoreCheck = viewModel::storeCheck,
            onExpand = onExpand, onSettings = onSettings,
        ),
    )
}

@Composable
fun TunerScreen(state: TunerUiState, expanded: Boolean = false, actions: TunerActions = TunerActions()) {
    if (expanded) return LargeTuner(state, actions)
    var choosing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TunerTopBar(state, actions) { choosing = true }
        BoxWithConstraints(Modifier.weight(1f)) {
            val wide = maxWidth > maxHeight && maxWidth > 560.dp
            if (wide) {
                Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.spacedBy(28.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().padding(bottom = 8.dp), Alignment.Center) { TunerDrum(state) }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    ) { TunerDetails(state, actions) }
                }
            } else {
                // The drum takes what the details leave, within limits that keep it large and round.
                val drumHeight = (maxHeight - if (state.granted) 266.dp else 340.dp).coerceIn(200.dp, 520.dp)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 12.dp),
                    Arrangement.spacedBy(14.dp),
                    Alignment.CenterHorizontally,
                ) {
                    TunerDrum(state, Modifier.heightIn(max = drumHeight))
                    Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(14.dp)) { TunerDetails(state, actions) }
                }
            }
        }
        LocalAds.current.Banner(AdPlacement.TUNER, Modifier)
    }
    if (choosing) {
        DrumSheet(
            type = state.drumType, diameter = state.diameter.toInt(), range = state.range, customRange = state.customRange,
            onDrum = actions.onDrum, onRange = actions.onRange, onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun TunerTopBar(state: TunerUiState, actions: TunerActions, onChoose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        val name = drumName(state.drumType, state.diameter)
        Box(Modifier.weight(1f)) { SecondaryButton(name, onChoose, icon = UiR.drawable.ic_drum) }
        StageIconButton(UiR.drawable.ic_expand, stringResource(R.string.large_display), { actions.onExpand(true) })
        StageIconButton(UiR.drawable.ic_settings, stringResource(R.string.settings), actions.onSettings)
    }
}

@Composable
private fun TunerDrum(state: TunerUiState, modifier: Modifier = Modifier) {
    val display = LocalNoteDisplay.current
    val reading = state.reading
    val position = reading?.let { nearestNote(it.frequencyHz, display.a4) }
    val summary = if (reading == null || position == null) stringResource(hintFor(state)) else {
        stringResource(
            R.string.tuner_reading_description, hz(reading.frequencyHz), noteLabel(position.note, display),
            cents(position.cents), stringResource(reading.level.label),
        )
    }
    DrumView(
        modifier.clearAndSetSemantics {
            contentDescription = summary
            liveRegion = LiveRegionMode.Polite
        },
        strike = state.strike,
        needle = position?.let { (it.cents / 50).toFloat() },
        showGauge = true,
        glow = if (state.listening) 0.7f + 0.3f * state.level else 0.35f,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            if (reading == null || position == null) {
                Text(
                    stringResource(hintFor(state)),
                    Modifier.padding(side * 0.08f),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    StageNumeral(noteLabel(position.note, display), side * 0.17f, color = MaterialTheme.colorScheme.primary)
                    StageNumeral(formatHz(reading.frequencyHz, currentLocale()), side * 0.38f)
                    StageNumeral(
                        stringResource(R.string.unit_hz) + "   " + cents(position.cents),
                        side * 0.095f,
                        Modifier.padding(top = side * 0.02f),
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun hintFor(state: TunerUiState): Int = when {
    !state.granted -> R.string.tuner_needs_mic
    state.paused -> R.string.tuner_paused
    else -> R.string.tuner_hint
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.TunerDetails(state: TunerUiState, actions: TunerActions) {
    if (!state.granted) {
        MicrophonePanel(actions.onGranted)
    } else {
        StatusLine(state.rejection, state.problem, state.reading, state.held, actions.onRetry)
        LastHits(state.history)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                stringResource(if (state.held) R.string.release else R.string.hold),
                actions.onHold, icon = UiR.drawable.ic_hold, enabled = state.reading != null,
            )
            SecondaryButton(stringResource(R.string.clear), actions.onClear, icon = UiR.drawable.ic_repeat, enabled = state.history.isNotEmpty())
            SecondaryButton(
                stringResource(if (state.paused) R.string.resume_mic else R.string.pause_mic),
                actions.onPause, icon = if (state.paused) UiR.drawable.ic_mic else UiR.drawable.ic_mic_off,
            )
        }
    }
    state.drum?.let { KitDrumPanel(it, state, actions) }
}

/** One line that always says what is going on: a reason, a problem or how sure the reading is. */
@Composable
internal fun StatusLine(rejection: RejectReason?, problem: MicProblem?, reading: StableReading?, held: Boolean, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics { liveRegion = LiveRegionMode.Polite }, Alignment.CenterStart) {
        when {
            problem != null -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(
                    stringResource(if (problem == MicProblem.SILENT) R.string.mic_silent else R.string.mic_unavailable),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                )
                if (problem == MicProblem.UNAVAILABLE) SecondaryButton(stringResource(R.string.try_again), onRetry)
            }
            rejection != null -> Text(stringResource(rejection.message), style = MaterialTheme.typography.bodyLarge)
            reading != null -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ConfidenceMeter(reading.level.ordinal + 1, stringResource(reading.level.label))
                if (held) Text(stringResource(R.string.holding_best), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            else -> Text(stringResource(R.string.tuner_tip), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal val RejectReason.message: Int
    get() = when (this) {
        RejectReason.TOO_QUIET -> R.string.reject_quiet
        RejectReason.CLIPPED -> R.string.reject_clipped
        RejectReason.OVERLAPPING -> R.string.reject_overlapping
        RejectReason.TOO_SHORT -> R.string.reject_short
        RejectReason.UNCLEAR -> R.string.reject_unclear
        RejectReason.OUT_OF_RANGE -> R.string.reject_range
    }

@Composable
private fun LastHits(history: List<HitReading>) {
    val locale = currentLocale()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.last_hits), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
            for (slot in 0 until 5) {
                val hit = history.getOrNull(slot)
                val newest = hit != null && slot == history.lastIndex
                Surface(
                    Modifier.weight(1f).heightIn(min = 44.dp),
                    shape = MaterialTheme.shapes.small,
                    color = if (newest) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (newest) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                ) {
                    val text = hit?.let { formatHz(it.frequencyHz, locale) } ?: "·"
                    val spoken = hit?.let { hz(it.frequencyHz) + ", " + stringResource(confidenceLevel(it.confidence).label) }
                    Box(Modifier.clearAndSetSemantics { if (spoken != null) contentDescription = spoken }, Alignment.Center) {
                        StageNumeral(text, 21.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun KitDrumPanel(drum: Drum, state: TunerUiState, actions: TunerActions) {
    val reference = drum.referenceHz
    val now = state.reading?.frequencyHz
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.kit_drum_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            StageIconButton(UiR.drawable.ic_close, stringResource(R.string.leave_kit_drum), actions.onLeaveKit)
        }
        if (reference != null) {
            Text(stringResource(if (drum.savedHz != null) R.string.saved_pitch else R.string.planned_pitch, hz(reference)), style = MaterialTheme.typography.bodyLarge)
            if (now != null) {
                val difference = drift(reference, now)
                val message = when (difference.state) {
                    DriftState.STEADY -> stringResource(R.string.drift_steady)
                    DriftState.LOWER -> stringResource(R.string.drift_lower, cents(difference.cents))
                    DriftState.HIGHER -> stringResource(R.string.drift_higher, cents(difference.cents))
                }
                Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Text(stringResource(R.string.no_saved_pitch), style = MaterialTheme.typography.bodyLarge)
        }
        when (state.stored) {
            TunerUiState.Stored.TUNING -> Text(stringResource(R.string.tuning_stored), style = MaterialTheme.typography.bodyMedium)
            TunerUiState.Stored.CHECK -> Text(stringResource(R.string.check_stored), style = MaterialTheme.typography.bodyMedium)
            null -> {
                if (reference != null) SecondaryButton(stringResource(R.string.store_check), actions.onStoreCheck, Modifier.fillMaxWidth(), UiR.drawable.ic_check, now != null)
                PrimaryButton(stringResource(R.string.store_tuning), actions.onStoreTuning, Modifier.fillMaxWidth(), UiR.drawable.ic_save, now != null)
            }
        }
    }
}

/** Only the drum and what it says, for reading from a distance with both hands busy. */
@Composable
private fun LargeTuner(state: TunerUiState, actions: TunerActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val side: @Composable () -> Unit = {
            Column(Modifier.padding(20.dp).widthIn(max = 420.dp), Arrangement.spacedBy(12.dp)) {
                StatusLine(state.rejection, state.problem, state.reading, state.held, actions.onRetry)
                HandsFreeBar(state.voice, actions.onVoice) { actions.onExpand(false) }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.4f).fillMaxHeight().padding(12.dp), Alignment.Center) { TunerDrum(state) }
                Box(Modifier.weight(1f)) { side() }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp), Alignment.Center) { TunerDrum(state) }
                side()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HandsFreeBar(voice: Boolean, onVoice: (Boolean) -> Unit, onClose: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(stringResource(if (voice) R.string.voice_off else R.string.voice_on), { onVoice(!voice) }, icon = UiR.drawable.ic_voice)
        SecondaryButton(stringResource(R.string.close_large_display), onClose, icon = UiR.drawable.ic_collapse)
    }
}

internal val previewTuner = TunerUiState(
    listening = true,
    reading = StableReading(147.3, 0.86, 4),
    history = listOf(146.9, 147.4, 147.3, 151.2, 147.3).map { HitReading(it, 0.8, 30.0) },
    strike = Strike(0, 0f),
    level = 0.4f,
)

@Preview
@Composable
private fun TunerPreview() = PreviewFrame { TunerScreen(previewTuner) }

@Preview
@Composable
private fun TunerEmptyPreview() = PreviewFrame(dark = false) { TunerScreen(TunerUiState(listening = true, rejection = RejectReason.OVERLAPPING)) }

@Preview(widthDp = 820, heightDp = 400)
@Composable
private fun TunerLargePreview() = PreviewFrame { TunerScreen(previewTuner, expanded = true) }
