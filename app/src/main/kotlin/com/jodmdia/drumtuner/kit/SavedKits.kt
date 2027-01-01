package com.jodmdia.drumtuner.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.audio.TonePlayer
import com.jodmdia.drumtuner.common.ConfirmDialog
import com.jodmdia.drumtuner.common.ListScreen
import com.jodmdia.drumtuner.common.LocalNoteDisplay
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.ScrollScreen
import com.jodmdia.drumtuner.common.cents
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.drumName
import com.jodmdia.drumtuner.common.formatDate
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.noteLabel
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.data.Kit
import com.jodmdia.drumtuner.core.data.KitRepository
import com.jodmdia.drumtuner.core.data.KitSlots
import com.jodmdia.drumtuner.core.data.KitWithDrums
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.EmptyState
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.SecondaryButton
import com.jodmdia.drumtuner.core.ui.component.SectionTitle
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.engine.kit.DriftState
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.LUG_COUNTS
import com.jodmdia.drumtuner.lugs.shareText
import com.jodmdia.drumtuner.nav.KitDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jodmdia.drumtuner.core.ui.R as UiR

@HiltViewModel
class SavedKitsViewModel @Inject constructor(kits: KitRepository) : ViewModel() {
    val kits = kits.kits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val slots = kits.slots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun SavedKitsRoute(onBack: () -> Unit, onPlan: () -> Unit, onOpen: (Long) -> Unit, viewModel: SavedKitsViewModel = hiltViewModel()) {
    val kits by viewModel.kits.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    SavedKitsScreen(kits, slots, onBack, onPlan, onOpen)
}

@Composable
fun SavedKitsScreen(kits: List<KitWithDrums>?, slots: KitSlots?, onBack: () -> Unit, onPlan: () -> Unit, onOpen: (Long) -> Unit) {
    ListScreen(stringResource(R.string.saved_kits), onBack = onBack) {
        if (kits == null) return@ListScreen
        if (kits.isEmpty()) item {
            EmptyState(stringResource(R.string.kits_empty), stringResource(R.string.kits_empty_detail)) {
                PrimaryButton(stringResource(R.string.plan_kit), onPlan)
            }
        }
        items(kits, key = { it.kit.id }) { kit ->
            Panel(onClick = { onOpen(kit.kit.id) }) {
                Text(kit.kit.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    pluralStringResource(R.plurals.drum_count, kit.drums.size, kit.drums.size),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val drifted = kit.drums.count { drum -> drum.drift.let { it != null && it.state != DriftState.STEADY } }
                if (drifted > 0) Text(pluralStringResource(R.plurals.drums_drifted, drifted, drifted), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (slots != null && kits.isNotEmpty()) item {
            Text(stringResource(R.string.slots_used, slots.used, slots.total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@HiltViewModel
class KitDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val kits: KitRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val id = handle.toRoute<KitDetailRoute>().id
    private val tones = TonePlayer(viewModelScope)

    data class State(val kit: KitWithDrums?)

    val state = kits.kit(id).map(::State).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val playing = tones.playing

    fun play(hz: Double) = tones.toggle(hz)
    fun stopTone() = tones.stop()

    /** Makes this drum the one that Tuner and Lugs work on. */
    fun activate(drum: Drum, then: () -> Unit) {
        viewModelScope.launch {
            settings.update { it.copy(activeDrumId = drum.id) }
            then()
        }
    }

    fun rename(name: String) {
        viewModelScope.launch { kits.rename(id, name) }
    }

    fun update(drum: Drum) {
        viewModelScope.launch { kits.updateDrum(drum) }
    }

    fun delete(then: () -> Unit) {
        viewModelScope.launch {
            kits.delete(id)
            then()
        }
    }

    override fun onCleared() = tones.stop()
}

data class KitDetailActions(
    val onBack: () -> Unit = {},
    val onTuner: (Drum) -> Unit = {},
    val onLugs: (Drum) -> Unit = {},
    val onPlay: (Double) -> Unit = {},
    val onUpdate: (Drum) -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
)

@Composable
fun KitDetailRouteScreen(onBack: () -> Unit, onTuner: () -> Unit, onLugs: () -> Unit, viewModel: KitDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by viewModel.playing.collectAsStateWithLifecycle()
    LifecycleStartEffect(Unit) { onStopOrDispose { viewModel.stopTone() } }
    val loaded = state ?: return
    val kit = loaded.kit
    if (kit == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    KitDetailScreen(
        kit, playing,
        KitDetailActions(
            onBack = onBack, onTuner = { viewModel.activate(it, onTuner) }, onLugs = { viewModel.activate(it, onLugs) },
            onPlay = viewModel::play, onUpdate = viewModel::update, onRename = viewModel::rename, onDelete = { viewModel.delete(onBack) },
        ),
    )
}

@Composable
fun KitDetailScreen(kit: KitWithDrums, playing: Double? = null, actions: KitDetailActions = KitDetailActions()) {
    val context = LocalContext.current
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val shared = shareableKit(kit)
    ScrollScreen(
        kit.kit.name, onBack = actions.onBack,
        actions = {
            StageIconButton(UiR.drawable.ic_share, stringResource(R.string.share), { shareText(context, shared) })
            StageIconButton(UiR.drawable.ic_edit, stringResource(R.string.rename_kit), { renaming = true })
            StageIconButton(UiR.drawable.ic_delete, stringResource(R.string.delete_kit), { deleting = true })
        },
    ) {
        Text(stringResource(R.string.kit_detail_intro), style = MaterialTheme.typography.bodyLarge)
        kit.drums.forEach { drum -> SavedDrumPanel(drum, playing, actions) { editing = drum.id } }
    }
    if (renaming) NameDialog(stringResource(R.string.rename_kit), kit.kit.name, { renaming = false }) {
        actions.onRename(it)
        renaming = false
    }
    if (deleting) ConfirmDialog(
        stringResource(R.string.delete_kit_title, kit.kit.name), stringResource(R.string.delete_kit_text), stringResource(R.string.delete),
        onConfirm = {
            deleting = false
            actions.onDelete()
        },
        onDismiss = { deleting = false },
    )
    editing?.let { id ->
        val drum = kit.drums.find { it.id == id }
        if (drum == null) editing = null else HeadsSheet(drum, actions.onUpdate) { editing = null }
    }
}

@Composable
private fun shareableKit(kit: KitWithDrums): String {
    val display = LocalNoteDisplay.current
    val lines = kit.drums.map { drum ->
        val pitch = drum.referenceHz?.let { "${noteLabel(it, display)}, ${hz(it)}" } ?: stringResource(R.string.no_pitch_yet)
        val heads = listOf(drum.batterHead, drum.resonantHead).filter { it.isNotBlank() }.joinToString(" / ")
        drumName(drum.type, drum.diameter) + ": " + pitch + if (heads.isEmpty()) "" else " ($heads)"
    }
    return (listOf(stringResource(R.string.share_kit, kit.kit.name)) + lines).joinToString("\n")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedDrumPanel(drum: Drum, playing: Double?, actions: KitDetailActions, onEdit: () -> Unit) {
    val display = LocalNoteDisplay.current
    val name = drumName(drum.type, drum.diameter)
    val reference = drum.referenceHz
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (reference != null) {
                val on = playing == reference
                StageIconButton(
                    if (on) UiR.drawable.ic_stop else UiR.drawable.ic_sound,
                    stringResource(if (on) R.string.stop_tone else R.string.play_tone, name, noteLabel(reference, display)),
                    { actions.onPlay(reference) },
                )
            }
            StageIconButton(UiR.drawable.ic_edit, stringResource(R.string.edit_drum, name), onEdit)
        }
        if (reference != null) {
            Text(
                stringResource(if (drum.savedHz != null) R.string.saved_pitch else R.string.planned_pitch, "${noteLabel(reference, display)}, ${hz(reference)}"),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        val drift = drum.drift
        val checkedAt = drum.checkedAt
        if (drift != null && checkedAt != null) {
            Text(
                when (drift.state) {
                    DriftState.STEADY -> stringResource(R.string.drift_steady)
                    DriftState.LOWER -> stringResource(R.string.drift_lower, cents(drift.cents))
                    DriftState.HIGHER -> stringResource(R.string.drift_higher, cents(drift.cents))
                },
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(R.string.checked_at, formatDate(checkedAt, currentLocale())), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val heads = listOf(drum.batterHead to R.string.batter_is, drum.resonantHead to R.string.resonant_is).filter { it.first.isNotBlank() }
        heads.forEach { (head, label) -> Text(stringResource(label, head), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(stringResource(R.string.check_pitch), { actions.onTuner(drum) }, icon = UiR.drawable.ic_tuner)
            SecondaryButton(stringResource(R.string.tune_lugs), { actions.onLugs(drum) }, icon = UiR.drawable.ic_lugs)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeadsSheet(drum: Drum, onUpdate: (Drum) -> Unit, onDismiss: () -> Unit) {
    var batter by rememberSaveable { mutableStateOf(drum.batterHead) }
    var resonant by rememberSaveable { mutableStateOf(drum.resonantHead) }
    var lugs by rememberSaveable { mutableStateOf(drum.lugCount) }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
            Arrangement.spacedBy(14.dp),
        ) {
            SectionTitle(drumName(drum.type, drum.diameter))
            OutlinedTextField(batter, { batter = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.batter_head_field)) }, singleLine = true)
            OutlinedTextField(resonant, { resonant = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.resonant_head_field)) }, singleLine = true)
            Text(stringResource(R.string.lug_count), style = MaterialTheme.typography.titleSmall)
            ChoiceRow(LUG_COUNTS, lugs, { lugs = it }) { it.toString() }
            PrimaryButton(
                stringResource(R.string.save),
                {
                    onUpdate(drum.copy(batterHead = batter.trim(), resonantHead = resonant.trim(), lugCount = lugs))
                    onDismiss()
                },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

internal val previewKit = KitWithDrums(
    Kit(1, "Studio", 0),
    listOf(
        Drum(1, 1, 0, DrumType.SNARE, 14.0, 10, "Coated, single ply", "Snare side, 3 mil", 196.0, 290.0, 435.0, savedHz = 198.4, savedAt = 1, checkedHz = 193.0, checkedAt = 1_798_800_000_000),
        Drum(2, 1, 1, DrumType.RACK_TOM, 12.0, 6, targetHz = 110.0, batterLugHz = 168.0, resonantLugHz = 212.0),
    ),
)

@Preview
@Composable
private fun SavedKitsPreview() = PreviewFrame { SavedKitsScreen(listOf(previewKit), KitSlots(1, 3), {}, {}, {}) }

@Preview(heightDp = 900)
@Composable
private fun KitDetailPreview() = PreviewFrame { KitDetailScreen(previewKit) }
