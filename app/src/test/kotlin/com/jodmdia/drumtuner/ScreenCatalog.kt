package com.jodmdia.drumtuner

import androidx.compose.runtime.Composable
import com.jodmdia.drumtuner.common.MicrophonePanelContent
import com.jodmdia.drumtuner.common.ScrollScreen
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.KitSlots
import com.jodmdia.drumtuner.engine.hit.RejectReason
import com.jodmdia.drumtuner.engine.lug.LugPhase
import com.jodmdia.drumtuner.engine.metronome.Tick
import com.jodmdia.drumtuner.kit.KitDetailScreen
import com.jodmdia.drumtuner.kit.PlannerScreen
import com.jodmdia.drumtuner.kit.PlannerUiState
import com.jodmdia.drumtuner.kit.SavedKitsScreen
import com.jodmdia.drumtuner.kit.previewKit
import com.jodmdia.drumtuner.learn.LearnScreen
import com.jodmdia.drumtuner.learn.Lesson
import com.jodmdia.drumtuner.learn.LessonScreen
import com.jodmdia.drumtuner.lugs.HistoryScreen
import com.jodmdia.drumtuner.lugs.LugsScreen
import com.jodmdia.drumtuner.lugs.previewLugs
import com.jodmdia.drumtuner.lugs.previewRounds
import com.jodmdia.drumtuner.metronome.MetronomeScreen
import com.jodmdia.drumtuner.metronome.MetronomeUiState
import com.jodmdia.drumtuner.nav.Tab
import com.jodmdia.drumtuner.nav.TabScaffold
import com.jodmdia.drumtuner.onboarding.OnboardingScreen
import com.jodmdia.drumtuner.settings.SettingsScreen
import com.jodmdia.drumtuner.tuner.TunerScreen
import com.jodmdia.drumtuner.tuner.TunerUiState
import com.jodmdia.drumtuner.tuner.previewTuner

private val doneLugs = previewLugs.copy(session = previewLugs.session.copy(phase = LugPhase.DONE, readings = List(8) { 250.0 + it * 0.3 }))

/** Every screen with sample state, shared by the screenshot and accessibility tests. */
val screens: Map<String, @Composable () -> Unit> = mapOf(
    "tuner" to { TabScaffold(Tab.TUNER, true, {}) { TunerScreen(previewTuner) } },
    "tuner_sharp" to { TabScaffold(Tab.TUNER, true, {}) { TunerScreen(previewTuner.copy(reading = previewTuner.reading!!.copy(frequencyHz = 185.0))) } },
    "tuner_empty" to { TabScaffold(Tab.TUNER, true, {}) { TunerScreen(TunerUiState(listening = true, rejection = RejectReason.UNCLEAR)) } },
    "tuner_large" to { TabScaffold(Tab.TUNER, false, {}) { TunerScreen(previewTuner, expanded = true) } },
    "tuner_kit_drum" to { TabScaffold(Tab.TUNER, true, {}) { TunerScreen(previewTuner.copy(drum = previewKit.drums[1])) } },
    "microphone" to { ScrollScreen("") { MicrophonePanelContent(false, {}) } },
    "lugs" to { TabScaffold(Tab.LUGS, true, {}) { LugsScreen(previewLugs) } },
    "lugs_done" to { TabScaffold(Tab.LUGS, true, {}) { LugsScreen(doneLugs) } },
    "lugs_large" to { TabScaffold(Tab.LUGS, false, {}) { LugsScreen(previewLugs, expanded = true) } },
    "kit" to { TabScaffold(Tab.KIT, true, {}) { PlannerScreen(PlannerUiState()) } },
    "saved_kits" to { SavedKitsScreen(listOf(previewKit), KitSlots(1, 3), {}, {}, {}) },
    "kit_detail" to { KitDetailScreen(previewKit) },
    "history" to { HistoryScreen(previewRounds, {}, {}) },
    "learn" to { TabScaffold(Tab.LEARN, true, {}) { LearnScreen(setOf(Lesson.SEAT.name)) {} } },
    "lesson" to { LessonScreen(Lesson.STAR, {}, {}) },
    "metronome" to { TabScaffold(Tab.METRONOME, true, {}) { MetronomeScreen(MetronomeUiState(playing = true, tick = Tick(0, 1, 0))) } },
    "settings" to { SettingsScreen(AppSettings(), privacyOptions = true) },
    "onboarding" to { OnboardingScreen({}, 1) },
)
