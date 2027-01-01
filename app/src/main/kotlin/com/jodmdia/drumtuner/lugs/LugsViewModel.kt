package com.jodmdia.drumtuner.lugs

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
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
import com.jodmdia.drumtuner.core.data.LugRound
import com.jodmdia.drumtuner.core.data.LugRoundRepository
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.ui.component.Strike
import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.HitResult
import com.jodmdia.drumtuner.engine.hit.ModeTracker
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import com.jodmdia.drumtuner.engine.kit.SearchRange
import com.jodmdia.drumtuner.engine.kit.defaultRange
import com.jodmdia.drumtuner.engine.kit.typicalLugCount
import com.jodmdia.drumtuner.engine.lug.LugPhase
import com.jodmdia.drumtuner.engine.lug.LugSession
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import com.jodmdia.drumtuner.engine.kit.Strike as StrikeSpot

@Immutable
data class LugsUiState(
    val granted: Boolean = true,
    val listening: Boolean = false,
    val paused: Boolean = false,
    val problem: MicProblem? = null,
    val drumType: DrumType = DrumType.RACK_TOM,
    val diameter: Double = 12.0,
    val drum: Drum? = null,
    val head: Head = Head.BATTER,
    val session: LugSession = LugSession(6),
    val rejection: RejectReason? = null,
    /** The last hit may belong to another mode of the head than the ones before. */
    val modeJump: Boolean = false,
    val strike: Strike = Strike(),
    val strikeLug: Int? = null,
    val level: Float = 0f,
    val voice: Boolean = false,
    val keepScreenOn: Boolean = true,
    val saved: Boolean = false,
)

/** What a saved process needs to carry on with the same round. */
@Serializable
private data class SavedRound(val session: LugSession, val type: DrumType, val diameter: Double, val head: Head, val drumId: Long?, val saved: Boolean)

/** One spoken instruction, as data. The screen words it. */
data class LugPrompt(val id: Int, val session: LugSession)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LugsViewModel @Inject constructor(
    listener: DrumListener,
    private val handle: SavedStateHandle,
    private val settings: SettingsRepository,
    private val kits: KitRepository,
    private val rounds: LugRoundRepository,
    private val voice: VoicePrompter,
    private val ads: AdsManager,
    private val coreActions: CoreActions,
) : ViewModel() {
    private val mutable = MutableStateFlow(restore())
    val state: StateFlow<LugsUiState> = mutable.asStateFlow()

    private val promptState = MutableStateFlow<LugPrompt?>(null)
    val prompt: StateFlow<LugPrompt?> = promptState.asStateFlow()
    private var prompts = 0
    private var strikes = 0L
    private var tracker = ModeTracker()
    private var restored = handle.contains(KEY)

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

    private fun restore(): LugsUiState {
        val saved = handle.get<String>(KEY)?.let { runCatching { Json.decodeFromString<SavedRound>(it) }.getOrNull() } ?: return LugsUiState()
        return LugsUiState(session = saved.session, drumType = saved.type, diameter = saved.diameter, head = saved.head, saved = saved.saved)
    }

    private fun keep(state: LugsUiState) {
        handle[KEY] = Json.encodeToString(SavedRound(state.session, state.drumType, state.diameter, state.head, state.drum?.id, state.saved))
        ads.setTaskRunning(state.session.phase != LugPhase.DONE && state.session.measured > 0)
    }

    private fun apply(drum: Drum?, settings: AppSettings) {
        val before = mutable.value
        val type = drum?.type ?: settings.drumType
        val diameter = drum?.diameter ?: settings.drumDiameter.toDouble()
        val lugCount = drum?.lugCount ?: settings.lugCount
        val head = settings.head
        val target = drum?.lugTarget(head)
        val sameDrum = type == before.drumType && diameter == before.diameter && head == before.head && lugCount == before.session.lugCount
        val keepSession = sameDrum && (restored || drum?.id == before.drum?.id)
        restored = false
        val session = if (keepSession) {
            before.session.copy(toleranceCents = settings.lugTolerance.cents)
        } else {
            tracker = ModeTracker()
            LugSession(lugCount, target, settings.lugTolerance.cents)
        }
        mutable.update {
            it.copy(
                drumType = type, diameter = diameter, drum = drum, head = head, session = session,
                voice = settings.voicePrompts, keepScreenOn = settings.keepScreenOn,
                saved = it.saved && keepSession, rejection = null,
            )
        }
        keep(mutable.value)
        listening.setConfig(AnalysisConfig(range(type, diameter, session.targetHz), StrikeSpot.EDGE, onsetThresholdDb = settings.sensitivity.thresholdDb), tracker)
    }

    /** With a target the search stays near it, which keeps the other modes out. */
    private fun range(type: DrumType, diameter: Double, target: Double?): SearchRange {
        val usual = defaultRange(type, diameter, StrikeSpot.EDGE)
        return if (target == null) usual else SearchRange(minOf(usual.lowHz, target * 0.7), maxOf(usual.highHz, target * 1.5))
    }

    fun onVisible(visible: Boolean) {
        listening.setVisible(visible)
        if (!visible) voice.stop()
    }

    fun onGranted(granted: Boolean) {
        mutable.update { it.copy(granted = granted) }
        listening.setGranted(granted)
    }

    fun togglePause() = setPaused(!mutable.value.paused)

    private fun setPaused(paused: Boolean) {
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
                is HitEvent.Started -> mutable.update {
                    it.copy(strike = Strike(++strikes, event.strength.toFloat()), strikeLug = it.session.currentLug)
                }
                is HitEvent.Finished -> onResult(event.result)
            }
        }
    }

    private fun onResult(result: HitResult) {
        val before = mutable.value
        if (before.session.phase == LugPhase.DONE) return
        when (result) {
            is HitResult.Rejected -> mutable.update { it.copy(rejection = result.reason) }
            is HitResult.Accepted -> {
                val reading = result.reading
                // A jump to another mode is shown but never counted for the lug.
                if (reading.modeJump) {
                    mutable.update { it.copy(modeJump = true, rejection = null) }
                    return
                }
                change(before.session.onHit(reading.frequencyHz, reading.confidence))
                mutable.update { it.copy(modeJump = false, rejection = null) }
            }
        }
    }

    private fun change(session: LugSession) {
        val before = mutable.value.session
        mutable.update { it.copy(session = session, saved = false) }
        keep(mutable.value)
        if (mutable.value.voice && session != before) promptState.value = LugPrompt(++prompts, session)
        if (session.phase == LugPhase.DONE && before.phase != LugPhase.DONE) {
            coreActions.done(CoreAction.LUG_ROUND)
            // Nothing is left to hear, so the microphone closes before the summary.
            setPaused(true)
        }
    }

    fun say(text: String) = voice.say(text)

    fun select(lug: Int) {
        if (mutable.value.session.phase == LugPhase.DONE) setPaused(false)
        change(mutable.value.session.select(lug))
    }

    fun skip() = change(mutable.value.session.skip())

    /** Ends the round early, as long as every lug has a value. */
    fun finish() = change(mutable.value.session.copy(phase = LugPhase.DONE, pendingHz = null))

    fun measureAgain() {
        setPaused(false)
        change(mutable.value.session.measureAgain())
    }

    fun restart() {
        tracker.reset()
        setPaused(false)
        val old = mutable.value.session
        change(LugSession(old.lugCount, old.targetHz, old.toleranceCents))
        mutable.update { it.copy(rejection = null, modeJump = false) }
    }

    /** The user hits a clearly different pitch on purpose, for example after changing the head. */
    fun acceptNewMode() {
        tracker.reset()
        mutable.update { it.copy(modeJump = false) }
    }

    fun setTarget(hz: Double?) {
        change(mutable.value.session.withTarget(hz))
    }

    fun setLugCount(count: Int) = edit { it.copy(lugCount = count, activeDrumId = null, drumType = mutable.value.drumType, drumDiameter = mutable.value.diameter.toInt()) }

    fun setHead(head: Head) = edit { it.copy(head = head) }

    fun setDrum(type: DrumType, diameter: Int) = edit {
        it.copy(drumType = type, drumDiameter = diameter, activeDrumId = null, lugCount = typicalLugCount(type, diameter.toDouble()))
    }

    fun setVoice(on: Boolean) {
        if (!on) voice.stop()
        edit { it.copy(voicePrompts = on) }
    }

    /** Stores the round in the history. [onSaved] runs once it is stored and the microphone is closed. */
    fun save(onSaved: () -> Unit) {
        val current = mutable.value
        val session = current.session
        val after = session.readings.filterNotNull()
        if (current.saved || after.size != session.lugCount) return
        setPaused(true)
        viewModelScope.launch {
            rounds.save(
                LugRound(
                    drumId = current.drum?.id, type = current.drumType, diameter = current.diameter, head = current.head,
                    takenAt = System.currentTimeMillis(), goalHz = session.goalHz ?: after.average(),
                    before = session.before ?: after, after = after,
                ),
            )
            mutable.update { it.copy(saved = true) }
            keep(mutable.value)
            ads.setTaskRunning(false)
            ads.recordAction()
            onSaved()
        }
    }

    private fun edit(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(change) }
    }

    override fun onCleared() {
        listening.setVisible(false)
        ads.setTaskRunning(false)
        voice.stop()
    }

    private companion object {
        const val KEY = "round"
    }
}
