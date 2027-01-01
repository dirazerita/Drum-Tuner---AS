package com.jodmdia.drumtuner.metronome

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.audio.AudioSinkFactory
import com.jodmdia.drumtuner.audio.MetronomePlayer
import com.jodmdia.drumtuner.common.KeepScreenOn
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.ScreenHeader
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.DrumView
import com.jodmdia.drumtuner.core.ui.component.LugLight
import com.jodmdia.drumtuner.core.ui.component.LugMark
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import com.jodmdia.drumtuner.core.ui.component.Strike
import com.jodmdia.drumtuner.core.ui.component.SwitchRow
import com.jodmdia.drumtuner.engine.metronome.BPM_RANGE
import com.jodmdia.drumtuner.engine.metronome.MetronomeSettings
import com.jodmdia.drumtuner.engine.metronome.TapTempo
import com.jodmdia.drumtuner.engine.metronome.Tick
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.jodmdia.drumtuner.core.ui.R as UiR

data class MetronomeUiState(val settings: MetronomeSettings = MetronomeSettings(), val playing: Boolean = false, val tick: Tick? = null)

@HiltViewModel
class MetronomeViewModel @Inject constructor(private val store: SettingsRepository, sinks: AudioSinkFactory) : ViewModel() {
    private val player = MetronomePlayer(sinks)
    private val taps = TapTempo()
    private val mutable = MutableStateFlow(MetronomeUiState())
    val state: StateFlow<MetronomeUiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = store.settings.first().metronome()
            player.update(saved)
            mutable.update { it.copy(settings = saved) }
            player.tick.collect { tick -> mutable.update { it.copy(tick = tick) } }
        }
    }

    private fun AppSettings.metronome() = MetronomeSettings(bpm.coerceIn(BPM_RANGE), beatsPerBar.coerceIn(1, 12), subdivision.coerceIn(1, 4), accentFirst)

    fun toggle() = if (mutable.value.playing) stop() else {
        player.start()
        mutable.update { it.copy(playing = true) }
    }

    fun stop() {
        if (!mutable.value.playing) return
        player.stop()
        mutable.update { it.copy(playing = false, tick = null) }
    }

    fun change(next: MetronomeSettings) {
        player.update(next)
        mutable.update { it.copy(settings = next) }
        viewModelScope.launch {
            store.update { it.copy(bpm = next.bpm, beatsPerBar = next.beatsPerBar, subdivision = next.subdivision, accentFirst = next.accentFirst) }
        }
    }

    fun tap() {
        val bpm = taps.tap(SystemClock.elapsedRealtime()) ?: return
        change(mutable.value.settings.copy(bpm = bpm))
    }

    override fun onCleared() = player.stop()
}

data class MetronomeActions(val onToggle: () -> Unit = {}, val onChange: (MetronomeSettings) -> Unit = {}, val onTap: () -> Unit = {})

@Composable
fun MetronomeRoute(viewModel: MetronomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The click belongs to this screen: it stops when the screen goes away.
    LifecycleStartEffect(Unit) { onStopOrDispose { viewModel.stop() } }
    KeepScreenOn(state.playing)
    MetronomeScreen(state, MetronomeActions(viewModel::toggle, viewModel::change, viewModel::tap))
}

@Composable
fun MetronomeScreen(state: MetronomeUiState, actions: MetronomeActions = MetronomeActions()) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.metronome_title))
        BoxWithConstraints(Modifier.weight(1f)) {
            if (maxWidth > maxHeight && maxWidth > 560.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.spacedBy(28.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp), Alignment.Center) { BeatDrum(state) }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    ) { MetronomeControls(state, actions) }
                }
            } else {
                val drumHeight = (maxHeight - 260.dp).coerceIn(220.dp, 480.dp)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally,
                ) {
                    BeatDrum(state, Modifier.heightIn(max = drumHeight))
                    Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(14.dp)) { MetronomeControls(state, actions) }
                }
            }
        }
    }
}

/** The beats of the bar are the lugs of the drum. */
@Composable
private fun BeatDrum(state: MetronomeUiState, modifier: Modifier = Modifier) {
    val beats = state.settings.beatsPerBar
    val tick = state.tick
    val onBeat = tick != null && tick.subdivision == 0
    val strikeId = tick?.takeIf { onBeat }?.let { it.frame + 1 }
    val lastStrike = remember { longArrayOf(0) }
    if (strikeId != null) lastStrike[0] = strikeId
    val label = stringResource(R.string.bpm_value, state.settings.bpm)
    DrumView(
        modifier.clearAndSetSemantics { contentDescription = label },
        lugs = List(beats) { LugMark(if (it == tick?.beat) LugLight.LIT else LugLight.OFF) },
        strike = Strike(lastStrike[0], if (tick?.beat == 0 && state.settings.accentFirst) 1f else 0.55f),
        numbered = true,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StageNumeral(state.settings.bpm.toString(), side * 0.52f)
                StageNumeral(stringResource(R.string.bpm), side * 0.13f, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ColumnScope.MetronomeControls(state: MetronomeUiState, actions: MetronomeActions) {
    val settings = state.settings
    fun tempo(bpm: Int) = actions.onChange(settings.copy(bpm = bpm.coerceIn(BPM_RANGE)))
    PrimaryButton(
        stringResource(if (state.playing) R.string.stop else R.string.start), actions.onToggle, Modifier.fillMaxWidth(),
        if (state.playing) UiR.drawable.ic_stop else UiR.drawable.ic_play,
    )
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        StageIconButton(UiR.drawable.ic_minus, stringResource(R.string.slower), { tempo(settings.bpm - 1) })
        val label = stringResource(R.string.tempo)
        Slider(
            settings.bpm.toFloat(), { tempo(it.roundToInt()) }, Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = label }.heightIn(min = 48.dp),
            valueRange = BPM_RANGE.first.toFloat()..BPM_RANGE.last.toFloat(),
        )
        StageIconButton(UiR.drawable.ic_add, stringResource(R.string.faster), { tempo(settings.bpm + 1) })
    }
    SecondaryButton(stringResource(R.string.tap_tempo), actions.onTap, Modifier.fillMaxWidth())
    Text(stringResource(R.string.beats_per_bar), style = MaterialTheme.typography.titleSmall)
    ChoiceRow(listOf(2, 3, 4, 5, 6, 7), settings.beatsPerBar, { actions.onChange(settings.copy(beatsPerBar = it)) }) { it.toString() }
    Text(stringResource(R.string.clicks_per_beat), style = MaterialTheme.typography.titleSmall)
    ChoiceRow(listOf(1, 2, 3, 4), settings.subdivision, { actions.onChange(settings.copy(subdivision = it)) }) {
        stringResource(
            when (it) {
                1 -> R.string.clicks_quarter
                2 -> R.string.clicks_eighth
                3 -> R.string.clicks_triplet
                else -> R.string.clicks_sixteenth
            },
        )
    }
    SwitchRow(stringResource(R.string.accent_first), settings.accentFirst, { actions.onChange(settings.copy(accentFirst = it)) })
}

@Preview(heightDp = 860)
@Composable
private fun MetronomePreview() = PreviewFrame { MetronomeScreen(MetronomeUiState(playing = true, tick = Tick(0, 1, 0))) }
