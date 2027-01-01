package com.jodmdia.drumtuner.kit

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.LocalNoteDisplay
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.ScrollScreen
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.drumName
import com.jodmdia.drumtuner.common.formatSigned
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.label
import com.jodmdia.drumtuner.common.noteLabel
import com.jodmdia.drumtuner.common.rememberSheetState
import com.jodmdia.drumtuner.core.ads.AdPlacement
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.data.FREE_KIT_SLOTS
import com.jodmdia.drumtuner.core.data.SLOTS_PER_REWARD
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.SectionTitle
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import com.jodmdia.drumtuner.engine.kit.DrumTarget
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Feel
import com.jodmdia.drumtuner.engine.kit.HeadRelation
import com.jodmdia.drumtuner.engine.kit.TomInterval
import com.jodmdia.drumtuner.engine.kit.diameterChoices
import com.jodmdia.drumtuner.core.ui.R as UiR

data class PlannerActions(
    val onChange: ((PlannerInput) -> PlannerInput) -> Unit = {},
    val onPlay: (Double) -> Unit = {},
    val onSave: (String) -> Unit = {},
    val onSlotsFull: () -> Unit = {},
    val onWatchAd: () -> Unit = {},
    val onSavedKits: () -> Unit = {},
    val onOpenKit: (Long) -> Unit = {},
)

@Composable
fun PlannerRoute(onSavedKits: () -> Unit, onOpenKit: (Long) -> Unit, viewModel: PlannerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ads = LocalAds.current
    val activity = LocalActivity.current
    val rewardReady by ads.rewardedReady.collectAsStateWithLifecycle()
    LifecycleStartEffect(Unit) { onStopOrDispose { viewModel.stopTone() } }
    PlannerScreen(
        state, rewardReady,
        PlannerActions(
            onChange = viewModel::change, onPlay = viewModel::play, onSave = viewModel::save, onSlotsFull = viewModel::onSlotsFull,
            onWatchAd = { if (activity != null) ads.showRewarded(activity, AdPlacement.KIT_SLOTS, viewModel::unlockSlots) {} },
            onSavedKits = onSavedKits, onOpenKit = onOpenKit,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(state: PlannerUiState, rewardReady: Boolean = false, actions: PlannerActions = PlannerActions()) {
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var full by rememberSaveable { mutableStateOf(false) }
    val input = state.input
    ScrollScreen(
        stringResource(R.string.kit_title),
        actions = {
            // With very large text the button and the title do not fit side by side.
            if (LocalDensity.current.fontScale > 1.3f) {
                StageIconButton(UiR.drawable.ic_save, stringResource(R.string.saved_kits), actions.onSavedKits)
            } else {
                SecondaryButton(stringResource(R.string.saved_kits), actions.onSavedKits, icon = UiR.drawable.ic_save)
            }
        },
    ) {
        Text(stringResource(R.string.kit_intro), style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(listOf(true, false), input.byInterval, { value -> actions.onChange { it.copy(byInterval = value) } }) {
            stringResource(if (it) R.string.by_interval else R.string.by_feel)
        }
        if (input.byInterval) {
            Text(stringResource(R.string.interval_between_toms), style = MaterialTheme.typography.titleSmall)
            ChoiceRow(TomInterval.entries, input.interval, { value -> actions.onChange { it.copy(interval = value) } }) { stringResource(it.label) }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.lowest_tom), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.semitones_from_suggestion, formatSigned(input.anchorShift.toDouble(), currentLocale())),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StageIconButton(UiR.drawable.ic_minus, stringResource(R.string.semitone_down), { actions.onChange { it.copy(anchorShift = it.anchorShift - 1) } }, enabled = input.anchorShift > -7)
                StageIconButton(UiR.drawable.ic_add, stringResource(R.string.semitone_up), { actions.onChange { it.copy(anchorShift = it.anchorShift + 1) } }, enabled = input.anchorShift < 7)
            }
        } else {
            ChoiceRow(Feel.entries, input.feel, { value -> actions.onChange { it.copy(feel = value) } }) { stringResource(it.label) }
        }
        Text(stringResource(R.string.head_relation), style = MaterialTheme.typography.titleSmall)
        ChoiceRow(HeadRelation.entries, input.relation, { value -> actions.onChange { it.copy(relation = value) } }) { stringResource(it.label) }
        Text(stringResource(R.string.starting_points), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        state.targets.forEachIndexed { index, target ->
            TargetPanel(target, state.playing == target.pitchHz, { actions.onPlay(target.pitchHz) }, { editing = index })
        }
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Arrangement.spacedBy(12.dp)) {
            SecondaryButton(
                stringResource(R.string.add_drum),
                { actions.onChange { it.copy(drums = it.drums + PlannerDrum(DrumType.RACK_TOM, 13)) } },
                icon = UiR.drawable.ic_add, enabled = input.drums.size < MAX_DRUMS,
            )
            if (state.savedKitId == null) {
                PrimaryButton(
                    stringResource(R.string.save_kit),
                    {
                        if (state.slots.isFull) {
                            actions.onSlotsFull()
                            full = true
                        } else {
                            naming = true
                        }
                    },
                    icon = UiR.drawable.ic_save, enabled = input.drums.isNotEmpty(),
                )
            } else {
                PrimaryButton(stringResource(R.string.open_saved_kit), { actions.onOpenKit(state.savedKitId) }, icon = UiR.drawable.ic_check)
            }
        }
    }

    editing?.let { index ->
        val drum = input.drums.getOrNull(index)
        if (drum == null) editing = null else {
            DrumEditSheet(
                drum, canRemove = input.drums.size > 1,
                onChange = { next -> actions.onChange { it.copy(drums = it.drums.toMutableList().also { list -> list[index] = next }) } },
                onRemove = {
                    actions.onChange { it.copy(drums = it.drums.filterIndexed { i, _ -> i != index }) }
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }
    }
    if (naming) {
        NameDialog(stringResource(R.string.save_kit), "", onDismiss = { naming = false }) {
            actions.onSave(it)
            naming = false
        }
    }
    if (full) {
        SlotsDialog(state.slots.total, rewardReady, onDismiss = { full = false }) {
            full = false
            actions.onWatchAd()
        }
    }
}

@Composable
private fun TargetPanel(target: DrumTarget, playing: Boolean, onPlay: () -> Unit, onEdit: () -> Unit) {
    val name = drumName(target.drum.type, target.drum.diameterInches)
    val note = noteLabel(target.note, LocalNoteDisplay.current)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            StageIconButton(
                if (playing) UiR.drawable.ic_stop else UiR.drawable.ic_sound,
                stringResource(if (playing) R.string.stop_tone else R.string.play_tone, name, note), onPlay,
            )
            StageIconButton(UiR.drawable.ic_edit, stringResource(R.string.edit_drum, name), onEdit)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            StageNumeral(note, 40.dp, color = MaterialTheme.colorScheme.primary)
            StageNumeral(hz(target.pitchHz), 26.dp)
        }
        Text(
            stringResource(R.string.head_targets, hz(target.batterLugHz), hz(target.resonantLugHz)),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (target.unusualForSize) Text(stringResource(R.string.unusual_pitch), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrumEditSheet(drum: PlannerDrum, canRemove: Boolean, onChange: (PlannerDrum) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberSheetState()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
            Arrangement.spacedBy(14.dp),
        ) {
            SectionTitle(stringResource(R.string.choose_drum))
            ChoiceRow(DrumType.entries, drum.type, { type -> onChange(PlannerDrum(type, diameterChoices(type).minBy { kotlin.math.abs(it - drum.diameter) })) }) { stringResource(it.label) }
            Text(stringResource(R.string.diameter), style = MaterialTheme.typography.titleSmall)
            ChoiceRow(diameterChoices(drum.type), drum.diameter, { onChange(drum.copy(diameter = it)) }) { stringResource(R.string.inches, it) }
            if (canRemove) SecondaryButton(stringResource(R.string.remove_drum), onRemove, icon = UiR.drawable.ic_delete)
            PrimaryButton(stringResource(R.string.done), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ onDone(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        // A tap beside the field must not throw away the typed name.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            // Inside the dialog, because the field has to exist before it can take the focus.
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                name, { name = it.take(40) }, Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.kit_name)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
    )
}

/** Says exactly what the ad gives and that nothing is lost without it. */
@Composable
internal fun SlotsDialog(total: Int, rewardReady: Boolean, onDismiss: () -> Unit, onWatch: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onWatch, enabled = rewardReady) { Text(stringResource(R.string.watch_ad)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.not_now)) } },
        title = { Text(stringResource(R.string.slots_full_title, total)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.slots_full_text, SLOTS_PER_REWARD))
                if (!rewardReady) Text(stringResource(R.string.ad_not_ready))
            }
        },
    )
}

internal val TomInterval.label: Int
    get() = when (this) {
        TomInterval.MAJOR_SECOND -> R.string.interval_major_second
        TomInterval.MINOR_THIRD -> R.string.interval_minor_third
        TomInterval.MAJOR_THIRD -> R.string.interval_major_third
        TomInterval.PERFECT_FOURTH -> R.string.interval_perfect_fourth
        TomInterval.PERFECT_FIFTH -> R.string.interval_perfect_fifth
    }

internal val Feel.label: Int
    get() = when (this) {
        Feel.LOW -> R.string.feel_low
        Feel.MEDIUM -> R.string.feel_medium
        Feel.HIGH -> R.string.feel_high
    }

internal val HeadRelation.label: Int
    get() = when (this) {
        HeadRelation.RESONANT_LOWER -> R.string.relation_lower
        HeadRelation.EQUAL -> R.string.relation_equal
        HeadRelation.RESONANT_HIGHER -> R.string.relation_higher
    }

@Preview(heightDp = 1400)
@Composable
private fun PlannerPreview() = PreviewFrame { PlannerScreen(PlannerUiState()) }

@Preview
@Composable
private fun SlotsPreview() = PreviewFrame { SlotsDialog(FREE_KIT_SLOTS, true, {}, {}) }
