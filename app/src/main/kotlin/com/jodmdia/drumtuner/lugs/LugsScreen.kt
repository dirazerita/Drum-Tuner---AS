package com.jodmdia.drumtuner.lugs

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.KeepScreenOn
import com.jodmdia.drumtuner.common.ListeningEffect
import com.jodmdia.drumtuner.common.MicrophonePanel
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.cents
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.drumName
import com.jodmdia.drumtuner.common.formatHz
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.label
import com.jodmdia.drumtuner.common.spread
import com.jodmdia.drumtuner.core.ads.AdPlacement
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.DrumView
import com.jodmdia.drumtuner.core.ui.component.LugLight
import com.jodmdia.drumtuner.core.ui.component.LugMark
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.SectionTitle
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import com.jodmdia.drumtuner.engine.kit.LUG_COUNTS
import com.jodmdia.drumtuner.engine.kit.diameterChoices
import com.jodmdia.drumtuner.engine.lug.LastLugHit
import com.jodmdia.drumtuner.engine.lug.LugAdvice
import com.jodmdia.drumtuner.engine.lug.LugPhase
import com.jodmdia.drumtuner.engine.lug.LugSession
import com.jodmdia.drumtuner.tuner.HandsFreeBar
import com.jodmdia.drumtuner.tuner.StatusLine
import com.jodmdia.drumtuner.core.ui.R as UiR

data class LugsActions(
    val onGranted: (Boolean) -> Unit = {},
    val onPause: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSelect: (Int) -> Unit = {},
    val onSkip: () -> Unit = {},
    val onFinish: () -> Unit = {},
    val onMeasureAgain: () -> Unit = {},
    val onRestart: () -> Unit = {},
    val onNewMode: () -> Unit = {},
    val onTarget: (Double?) -> Unit = {},
    val onLugCount: (Int) -> Unit = {},
    val onHead: (Head) -> Unit = {},
    val onDrum: (DrumType, Int) -> Unit = { _, _ -> },
    val onVoice: (Boolean) -> Unit = {},
    val onSave: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onExpand: (Boolean) -> Unit = {},
)

@Composable
fun LugsRoute(
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    onHistory: () -> Unit,
    onTaskFinished: () -> Unit,
    viewModel: LugsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prompt by viewModel.prompt.collectAsStateWithLifecycle()
    val ads = LocalAds.current
    val activity = LocalActivity.current
    ListeningEffect(viewModel::onVisible, viewModel::onGranted)
    KeepScreenOn(state.keepScreenOn && state.listening)
    BackHandler(expanded) { onExpand(false) }

    prompt?.let {
        val text = spokenInstruction(it.session)
        LaunchedEffect(it.id) { viewModel.say(text) }
    }

    LugsScreen(
        state,
        expanded,
        LugsActions(
            onGranted = viewModel::onGranted, onPause = viewModel::togglePause, onRetry = viewModel::retryMicrophone,
            onSelect = viewModel::select, onSkip = viewModel::skip, onFinish = viewModel::finish,
            onMeasureAgain = viewModel::measureAgain, onRestart = viewModel::restart, onNewMode = viewModel::acceptNewMode,
            onTarget = viewModel::setTarget, onLugCount = viewModel::setLugCount, onHead = viewModel::setHead,
            onDrum = viewModel::setDrum, onVoice = viewModel::setVoice,
            onSave = {
                viewModel.save {
                    onExpand(false)
                    if (activity != null) ads.showInterstitial(activity, AdPlacement.ROUND_SAVED, onTaskFinished)
                }
            },
            onHistory = onHistory, onExpand = onExpand,
        ),
    )
}

@Composable
private fun spokenInstruction(session: LugSession): String {
    val last = session.last
    val lug = session.currentLug?.plus(1)
    val done = stringResource(R.string.voice_done)
    val verdict = when (last?.advice) {
        LugAdvice.TIGHTEN -> stringResource(R.string.voice_tighten)
        LugAdvice.LOOSEN -> stringResource(R.string.voice_loosen)
        LugAdvice.GOOD -> stringResource(R.string.voice_good)
        LugAdvice.HIT_AGAIN -> stringResource(R.string.voice_again)
        null -> ""
    }
    val next = if (lug == null) "" else stringResource(R.string.voice_lug, lug)
    return when {
        session.phase == LugPhase.DONE -> done
        // While a lug stays active the verdict is the instruction; otherwise the next lug is.
        last != null && last.lug == session.currentLug -> verdict
        else -> listOf(verdict, next).filter { it.isNotEmpty() }.joinToString(" ")
    }
}

@Composable
fun LugsScreen(state: LugsUiState, expanded: Boolean = false, actions: LugsActions = LugsActions()) {
    if (expanded) return LargeLugs(state, actions)
    var choosing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            val name = drumName(state.drumType, state.diameter)
            val setup = stringResource(R.string.lugs_setup, name, state.session.lugCount)
            Box(Modifier.weight(1f)) { SecondaryButton(setup, { choosing = true }, icon = UiR.drawable.ic_drum) }
            StageIconButton(UiR.drawable.ic_expand, stringResource(R.string.large_display), { actions.onExpand(true) })
            StageIconButton(UiR.drawable.ic_history, stringResource(R.string.history), actions.onHistory)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val wide = maxWidth > maxHeight && maxWidth > 560.dp
            if (wide) {
                Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.spacedBy(28.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().padding(bottom = 8.dp), Alignment.Center) { LugDrum(state, actions) }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    ) { LugDetails(state, actions) }
                }
            } else {
                val drumHeight = (maxHeight - 230.dp).coerceIn(250.dp, 540.dp)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterHorizontally,
                ) {
                    LugDrum(state, actions, Modifier.heightIn(max = drumHeight))
                    Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(12.dp)) { LugDetails(state, actions) }
                }
            }
        }
        LocalAds.current.Banner(AdPlacement.LUGS, Modifier)
    }
    if (choosing) LugSetupSheet(state, actions) { choosing = false }
}

@Composable
private fun lugMarks(session: LugSession): List<LugMark> = List(session.lugCount) { lug ->
    val offset = session.offsetCents(lug)
    val value = session.readings[lug]
    val light = when {
        offset == null -> LugLight.OFF
        session.isGood(lug) -> LugLight.GOOD
        offset < 0 -> LugLight.LOW
        else -> LugLight.HIGH
    }
    val verdict = stringResource(
        when (light) {
            LugLight.GOOD, LugLight.LIT -> R.string.advice_good
            LugLight.LOW -> R.string.advice_tighten
            LugLight.HIGH -> R.string.advice_loosen
            LugLight.OFF -> R.string.not_measured
        },
    )
    val name = stringResource(R.string.lug_number, lug + 1)
    LugMark(light, if (value == null || offset == null) "$name, $verdict" else "$name, ${hz(value)}, ${cents(offset)}, $verdict")
}

@Composable
private fun LugDrum(state: LugsUiState, actions: LugsActions, modifier: Modifier = Modifier) {
    val session = state.session
    DrumView(
        modifier,
        lugs = lugMarks(session),
        activeLug = session.currentLug,
        strike = state.strike,
        strikeAtLug = state.strikeLug,
        glow = if (state.listening) 0.7f + 0.3f * state.level else 0.35f,
        numbered = true,
        onLugClick = actions.onSelect,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val current = session.currentLug
            Column(
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (current == null) {
                    val spread = session.spreadNow
                    Icon(painterResource(UiR.drawable.ic_check), null, Modifier.size(side * 0.24f), MaterialTheme.colorScheme.primary)
                    if (spread != null) {
                        StageNumeral(spread(spread), side * 0.24f)
                        Text(stringResource(R.string.between_lugs), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                } else {
                    val last = session.last
                    val staying = last != null && last.lug == current
                    Text(
                        stringResource(if (session.phase == LugPhase.ADJUST && staying) adviceLabel(last!!.advice) else R.string.hit_near_lug),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (staying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StageNumeral((current + 1).toString(), side * 0.5f)
                        if (session.phase == LugPhase.ADJUST && staying) {
                            adviceIcon(last!!.advice)?.let { Icon(painterResource(it), null, Modifier.size(side * 0.3f), MaterialTheme.colorScheme.primary) }
                        }
                    }
                    if (staying) Text(cents(last!!.offsetCents), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

private fun adviceLabel(advice: LugAdvice): Int = when (advice) {
    LugAdvice.TIGHTEN -> R.string.advice_tighten
    LugAdvice.LOOSEN -> R.string.advice_loosen
    LugAdvice.GOOD -> R.string.advice_good
    LugAdvice.HIT_AGAIN -> R.string.advice_again
}

private fun adviceIcon(advice: LugAdvice): Int? = when (advice) {
    LugAdvice.TIGHTEN -> UiR.drawable.ic_tighten
    LugAdvice.LOOSEN -> UiR.drawable.ic_loosen
    LugAdvice.GOOD -> UiR.drawable.ic_check
    LugAdvice.HIT_AGAIN -> UiR.drawable.ic_repeat
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.LugDetails(state: LugsUiState, actions: LugsActions) {
    val session = state.session
    if (!state.granted) {
        MicrophonePanel(actions.onGranted)
        return
    }
    if (session.phase == LugPhase.DONE) {
        LugSummary(state, actions)
        return
    }
    when {
        state.modeJump -> Panel {
            Text(stringResource(R.string.mode_jump), style = MaterialTheme.typography.bodyLarge)
            SecondaryButton(stringResource(R.string.mode_jump_accept), actions.onNewMode)
        }
        state.problem != null || state.rejection != null -> StatusLine(state.rejection, state.problem, null, false, actions.onRetry)
        else -> LastLug(session)
    }
    session.spreadNow?.let { now ->
        Text(stringResource(R.string.spread_line, spread(session.spreadBefore ?: now), spread(now)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(stringResource(R.string.skip), actions.onSkip, icon = UiR.drawable.ic_skip)
        SecondaryButton(
            stringResource(if (state.paused) R.string.resume_mic else R.string.pause_mic), actions.onPause,
            icon = if (state.paused) UiR.drawable.ic_mic else UiR.drawable.ic_mic_off,
        )
        SecondaryButton(stringResource(R.string.start_over), actions.onRestart, icon = UiR.drawable.ic_repeat, enabled = session.measured > 0)
        if (session.measured == session.lugCount) SecondaryButton(stringResource(R.string.finish_round), actions.onFinish, icon = UiR.drawable.ic_check)
    }
}

/** What the last hit said, or what this round is about while nothing was hit yet. */
@Composable
private fun LastLug(session: LugSession) {
    val last = session.last
    Column(Modifier.fillMaxWidth().heightIn(min = 52.dp), Arrangement.spacedBy(2.dp)) {
        if (last == null) {
            Text(stringResource(if (session.round == 1) R.string.measure_intro else R.string.measure_again_intro), style = MaterialTheme.typography.bodyLarge)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                adviceIcon(last.advice)?.let { Icon(painterResource(it), null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary) }
                Text(stringResource(R.string.last_lug, last.lug + 1, stringResource(adviceLabel(last.advice))), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(R.string.last_lug_values, hz(last.frequencyHz), cents(last.offsetCents)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (session.phase == LugPhase.ADJUST && last.lug != session.currentLug) {
                Text(stringResource(R.string.adjust_intro), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LugSummary(state: LugsUiState, actions: LugsActions) {
    val session = state.session
    val now = session.spreadNow ?: return
    val before = session.spreadBefore ?: now
    Panel {
        SectionTitle(stringResource(R.string.round_done))
        EvennessRow(before, now)
        session.goalHz?.let { Text(stringResource(R.string.round_goal, hz(it)), style = MaterialTheme.typography.bodyLarge) }
        if (state.saved) {
            Text(stringResource(R.string.round_saved), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        } else {
            PrimaryButton(stringResource(R.string.save_round), actions.onSave, Modifier.fillMaxWidth(), UiR.drawable.ic_save)
        }
        SecondaryButton(stringResource(R.string.check_again), actions.onMeasureAgain, Modifier.fillMaxWidth(), UiR.drawable.ic_repeat)
        SecondaryButton(stringResource(R.string.next_drum), actions.onRestart, Modifier.fillMaxWidth(), UiR.drawable.ic_drum)
    }
}

@Composable
internal fun EvennessRow(before: Double, after: Double) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp)) {
        for ((label, value) in listOf(R.string.before to before, R.string.after to after)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StageNumeral(spread(value), 34.dp, color = if (label == R.string.after) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun LargeLugs(state: LugsUiState, actions: LugsActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val side: @Composable () -> Unit = {
            Column(Modifier.padding(20.dp).widthIn(max = 420.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                LugDetails(state, actions)
                HandsFreeBar(state.voice, actions.onVoice) { actions.onExpand(false) }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.3f).fillMaxHeight().padding(12.dp), Alignment.Center) { LugDrum(state, actions) }
                Box(Modifier.weight(1f)) { side() }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp), Alignment.Center) { LugDrum(state, actions) }
                side()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LugSetupSheet(state: LugsUiState, actions: LugsActions, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LugSetupContent(state, actions, onDismiss)
    }
}

@Composable
private fun LugSetupContent(state: LugsUiState, actions: LugsActions, onDone: () -> Unit) {
    val locale = currentLocale()
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
        Arrangement.spacedBy(14.dp),
    ) {
        SectionTitle(stringResource(R.string.choose_drum))
        ChoiceRow(DrumType.entries, state.drumType, { type -> actions.onDrum(type, if (type == DrumType.KICK) 22 else if (type == DrumType.SNARE) 14 else if (type == DrumType.FLOOR_TOM) 16 else 12) }) {
            stringResource(it.label)
        }
        Text(stringResource(R.string.diameter), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(diameterChoices(state.drumType), state.diameter.toInt(), { actions.onDrum(state.drumType, it) }) { stringResource(R.string.inches, it) }
        Text(stringResource(R.string.lug_count), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(LUG_COUNTS, state.session.lugCount, actions.onLugCount) { it.toString() }
        Text(stringResource(R.string.head), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(Head.entries, state.head, actions.onHead) { stringResource(it.label) }
        SectionTitle(stringResource(R.string.lug_target))
        Text(stringResource(R.string.lug_target_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var text by rememberSaveable(state.session.targetHz) { mutableStateOf(state.session.targetHz?.let { formatHz(it, locale) }.orEmpty()) }
        val value = text.trim().replace(',', '.').toDoubleOrNull()
        val valid = text.isBlank() || (value != null && value in 30.0..800.0)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(6) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lug_target_field)) },
            isError = !valid,
            supportingText = if (valid) null else ({ Text(stringResource(R.string.lug_target_error)) }),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )
        PrimaryButton(
            stringResource(R.string.done),
            {
                val target = if (text.isBlank()) null else value
                if (target != state.session.targetHz) actions.onTarget(target)
                onDone()
            },
            Modifier.fillMaxWidth(),
            enabled = valid,
        )
    }
}

internal val previewLugs = LugsUiState(
    listening = true,
    session = LugSession(
        lugCount = 8,
        phase = LugPhase.ADJUST,
        queue = listOf(2, 5),
        readings = listOf(251.0, 249.0, 243.0, 250.2, 250.9, 258.0, 251.1, 249.5),
        before = listOf(251.0, 249.0, 238.0, 250.2, 250.9, 258.0, 251.1, 249.5),
        referenceHz = 250.3,
        last = LastLugHit(2, 243.0, -51.2, LugAdvice.TIGHTEN),
    ),
    level = 0.3f,
)

@Preview(heightDp = 820)
@Composable
private fun LugsPreview() = PreviewFrame { LugsScreen(previewLugs) }

@Preview(heightDp = 820)
@Composable
private fun LugsDonePreview() = PreviewFrame(dark = false) {
    LugsScreen(previewLugs.copy(session = previewLugs.session.copy(phase = LugPhase.DONE, readings = List(8) { 250.0 + it * 0.3 })))
}

@Preview(heightDp = 1000)
@Composable
private fun LugSetupPreview() = PreviewFrame { LugSetupContent(previewLugs, LugsActions()) {} }
