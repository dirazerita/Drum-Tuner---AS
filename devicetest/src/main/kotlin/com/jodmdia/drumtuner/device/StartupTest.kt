package com.jodmdia.drumtuner.device

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cold start, with and without the baseline profile. */
@RunWith(AndroidJUnit4::class)
class StartupTest {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Before
    fun afterTheIntroduction() {
        AppRobot().run {
            reset()
            launch()
            skipIntro()
            see("Lugs")
            device.pressHome()
        }
    }

    @Test
    fun coldStartWithProfile() = measure(CompilationMode.Partial())

    @Test
    fun coldStartWithoutProfile() = measure(CompilationMode.None())

    private fun measure(mode: CompilationMode) = benchmark.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }
}
