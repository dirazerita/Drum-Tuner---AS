package com.jodmdia.drumtuner

import com.jodmdia.drumtuner.audio.MicSource
import com.jodmdia.drumtuner.audio.VoicePrompter
import com.jodmdia.drumtuner.common.CoreActions
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.ads.Analytics
import com.jodmdia.drumtuner.core.ads.AnalyticsEvent
import com.jodmdia.drumtuner.core.ads.NoAds
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.data.KitRepository
import com.jodmdia.drumtuner.core.data.KitSlots
import com.jodmdia.drumtuner.core.data.KitWithDrums
import com.jodmdia.drumtuner.core.data.LugRound
import com.jodmdia.drumtuner.core.data.LugRoundRepository
import com.jodmdia.drumtuner.core.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Counts how often and whether the microphone is open. */
class FakeMic : MicSource {
    val blocks = Channel<FloatArray>(Channel.UNLIMITED)
    var opened = 0
        private set

    @Volatile
    var isOpen = false
        private set

    override fun frames(): Flow<FloatArray> = flow {
        opened++
        isOpen = true
        try {
            for (block in blocks) emit(block)
        } finally {
            isOpen = false
        }
    }

    fun play(audio: FloatArray) {
        for (start in audio.indices step 480) blocks.trySend(audio.copyOfRange(start, minOf(start + 480, audio.size)))
    }
}

/** One hit: two decaying modes and a stick click over a quiet room. */
fun drumHit(hz: Double, overtone: Double = 1.68, seed: Int = 1): FloatArray {
    val random = Random(seed)
    val lead = 48_000 * 7 / 10
    return FloatArray(lead + 48_000 * 8 / 10) { i ->
        val t = (i - lead) / 48_000.0
        var s = (random.nextDouble() - 0.5) * 0.004
        if (t >= 0) {
            s += 0.4 * exp(-t / 0.35) * sin(2 * PI * hz * t) + 0.15 * exp(-t / 0.4) * sin(2 * PI * hz * overtone * t)
            s += 0.3 * (random.nextDouble() - 0.5) * exp(-t / 0.003)
        }
        s.toFloat()
    }
}

class FakeVoice : VoicePrompter {
    val said = ArrayList<String>()
    override var isSpeaking = false
    override fun say(text: String) {
        said += text
    }

    override fun stop() = Unit
}

class FakeSettings(initial: AppSettings = AppSettings(onboardingDone = true)) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun update(change: (AppSettings) -> AppSettings) = settings.update(change)
}

class FakeKits(private val stored: MutableStateFlow<List<KitWithDrums>> = MutableStateFlow(emptyList())) : KitRepository {
    override val kits = stored
    override val slots = stored.map { KitSlots(it.size, 3) }
    val tunings = ArrayList<Pair<Long, Double>>()
    val checks = ArrayList<Pair<Long, Double>>()
    override fun kit(id: Long) = stored.map { kits -> kits.find { it.kit.id == id } }
    override fun drum(id: Long) = stored.map { kits -> kits.flatMap { it.drums }.find { it.id == id } }
    override suspend fun save(name: String, drums: List<Drum>): Long? = 1
    override suspend fun rename(id: Long, name: String) = Unit
    override suspend fun updateDrum(drum: Drum) = Unit
    override suspend fun saveTuning(drumId: Long, hz: Double) {
        tunings += drumId to hz
    }

    override suspend fun saveCheck(drumId: Long, hz: Double) {
        checks += drumId to hz
    }

    override suspend fun delete(id: Long) = Unit
    override suspend fun unlockSlots() = Unit
}

class FakeRounds : LugRoundRepository {
    override val rounds = MutableStateFlow<List<LugRound>>(emptyList())
    override fun forDrum(drumId: Long) = rounds.map { all -> all.filter { it.drumId == drumId } }
    override suspend fun save(round: LugRound): Long {
        rounds.update { listOf(round) + it }
        return rounds.value.size.toLong()
    }

    override suspend fun delete(id: Long) = Unit
}

class RecordingAnalytics : Analytics {
    val events = ArrayList<String>()
    override fun setEnabled(enabled: Boolean) = Unit
    override fun log(event: AnalyticsEvent) {
        events += event.name
    }
}

/** Remembers what the screens told the ad layer. */
class RecordingAds(private val base: NoAds = NoAds()) : AdsManager by base {
    var micReported = false
        private set
    var taskReported = false
        private set
    var coreActions = 0
    override fun setMicrophoneActive(active: Boolean) {
        micReported = active
    }

    override fun setTaskRunning(running: Boolean) {
        taskReported = running
    }

    override fun recordAction(core: Boolean) {
        if (core) coreActions++
    }
}

fun coreActions(settings: SettingsRepository, ads: AdsManager, analytics: Analytics, scope: CoroutineScope) =
    CoreActions(settings, ads, analytics, { _, onShown -> onShown() }, scope)
