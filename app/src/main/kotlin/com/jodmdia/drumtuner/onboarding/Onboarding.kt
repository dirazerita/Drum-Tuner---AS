package com.jodmdia.drumtuner.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.core.ui.component.DrumView
import com.jodmdia.drumtuner.core.ui.component.LugLight
import com.jodmdia.drumtuner.core.ui.component.LugMark
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import kotlinx.coroutines.launch

private const val PAGES = 3

@Composable
fun OnboardingScreen(onDone: () -> Unit, startPage: Int = 0) {
    val pager = rememberPagerState(startPage) { PAGES }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGES - 1
    BackHandler(pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
            TextButton(onDone) { Text(stringResource(R.string.skip_intro)) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                Arrangement.spacedBy(18.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                IntroDrum(page)
                Text(
                    stringResource(listOf(R.string.intro_tune_title, R.string.intro_lugs_title, R.string.intro_mic_title)[page]),
                    Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(listOf(R.string.intro_tune_text, R.string.intro_lugs_text, R.string.intro_mic_text)[page]),
                    Modifier.widthIn(max = 480.dp), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                )
            }
        }
        Row(Modifier.padding(vertical = 16.dp)) {
            Text(stringResource(R.string.page_of, pager.currentPage + 1, PAGES), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PrimaryButton(
            stringResource(if (last) R.string.get_started else R.string.next),
            { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        )
    }
}

@Composable
private fun IntroDrum(page: Int) {
    val lights = listOf(LugLight.GOOD, LugLight.GOOD, LugLight.LOW, LugLight.GOOD, LugLight.GOOD, LugLight.HIGH, LugLight.GOOD, LugLight.GOOD)
    DrumView(
        Modifier.widthIn(max = 300.dp).clearAndSetSemantics {},
        lugs = if (page == 1) lights.map { LugMark(it) } else emptyList(),
        needle = if (page == 0) 0.1f else null,
        showGauge = page == 0,
        glow = if (page == 2) 0.4f else 1f,
    ) {
        if (page == 0) StageNumeral("D3", 84.dp, color = MaterialTheme.colorScheme.primary)
    }
}

@Preview
@Composable
private fun IntroPreview() = PreviewFrame { OnboardingScreen({}) }

@Preview
@Composable
private fun IntroLugsPreview() = PreviewFrame(dark = false) { OnboardingScreen({}, 1) }
