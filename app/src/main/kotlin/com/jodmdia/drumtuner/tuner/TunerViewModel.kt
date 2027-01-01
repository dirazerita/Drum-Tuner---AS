package com.jodmdia.drumtuner.tuner

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.audio.DrumListener
import com.jodmdia.drumtuner.audio.ListenUpdate
import com.jodmdia.drumtuner.audio.ListeningController
import com.jodmdia.drumtuner.audio.MicProblem
import com.jodmdia.drumtuner.audio.VoicePrompter
import com.jodmdia.drumtuner.common.CoreAction
import com.jodmdia.drumtuner.common.CoreActions
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.data.KitRepository
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.ui.component.Strike
import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.ConfidenceLevel
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.HitReading
import com.jodmdia.drumtuner.engine.hit.HitResult
import com.jodmdia.drumtuner.engine.hit.ReadingStabilizer
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.hit.StableReading
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.defaultRange
import com.jodmdia.drumtuner.engine.note.centsBetween
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs
import com.jodmdia.drumtuner.engine.kit.Strike as StrikeSpot

@Immutable
data class TunerUiState(
    val granted: Boolean = true,
    val listening: Boolean = false,
    val paused: Boolean = false,
    val problem: MicProblem? = null,
    val drumType: DrumType = DrumType.RACK_TOM,
    val diameter: Double = 12.0,
    /** Set when the Tuner works on a drum from a saved kit. */
    val drum: Drum? = null,
    val range: SearchRange = defaultRange(DrumType.RACK_TOM, 12.0, StrikeSpot.CENTER),
    val customRange: Boolean = false,
    val reading: StableReading? = null,
    val held: Boolean = false,
    val history: List<HitReading> = emptyList(),
    val rejection: RejectReason? = null,
    val strike: Strike = Strike(),
    val level: Float = 0f,
    val voice: Boolean = false,
    val keepScreenOn: Boolean = true,
    /** A short confirmation after something was stored with the drum. */
    val stored: Stored? = null,
) {
    enum class Stored { TUNING, CHECK }
}

/** What the voice should say. The screen turns it into words in the user's language. */
data class SpokenReading(val id: Long, val frequencyHz: Double)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TunerViewModel @Inject constructor(
    listener: DrumListener,
    private val settings: SettingsRepository,
    private val kits: KitRepository,
    private val voice: VoicePrompter,
    private val ads: AdsManager,
    private val coreActions: CoreActions,
) : ViewModel() {
    private val mutable = MutableStateFlow(TunerUiState())
    val state: StateFlow<TunerUiState> = mutable.asStateFlow()

    private val spokenState = MutableStateFlow<SpokenReading?>(null)
    val spoken: StateFlow<SpokenReading?> = spokenState.asStateFlow()

    private val stabilizer = ReadingStabilizer()
    private var best: StableReading? = null
    private var counted = false
    private var strikes = 0L
    private var lastSpokenHz: Double? = null

    private val listening = ListeningController(
        viewModelScope,
        listener,
        onActiveChange = { active ->
            ads.setMicrophoneActive(active)
            mutable.update { it.copy(listening = active, level = 0f) }
        },
        onUpdate = ::onUpdate,
    )

    init {
        viewModelScope.launch {
            settings.settings
                .map { it.activeDrumId }
                .distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(null) else kits.drum(id) }
                .combine(settings.settings) { drum, settings -> drum to settings }
                .collect { (drum, settings) -> apply(drum, settings) }
        }
    }

    private fun apply(drum: Drum?, settings: AppSettings) {
        val type = drum?.type ?: settings.drumType
        val diameter = drum?.diameter ?: settings.drumDiameter.toDouble()
        val low = settings.rangeLowHz
        val high = settings.rangeHighHz
        val chosen = if (low != null && high != null && high > low) SearchRange(low, high) else null
        val range = chosen ?: defaultRange(type, diameter, StrikeSpot.CENTER)
        val before = mutable.value
        if (type != before.drumType || diameter != before.diameter || drum?.id != before.drum?.id) clear()
        mutable.update {
            it.copy(
                drumType = type, diameter = diameter, drum = drum, range = range, customRange = chosen != null,
                voice = settings.voicePrompts, keepScreenOn = settings.keepScreenOn,
            )
        }
        listening.setConfig(AnalysisConfig(range, StrikeSpot.CENTER, onsetThresholdDb = settings.sensitivity.thresholdDb))
    }

    fun onVisible(visible: Boolean) {
        listening.setVisible(visible)
        if (!visible) voice.stop()
    }

    fun onGranted(granted: Boolean) {
        mutable.update { it.copy(granted = granted) }
        listening.setGranted(granted)
    }

    fun togglePause() {
        val paused = !mutable.value.paused
        mutable.update { it.copy(paused = paused, problem = null) }
        listening.setPaused(paused)
    }

    fun retryMicrophone() {
        mutable.update { it.copy(problem = null) }
        listening.retry()
    }

    private fun onUpdate(update: ListenUpdate) {
        when (update) {
            is ListenUpdate.Level -> mutable.update { it.copy(level = update.value) }
            is ListenUpdate.Problem -> {
                if (update.problem != null) coreActions.onError()
                mutable.update { it.copy(problem = update.problem) }
            }
            is ListenUpdate.Hit -> when (val event = update.event) {
                is HitEvent.Started -> mutable.update { it.copy(strike = Strike(++strikes, event.strength.toFloat())) }
                is HitEvent.Finished -> onResult(event.result)
            }
        }
    }

    private fun onResult(result: HitResult) {
        if (mutable.value.held) return
        when (result) {
            is HitResult.Rejected -> mutable.update { it.copy(rejection = result.reason) }
            is HitResult.Accepted -> {
                val reading = stabilizer.add(result.reading)
                if (best.let { it == null || isBetter(reading, it) }) best = reading
                mutable.update { it.copy(reading = reading, history = stabilizer.history, rejection = null, stored = null) }
                if (!counted && reading.agreeing >= 3 && reading.level != ConfidenceLevel.LOW) {
                    counted = true
                    coreActions.done(CoreAction.TUNER_READING)
                }
                speak(reading)
            }
        }
    }

    /** A new pitch always wins over an old one; at the same pitch the surer reading wins. */
    private fun isBetter(new: StableReading, old: StableReading) =
        abs(centsBetween(old.frequencyHz, new.frequencyHz)) > 30 || new.confidence >= old.confidence

    private fun speak(reading: StableReading) {
        if (!mutable.value.voice || reading.agreeing < 2) return
        val last = lastSpokenHz
        if (last != null && abs(centsBetween(last, reading.frequencyHz)) < 10) return
        lastSpokenHz = reading.frequencyHz
        spokenState.value = SpokenReading(strikes, reading.frequencyHz)
    }

    fun say(text: String) = voice.say(text)

    /** Freezes the best reading of this drum, or lets the display follow the hits again. */
    fun toggleHold() {
        val current = mutable.value
        if (current.held) {
            mutable.update { it.copy(held = false, reading = stabilizer.current()) }
        } else {
            val value = best ?: return
            mutable.update { it.copy(held = true, reading = value, rejection = null) }
        }
    }

    fun clear() {
        stabilizer.clear()
        best = null
        counted = false
        lastSpokenHz = null
        mutable.update { it.copy(reading = null, history = emptyList(), held = false, rejection = null, stored = null) }
    }

    fun chooseDrum(type: DrumType, diameter: Int) = edit {
        it.copy(drumType = type, drumDiameter = diameter, activeDrumId = null, rangeLowHz = null, rangeHighHz = null)
    }

    fun leaveKitDrum() = edit { it.copy(activeDrumId = null) }

    fun chooseRange(range: SearchRange?) = edit { it.copy(rangeLowHz = range?.lowHz, rangeHighHz = range?.highHz) }

    fun setVoice(on: Boolean) {
        if (!on) voice.stop()
        edit { it.copy(voicePrompts = on) }
    }

    fun storeTuning() = store(TunerUiState.Stored.TUNING) { id, hz -> kits.saveTuning(id, hz) }

    fun storeCheck() = store(TunerUiState.Stored.CHECK) { id, hz -> kits.saveCheck(id, hz) }

    private fun store(kind: TunerUiState.Stored, write: suspend (Long, Double) -> Unit) {
        val drum = mutable.value.drum ?: return
        val hz = mutable.value.reading?.frequencyHz ?: return
        viewModelScope.launch {
            write(drum.id, hz)
            ads.recordAction()
            mutable.update { it.copy(stored = kind) }
        }
    }

    private fun edit(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(change) }
    }

    override fun onCleared() {
        listening.setVisible(false)
        voice.stop()
    }
}
