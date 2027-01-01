package com.jodmdia.drumtuner.device

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Writes the list of code that is compiled at install time: the start and one visit to every tab. */
@RunWith(AndroidJUnit4::class)
class ProfileGenerator {
    @get:Rule
    val profile = BaselineProfileRule()

    @Test
    fun generate() = profile.collect(packageName = APP, maxIterations = 6, includeInStartupProfile = false) {
        val app = AppRobot()
        pressHome()
        startActivityAndWait()
        if (app.find("Skip", 2_000) != null) app.skipIntro()
        for (tab in listOf("Lugs", "Kit", "Learn", "Click", "Tuner")) app.tap(tab)
    }
}
