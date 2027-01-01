package com.jodmdia.drumtuner

import androidx.lifecycle.SavedStateHandle
import com.jodmdia.drumtuner.audio.DrumListener
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.data.Kit
import com.jodmdia.drumtuner.core.data.KitWithDrums
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.lug.LugPhase
import com.jodmdia.drumtuner.lugs.LugsViewModel
import com.jodmdia.drumtuner.tuner.TunerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val mic = FakeMic()
    private val voice = FakeVoice()
    private val ads = RecordingAds()
    private val analytics = RecordingAnalytics()
    private val rounds = FakeRounds()
    private val drum = Drum(id = 7, kitId = 1, type = DrumType.RACK_TOM, diameter = 12.0, lugCount = 6, targetHz = 110.0, savedHz = 112.0)
    private val kits = FakeKits(MutableStateFlow(listOf(KitWithDrums(Kit(1, "Live", 0), listOf(drum)))))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.tuner(settings: FakeSettings = FakeSettings()) =
        TunerViewModel(DrumListener(mic, voice, dispatcher), settings, kits, voice, ads, coreActions(settings, ads, analytics, backgroundScope))

    private fun TestScope.lugs(handle: SavedStateHandle = SavedStateHandle(), settings: FakeSettings = FakeSettings()) =
        LugsViewModel(DrumListener(mic, voice, dispatcher), handle, settings, kits, rounds, voice, ads, coreActions(settings, ads, analytics, backgroundScope))

    @Test
    fun `the microphone is open only while the tuner is visible`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(true)
        assertFalse(mic.isOpen)
        viewModel.onVisible(true)
        assertTrue(mic.isOpen && viewModel.state.value.listening && ads.microphoneActive)
        viewModel.onVisible(false)
        assertFalse(mic.isOpen || viewModel.state.value.listening || ads.microphoneActive)
        viewModel.onVisible(true)
        assertTrue(mic.isOpen)
        viewModel.togglePause()
        assertFalse(mic.isOpen)
    }

    @Test
    fun `without the permission the microphone never opens`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(false)
        viewModel.onVisible(true)
        assertEquals(0, mic.opened)
        assertFalse(viewModel.state.value.granted)
    }

    @Test
    fun `hits become a stable reading and count as one core action`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        repeat(4) { mic.play(drumHit(118.0, seed = it)) }
        val state = viewModel.state.value
        assertEquals(118.0, state.reading!!.frequencyHz, 0.5)
        assertEquals(4, state.history.size)
        assertEquals(1, ads.coreActions)
        assertEquals(listOf("first_core_action", "core_action_done", "session_core_count"), analytics.events)
    }

    @Test
    fun `a rejected hit says why and keeps the last reading`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        mic.play(drumHit(118.0))
        val loud = drumHit(118.0)
        for (i in loud.indices) loud[i] = (loud[i] * 12).coerceIn(-1f, 1f)
        mic.play(loud)
        assertEquals(RejectReason.CLIPPED, viewModel.state.value.rejection)
        assertEquals(118.0, viewModel.state.value.reading!!.frequencyHz, 0.5)
    }

    @Test
    fun `hold freezes the best reading`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        mic.play(drumHit(118.0))
        viewModel.toggleHold()
        repeat(3) { mic.play(drumHit(131.0, seed = it)) }
        assertEquals(118.0, viewModel.state.value.reading!!.frequencyHz, 0.5)
        viewModel.toggleHold()
        repeat(2) { mic.play(drumHit(131.0, seed = it)) }
        assertEquals(131.0, viewModel.state.value.reading!!.frequencyHz, 0.6)
    }

    @Test
    fun `the phone does not listen to its own voice`() = runTest(dispatcher) {
        val viewModel = tuner()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        voice.isSpeaking = true
        mic.play(drumHit(118.0))
        assertNull(viewModel.state.value.reading)
    }

    @Test
    fun `a check is stored with the drum from the kit`() = runTest(dispatcher) {
        val viewModel = tuner(FakeSettings(AppSettings(activeDrumId = 7)))
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        mic.play(drumHit(109.0))
        viewModel.storeCheck()
        assertEquals(7L, kits.checks.single().first)
        assertEquals(109.0, kits.checks.single().second, 0.5)
    }

    private fun LugsViewModel.hitAll(pitch: (Int) -> Double) {
        val round = state.value.session.round
        while (state.value.session.phase == LugPhase.MEASURE && state.value.session.round == round) {
            val before = state.value.session
            mic.play(drumHit(pitch(before.currentLug!!), overtone = 1.9))
            check(state.value.session != before) { "No progress at lug ${before.currentLug}: ${state.value.rejection}" }
        }
    }

    @Test
    fun `a full round closes the microphone before the summary and can be saved once`() = runTest(dispatcher) {
        val viewModel = lugs()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        viewModel.hitAll { 190.0 + it * 0.2 }
        assertEquals(LugPhase.DONE, viewModel.state.value.session.phase)
        assertFalse("microphone", mic.isOpen)
        assertFalse("task", ads.taskRunning)
        var finished = 0
        repeat(2) { viewModel.save { finished++ } }
        assertEquals(1, finished)
        assertEquals(6, rounds.rounds.value.single().after.size)
    }

    @Test
    fun `an open round counts as a running task and survives process death`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val settings = FakeSettings()
        val first = lugs(handle, settings)
        first.onGranted(true)
        first.onVisible(true)
        mic.play(drumHit(190.0, 1.9))
        mic.play(drumHit(193.0, 1.9))
        assertTrue(ads.taskRunning)
        val session = first.state.value.session
        assertEquals(2, session.measured)
        first.onVisible(false)
        val restored = lugs(SavedStateHandle(mapOf("round" to handle.get<String>("round"))), settings)
        assertEquals(session, restored.state.value.session)
    }

    @Test
    fun `changing the head or the drum starts a new round`() = runTest(dispatcher) {
        val viewModel = lugs()
        viewModel.onGranted(true)
        viewModel.onVisible(true)
        mic.play(drumHit(190.0, 1.9))
        assertEquals(1, viewModel.state.value.session.measured)
        viewModel.setLugCount(8)
        assertEquals(8, viewModel.state.value.session.lugCount)
        assertEquals(0, viewModel.state.value.session.measured)
    }
}
