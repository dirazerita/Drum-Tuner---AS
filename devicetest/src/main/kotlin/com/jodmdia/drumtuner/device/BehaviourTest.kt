package com.jodmdia.drumtuner.device

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BehaviourTest {
    private val app = AppRobot()

    @Before
    fun freshInstall() {
        app.device.wakeUp()
        app.device.setOrientationNatural()
        app.reset()
    }

    @After
    fun restoreDevice() {
        app.shell("cmd connectivity airplane-mode disable")
        app.device.unfreezeRotation()
        app.device.pressHome()
    }

    @Test
    fun microphoneStopsWhenTheScreenIsHidden() {
        app.grantMicrophone()
        app.launch()
        assertEquals("no recording during the introduction", 0, app.recordings())
        app.skipIntro()
        assertTrue("records while the tuner is visible", app.waitForRecordings(1))
        app.screenshot("tuner")

        app.device.pressHome()
        assertTrue("stops behind the home screen", app.waitForRecordings(0))

        app.resume()
        assertTrue("starts again", app.waitForRecordings(1))
        app.tap("Learn")
        assertTrue("stops on a screen that does not listen", app.waitForRecordings(0))

        app.tap("Lugs")
        assertTrue("records on the lug screen", app.waitForRecordings(1))
        app.device.sleep()
        assertTrue("stops when the display goes off", app.waitForRecordings(0))
        app.device.wakeUp()
    }

    @Test
    fun staysUsefulWithoutTheMicrophone() {
        app.launch()
        app.skipIntro()
        app.tap("Allow microphone")
        app.answerPermission(allow = false)
        app.see("Let the app hear your drum")
        assertEquals(0, app.recordings())
        app.screenshot("microphone_denied")
        app.tap("Kit")
        app.scrollTo("Save kit")
        app.tap("Learn")
        app.tap("Turn in a star pattern")
        app.device.pressBack()
        app.tap("Click")
        app.tap("Start")
        app.see("Stop")
        app.tap("Stop")
    }

    @Test
    fun askingAndAllowingStartsListening() {
        app.launch()
        app.skipIntro()
        app.tap("Allow microphone")
        app.answerPermission(allow = true)
        assertTrue(app.waitForRecordings(1))
        app.see("Hit the drum once in the middle")
    }

    @Test
    fun worksInFlightMode() {
        app.shell("cmd connectivity airplane-mode enable")
        assertEquals("1", app.shell("settings get global airplane_mode_on").trim())
        assertTrue("no network is left", app.waitForNoNetwork())
        app.grantMicrophone()
        app.launch()
        app.skipIntro()
        assertTrue(app.waitForRecordings(1))
        app.tap("Lugs")
        app.see("Skip")
        app.tap("Kit")
        app.screenshot("kit_offline")
        app.scrollTo("Save kit")
        app.tap("Save kit")
        app.tap("Save")
        app.tap("Saved. Open kit")
        app.see("Check pitch")
        app.screenshot("kit_detail_offline")
        app.tap("Learn")
        app.see("Seat a new head")
        app.screenshot("learn_offline")
        app.tap("Click")
        app.tap("Start")
        app.see("Stop")
        app.screenshot("metronome_offline")
        app.tap("Stop")
    }

    @Test
    fun rotationKeepsTheLugRound() {
        app.grantMicrophone()
        app.launch()
        app.skipIntro()
        app.tap("Lugs")
        app.tap("Skip")
        app.tap("Skip")
        val lug = app.currentLug()
        assertNotEquals("the round moved on", "Lug 1", lug)
        app.device.setOrientationLandscape()
        assertEquals(lug, app.currentLug())
        assertTrue("still listening", app.waitForRecordings(1))
        app.screenshot("lugs_landscape")
        app.device.setOrientationNatural()
        assertEquals(lug, app.currentLug())
    }

    @Test
    fun processDeathKeepsTheLugRound() {
        app.grantMicrophone()
        app.launch()
        app.skipIntro()
        app.tap("Lugs")
        app.tap("Skip")
        app.tap("Skip")
        val lug = app.currentLug()
        assertNotEquals("the round moved on", "Lug 1", lug)
        val before = app.pid()
        app.device.pressHome()
        assertTrue(app.waitForRecordings(0))
        Thread.sleep(2_000)
        app.shell("am kill $APP")
        Thread.sleep(1_000)
        assertEquals("the process is gone", "", app.pid())
        app.resume()
        assertEquals(lug, app.currentLug())
        assertNotEquals(before, app.pid())
        app.screenshot("lugs_after_process_death")
    }
}
