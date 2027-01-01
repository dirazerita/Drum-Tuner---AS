package com.jodmdia.drumtuner.audio

import com.jodmdia.drumtuner.engine.hit.AnalysisConfig
import com.jodmdia.drumtuner.engine.hit.HitDetector
import com.jodmdia.drumtuner.engine.hit.HitEvent
import com.jodmdia.drumtuner.engine.hit.ModeTracker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

enum class MicProblem {
    /** Another app holds the microphone, or there is none. */
    UNAVAILABLE,

    /** Only digital silence arrives, for example because the system switch for the microphone is off. */
    SILENT,
}

sealed interface ListenUpdate {
    /** 0 to 1, for the glow of the drum. */
    data class Level(val value: Float) : ListenUpdate
    data class Hit(val event: HitEvent) : ListenUpdate
    data class Problem(val problem: MicProblem?) : ListenUpdate
}

class DrumListener(
    private val mic: MicSource,
    private val voice: VoicePrompter,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    fun listen(config: AnalysisConfig, tracker: ModeTracker?): Flow<ListenUpdate> = flow {
        val detector = HitDetector(config, tracker = tracker)
        var sinceLevel = 0
        var silentFrames = 0
        var silent = false
        mic.frames().collect { block ->
            if (block.all { it == 0f }) silentFrames += block.size else silentFrames = 0
            val nowSilent = silentFrames > SILENCE_FRAMES
            if (nowSilent != silent) {
                silent = nowSilent
                emit(ListenUpdate.Problem(if (silent) MicProblem.SILENT else null))
            }
            if (voice.isSpeaking) {
                // The phone must not tune its own voice.
                detector.reset()
                return@collect
            }
            detector.process(block).forEach { emit(ListenUpdate.Hit(it)) }
            sinceLevel += block.size
            if (sinceLevel >= LEVEL_FRAMES) {
                sinceLevel = 0
                emit(ListenUpdate.Level(((detector.levelDb + 62) / 50).coerceIn(0.0, 1.0).toFloat()))
            }
        }
    }.catch { error ->
        if (error is MicUnavailableException) emit(ListenUpdate.Problem(MicProblem.UNAVAILABLE)) else throw error
    }.flowOn(dispatcher)

    private companion object {
        const val LEVEL_FRAMES = 48_000 / 15
        const val SILENCE_FRAMES = 48_000 * 2
    }
}

/**
 * Opens the microphone only while three things are true: the screen is visible, the permission is
 * granted and the user has not paused. Any change stops or starts it at once.
 */
class ListeningController(
    private val scope: CoroutineScope,
    private val listener: DrumListener,
    private val onActiveChange: (Boolean) -> Unit,
    private val onUpdate: (ListenUpdate) -> Unit,
) {
    private var visible = false
    private var granted = false
    private var paused = false
    private var config: AnalysisConfig? = null
    private var tracker: ModeTracker? = null
    private var job: Job? = null
    private val activeState = MutableStateFlow(false)
    val active: StateFlow<Boolean> = activeState.asStateFlow()

    fun setVisible(value: Boolean) = change { visible = value }
    fun setGranted(value: Boolean) = change { granted = value }
    fun setPaused(value: Boolean) = change { paused = value }

    fun setConfig(next: AnalysisConfig, tracker: ModeTracker? = null) {
        if (next == config && tracker === this.tracker) return
        config = next
        this.tracker = tracker
        stop()
        change { }
    }

    /** Opens the microphone again, for example after another app has let go of it. */
    fun retry() {
        stop()
        change { }
    }

    private fun change(edit: () -> Unit) {
        edit()
        val config = config
        val wanted = visible && granted && !paused && config != null
        if (wanted && job == null) {
            job = scope.launch { listener.listen(config!!, tracker).collect(onUpdate) }
        } else if (!wanted) {
            stop()
        }
        if (activeState.value != wanted) {
            activeState.value = wanted
            onActiveChange(wanted)
        }
    }

    private fun stop() {
        job?.cancel()
        job = null
    }
}

