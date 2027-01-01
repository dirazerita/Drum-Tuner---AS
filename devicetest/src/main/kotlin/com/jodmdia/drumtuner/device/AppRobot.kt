package com.jodmdia.drumtuner.device

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.AudioManager
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.io.File
import java.util.regex.Pattern

const val APP = "com.jodmdia.drumtuner"
private const val WAIT = 15_000L

/** Drives the installed app from outside, the way a person would. */
class AppRobot {
    private val context: Context = InstrumentationRegistry.getInstrumentation().context
    val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val audio = context.getSystemService(AudioManager::class.java)

    fun shell(command: String): String = device.executeShellCommand(command)

    /** A fresh install: no data and no permission. */
    fun reset() {
        shell("am force-stop $APP")
        shell("pm clear $APP")
    }

    fun launch() {
        val intent = context.packageManager.getLaunchIntentForPackage(APP)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(APP).depth(0)), WAIT)
    }

    /** Brings back the running task, like choosing the app in the list of recent apps. */
    fun resume() = launch()

    fun skipIntro() = tap("Skip")

    fun find(text: String, wait: Long = WAIT): UiObject2? {
        val pattern = Pattern.compile(Pattern.quote(text))
        val end = SystemClock.uptimeMillis() + wait
        while (SystemClock.uptimeMillis() < end) {
            (device.findObject(By.text(pattern)) ?: device.findObject(By.desc(pattern)))?.let { return it }
            SystemClock.sleep(200)
        }
        return null
    }

    fun see(text: String): UiObject2 {
        val found = find(text)
        if (found == null) screenshot("missing ${text.filter { it.isLetter() }}".replace(" ", "_"))
        assertNotNull("'$text' is not on the screen", found)
        return found!!
    }

    /** Taps a text once it stands still, because a dialog moves up when the keyboard opens. */
    fun tap(text: String) {
        var last: Rect? = null
        repeat(40) {
            val bounds = runCatching { see(text).visibleBounds }.getOrElse { if (it is AssertionError) throw it else null }
            if (bounds != null && bounds == last) {
                device.click(bounds.centerX(), bounds.centerY())
                device.waitForIdle(2_000)
                return
            }
            last = bounds
            SystemClock.sleep(300)
        }
        fail("'$text' does not stop moving")
    }

    /** Scrolls down until the text is on the screen. */
    fun scrollTo(text: String) {
        repeat(12) {
            if (find(text, 600) != null) return
            val x = device.displayWidth / 2
            device.swipe(x, device.displayHeight * 65 / 100, x, device.displayHeight * 35 / 100, 20)
            device.waitForIdle(1_000)
        }
        see(text)
    }

    /** Waits until this lug is the lit one. */
    fun seeCurrentLug(number: Int) {
        val lit = By.pkg(APP).checked(true).descStartsWith("Lug $number,")
        val found = device.wait(Until.hasObject(lit), WAIT)
        if (!found) screenshot("missing_lug")
        assertTrue("Lug $number is not lit", found)
    }

    fun type(text: String) {
        val field = device.wait(Until.findObject(By.clazz("android.widget.EditText")), WAIT)
        assertNotNull("There is no text field", field)
        field.text = text
        device.waitForIdle(2_000)
    }

    /** Answers the system question about the microphone. */
    fun answerPermission(allow: Boolean) {
        val id = if (allow) "permission_allow_foreground_only_button" else "permission_deny_button"
        val button = By.res(Pattern.compile(".*:id/$id"))
        assertTrue("The system did not ask for the microphone", device.wait(Until.hasObject(button), WAIT))
        // The dialog ignores taps while it is still moving in.
        repeat(5) {
            runCatching { device.findObject(button)?.click() }
            if (device.wait(Until.gone(button), 2_000)) return
        }
        assertFalse("The question of the system stays open", device.hasObject(button))
    }

    /** Turns the device and waits until the app fills the turned screen. */
    fun turn(landscape: Boolean) {
        if (landscape) device.setOrientationLandscape() else device.setOrientationNatural()
        val end = SystemClock.uptimeMillis() + WAIT
        while (SystemClock.uptimeMillis() < end) {
            // The window is replaced while the device turns, so it can vanish between two calls.
            val bounds = runCatching { device.findObject(By.pkg(APP).depth(0))?.visibleBounds }.getOrNull()
            if (bounds != null && (bounds.width() > bounds.height()) == landscape) {
                device.waitForIdle(2_000)
                SystemClock.sleep(1_000)
                return
            }
            SystemClock.sleep(200)
        }
        screenshot("not_turned")
        fail("The app did not turn")
    }

    fun grantMicrophone() {
        shell("pm grant $APP android.permission.RECORD_AUDIO")
    }

    /** Recordings running on the whole device, as the system reports them. */
    fun recordings(): Int = audio.activeRecordingConfigurations.size

    fun expectRecordings(count: Int, reason: String) {
        val end = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < end) {
            if (recordings() == count) return
            SystemClock.sleep(100)
        }
        screenshot("recordings")
        assertEquals(reason, count, recordings())
    }

    fun waitForNoNetwork(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        repeat(50) {
            if (connectivity.activeNetwork == null) return true
            SystemClock.sleep(200)
        }
        return false
    }

    fun pid(): String = shell("pidof $APP").trim()

    /** Collected by the build from the additional test output folder. */
    fun screenshot(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        device.takeScreenshot(File(folder, "$name.png"))
    }
}
