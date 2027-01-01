package com.jodmdia.drumtuner

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.jodmdia.drumtuner.common.PreviewFrame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import java.util.TimeZone

private const val PHONE = "w411dp-h891dp-port-hdpi"
private const val LANDSCAPE = "w891dp-h411dp-land-hdpi"
private const val TABLET = "w1280dp-h800dp-land-mdpi"

/**
 * Golden images in src/test/screenshots. Record with -Pscreenshots=record, compare with
 * -Pscreenshots=verify. A plain test run skips the comparison, because fonts differ a little
 * between operating systems.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class ScreenshotTest(private val shot: Shot) {
    data class Shot(val screen: String, val variant: String, val qualifiers: String, val dark: Boolean = true, val fontScale: Float = 1f) {
        override fun toString() = "${screen}_$variant"
    }

    @Before
    fun fixedEnvironment() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capture() {
        RuntimeEnvironment.setQualifiers(shot.qualifiers)
        RuntimeEnvironment.setFontScale(shot.fontScale)
        val content: @Composable () -> Unit = screens.getValue(shot.screen)
        captureRoboImage(
            filePath = "src/test/screenshots/$shot.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f)),
        ) { PreviewFrame(shot.dark, content) }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots(): List<Shot> = buildList {
            for (screen in screens.keys) add(Shot(screen, "phone", "en-rUS-$PHONE"))
            for (screen in listOf("tuner", "lugs", "kit", "metronome", "settings")) add(Shot(screen, "light", "en-rUS-$PHONE", dark = false))
            for (screen in listOf("tuner", "lugs", "metronome", "lugs_large")) add(Shot(screen, "landscape", "en-rUS-$LANDSCAPE"))
            for (screen in listOf("tuner", "lugs", "kit")) add(Shot(screen, "tablet", "en-rUS-$TABLET"))
            for (screen in listOf("tuner", "lugs", "kit", "learn", "settings", "metronome", "onboarding")) add(Shot(screen, "de_font200", "de-rDE-$PHONE", fontScale = 2f))
            add(Shot("lugs", "ja", "ja-rJP-$PHONE"))
            add(Shot("learn", "fr", "fr-rFR-$PHONE"))
            add(Shot("kit", "pt", "pt-rBR-$PHONE"))
            add(Shot("tuner_empty", "es", "es-rES-$PHONE"))
            add(Shot("lugs_done", "it", "it-rIT-$PHONE"))
        }
    }
}
