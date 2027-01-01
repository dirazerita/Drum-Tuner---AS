package com.jodmdia.drumtuner.kit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.audio.TonePlayer
import com.jodmdia.drumtuner.common.CoreAction
import com.jodmdia.drumtuner.common.CoreActions
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.data.Drum
import com.jodmdia.drumtuner.core.data.KitRepository
import com.jodmdia.drumtuner.core.data.KitSlots
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.engine.kit.DrumTarget
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Feel
import com.jodmdia.drumtuner.engine.kit.HeadRelation
import com.jodmdia.drumtuner.engine.kit.KitApproach
import com.jodmdia.drumtuner.engine.kit.KitPlanner
import com.jodmdia.drumtuner.engine.kit.PlannedDrum
import com.jodmdia.drumtuner.engine.kit.TomInterval
import com.jodmdia.drumtuner.engine.kit.typicalLugCount
import com.jodmdia.drumtuner.engine.note.Note
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
data class PlannerDrum(val type: DrumType, val diameter: Int)

/** What the user chose. Everything else on the screen follows from it. */
@Serializable
data class PlannerInput(
    val drums: List<PlannerDrum> = listOf(
        PlannerDrum(DrumType.KICK, 22), PlannerDrum(DrumType.SNARE, 14), PlannerDrum(DrumType.RACK_TOM, 10),
        PlannerDrum(DrumType.RACK_TOM, 12), PlannerDrum(DrumType.FLOOR_TOM, 16),
    ),
    val byInterval: Boolean = true,
    val interval: TomInterval = TomInterval.PERFECT_FOURTH,
    val feel: Feel = Feel.MEDIUM,
    val relation: HeadRelation = HeadRelation.RESONANT_HIGHER,
    /** Moves the lowest tom away from the suggested note. */
    val anchorShift: Int = 0,
) {
    fun plan(a4: Double): List<DrumTarget> {
        val planned = drums.map { PlannedDrum(it.type, it.diameter.toDouble()) }
        val approach = if (byInterval) {
            val lowest = planned.filter { it.type == DrumType.RACK_TOM || it.type == DrumType.FLOOR_TOM }.maxByOrNull { it.diameterInches }
            val anchor: Note? = lowest?.let { KitPlanner.suggested(it, feel, a4).transpose(anchorShift) }
            KitApproach.ByInterval(interval, anchor, feel)
        } else {
            KitApproach.ByFeel(feel)
        }
        return KitPlanner.plan(planned, approach, relation, a4)
    }
}

data class PlannerUiState(
    val input: PlannerInput = PlannerInput(),
    val targets: List<DrumTarget> = PlannerInput().plan(440.0),
    val slots: KitSlots = KitSlots(0, 3),
    val playing: Double? = null,
    val savedKitId: Long? = null,
)

const val MAX_DRUMS = 10

@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    settings: SettingsRepository,
    private val kits: KitRepository,
    private val ads: AdsManager,
    private val coreActions: CoreActions,
) : ViewModel() {
    private val input = MutableStateFlow(
        handle.get<String>(KEY)?.let { runCatching { Json.decodeFromString<PlannerInput>(it) }.getOrNull() } ?: PlannerInput(),
    )
    private val saved = MutableStateFlow<Long?>(null)
    private val tones = TonePlayer(viewModelScope)

    val state: StateFlow<PlannerUiState> = combine(input, settings.settings, kits.slots, tones.playing, saved) { input, settings, slots, playing, saved ->
        PlannerUiState(input, input.plan(settings.a4.toDouble()), slots, playing, saved)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlannerUiState(input.value, input.value.plan(440.0)))

    fun change(edit: (PlannerInput) -> PlannerInput) {
        input.update(edit)
        saved.value = null
        handle[KEY] = Json.encodeToString(input.value)
    }

    fun play(hz: Double) = tones.toggle(hz)
    fun stopTone() = tones.stop()

    fun save(name: String) {
        val targets = state.value.targets
        viewModelScope.launch {
            val id = kits.save(
                name,
                targets.map {
                    Drum(
                        type = it.drum.type, diameter = it.drum.diameterInches,
                        lugCount = typicalLugCount(it.drum.type, it.drum.diameterInches),
                        targetHz = it.pitchHz, batterLugHz = it.batterLugHz, resonantLugHz = it.resonantLugHz,
                    )
                },
            )
            if (id != null) {
                saved.value = id
                coreActions.done(CoreAction.KIT_SAVED)
            }
        }
    }

    /** Trying to save one kit too many is a deliberate act, so it counts before the offer appears. */
    fun onSlotsFull() = ads.recordAction()

    fun unlockSlots() {
        viewModelScope.launch { kits.unlockSlots() }
    }

    override fun onCleared() = tones.stop()

    private companion object {
        const val KEY = "planner"
    }
}
