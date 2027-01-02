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
        app.expectRecordings(1, "records while the tuner is visible")
        app.screenshot("tuner")

        app.device.pressHome()
        app.expectRecordings(0, "stops behind the home screen")

        app.resume()
        app.expectRecordings(1, "starts again")
        app.tap("Learn")
        app.expectRecordings(0, "stops on a screen that does not listen")

        app.tap("Lugs")
        app.expectRecordings(1, "records on the lug screen")
        app.device.sleep()
        app.expectRecordings(0, "stops when the display goes off")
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
        app.expectRecordings(1, "listening")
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
        app.expectRecordings(1, "listening")
        app.tap("Lugs")
        app.see("Skip")
        app.tap("Kit")
        app.screenshot("kit_offline")
        app.scrollTo("Save kit")
        app.tap("Save kit")
        app.type("Live")
        // The keyboard can open late and push the dialog away from under the tap.
        repeat(3) { if (app.find("Kit name", 1_500) != null) app.tap("Save") }
        app.tap("Saved. Open kit")
        app.see("Check pitch")
        app.screenshot("kit_detail_offline")
        app.tap("Back")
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
        // The star on a drum with six lugs goes 1, 4, 2.
        app.seeCurrentLug(1)
        app.tap("Skip")
        app.seeCurrentLug(4)
        app.tap("Skip")
        app.seeCurrentLug(2)
        app.turn(landscape = true)
        app.seeCurrentLug(2)
        app.expectRecordings(1, "still listening")
        app.screenshot("lugs_landscape")
        app.turn(landscape = false)
        app.seeCurrentLug(2)
    }

    @Test
    fun processDeathKeepsTheLugRound() {
        app.grantMicrophone()
        app.launch()
        app.skipIntro()
        app.tap("Lugs")
        // The star on a drum with six lugs goes 1, 4, 2.
        app.seeCurrentLug(1)
        app.tap("Skip")
        app.seeCurrentLug(4)
        app.tap("Skip")
        app.seeCurrentLug(2)
        val before = app.pid()
        app.device.pressHome()
        app.expectRecordings(0, "hidden")
        Thread.sleep(2_000)
        app.shell("am kill $APP")
        Thread.sleep(1_000)
        assertEquals("the process is gone", "", app.pid())
        app.resume()
        app.seeCurrentLug(2)
        assertNotEquals(before, app.pid())
        app.screenshot("lugs_after_process_death")
    }
}
