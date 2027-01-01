package com.jodmdia.drumtuner

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.jodmdia.drumtuner.common.PreviewFrame
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every control on every screen says what it does and is large enough to hit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "en-rUS-w411dp-h891dp-port-xhdpi")
class AccessibilityTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun label(node: SemanticsNode): String = buildString {
        append(node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty())
        append(node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ").orEmpty())
        append(node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty())
    }

    @Test
    fun `controls have labels and 48 dp targets`() {
        var name by mutableStateOf(screens.keys.first())
        compose.mainClock.autoAdvance = false
        compose.setContent { PreviewFrame { screens.getValue(name)() } }
        val problems = ArrayList<String>()
        var checked = 0
        for (screen in screens.keys) {
            name = screen
            compose.mainClock.advanceTimeBy(500)
            val adjustable = SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
            val minimum = with(compose.density) { 48.dp.toPx() } - 1
            for (node in compose.onAllNodes(hasClickAction() or adjustable).fetchSemanticsNodes()) {
                checked++
                if (label(node).isBlank()) problems += "$screen: control without a label at ${node.boundsInRoot}"
                val target = node.touchBoundsInRoot
                val inside = node.size.height > 0 && node.boundsInRoot.height >= node.size.height - 1
                if (inside && (target.width < minimum || target.height < minimum)) problems += "$screen: '${label(node)}' is only ${target.width} x ${target.height} px"
            }
        }
        println("A11Y checked $checked controls on ${screens.size} screens")
        assertEquals(emptyList<String>(), problems)
    }
}
