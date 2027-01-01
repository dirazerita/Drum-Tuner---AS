package com.jodmdia.drumtuner

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.jodmdia.drumtuner.audio.DrumListener
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.tuner.TunerRoute
import com.jodmdia.drumtuner.tuner.TunerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real screen in a real activity: hiding it must close the microphone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MicLifecycleTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `hiding the screen closes the microphone and showing it opens it again`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val mic = FakeMic()
        val settings = FakeSettings()
        val ads = RecordingAds()
        val viewModel = TunerViewModel(
            DrumListener(mic, FakeVoice(), Dispatchers.Main.immediate), settings, FakeKits(), FakeVoice(), ads,
            coreActions(settings, ads, RecordingAnalytics(), MainScope()),
        )
        compose.setContent { PreviewFrame { TunerRoute(false, {}, {}, viewModel) } }
        compose.waitForIdle()
        assertTrue("open while visible", mic.isOpen)
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertFalse("closed while hidden", mic.isOpen)
        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertTrue("open again", mic.isOpen)
    }
}
