package com.jodmdia.drumtuner.learn

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.Centered
import com.jodmdia.drumtuner.common.ListScreen
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.ScrollScreen
import com.jodmdia.drumtuner.core.ads.AdPlacement
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.ui.component.DrumView
import com.jodmdia.drumtuner.core.ui.component.LugLight
import com.jodmdia.drumtuner.core.ui.component.LugMark
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.StageIcon
import com.jodmdia.drumtuner.core.ui.component.StageNumeral
import com.jodmdia.drumtuner.engine.lug.starPattern
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jodmdia.drumtuner.core.ui.R as UiR

enum class LessonAction { TUNER, LUGS, KIT }

/** @param lit how many lugs of the star pattern the drawing lights up */
enum class Lesson(@StringRes val title: Int, @StringRes val summary: Int, @ArrayRes val steps: Int, val action: LessonAction, val lugs: Int, val lit: Int) {
    SEAT(R.string.lesson_seat_title, R.string.lesson_seat_summary, R.array.lesson_seat_steps, LessonAction.LUGS, 6, 0),
    FINGER(R.string.lesson_finger_title, R.string.lesson_finger_summary, R.array.lesson_finger_steps, LessonAction.LUGS, 6, 6),
    STAR(R.string.lesson_star_title, R.string.lesson_star_summary, R.array.lesson_star_steps, LessonAction.LUGS, 8, 4),
    HEADS(R.string.lesson_heads_title, R.string.lesson_heads_summary, R.array.lesson_heads_steps, LessonAction.KIT, 8, 8),
    MUFFLING(R.string.lesson_muffling_title, R.string.lesson_muffling_summary, R.array.lesson_muffling_steps, LessonAction.TUNER, 10, 10),
    READING(R.string.lesson_reading_title, R.string.lesson_reading_summary, R.array.lesson_reading_steps, LessonAction.TUNER, 0, 0),
}

@HiltViewModel
class LearnViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    val read = settings.settings.map { it.readLessons }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun markRead(lesson: Lesson) {
        viewModelScope.launch { settings.update { it.copy(readLessons = it.readLessons + lesson.name) } }
    }
}

@Composable
fun LearnRoute(onOpen: (Lesson) -> Unit, viewModel: LearnViewModel = hiltViewModel()) {
    val read by viewModel.read.collectAsStateWithLifecycle()
    LearnScreen(read, onOpen)
}

@Composable
fun LearnScreen(read: Set<String>, onOpen: (Lesson) -> Unit) {
    ListScreen(stringResource(R.string.learn_title)) {
        item { Text(stringResource(R.string.learn_intro), style = MaterialTheme.typography.bodyLarge) }
        Lesson.entries.forEachIndexed { index, lesson ->
            item(key = lesson.name) {
                Panel(onClick = { onOpen(lesson) }) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                        StageNumeral((index + 1).toString(), 40.dp, Modifier.clearAndSetSemantics {}, MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(lesson.title), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(lesson.summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (lesson.name in read) StageIcon(UiR.drawable.ic_check, description = stringResource(R.string.lesson_read))
                    }
                }
            }
            // The only native ad in the list.
            if (index == 2) item(key = "ad") { LocalAds.current.Native(AdPlacement.LEARN_LIST, Modifier) }
        }
    }
}

@Composable
fun LessonRouteScreen(lesson: Lesson, onBack: () -> Unit, onAction: (LessonAction) -> Unit, viewModel: LearnViewModel = hiltViewModel()) {
    LaunchedEffect(lesson) { viewModel.markRead(lesson) }
    LessonScreen(lesson, onBack, onAction)
}

@Composable
fun LessonScreen(lesson: Lesson, onBack: () -> Unit, onAction: (LessonAction) -> Unit) {
    ScrollScreen(stringResource(lesson.title), onBack = onBack) {
        Centered(Modifier.padding(top = 12.dp)) {
            val order = if (lesson.lugs == 0) emptyList() else starPattern(lesson.lugs).take(lesson.lit)
            DrumView(
                Modifier.widthIn(max = 280.dp).clearAndSetSemantics {},
                lugs = List(lesson.lugs) { LugMark(if (it in order) LugLight.LIT else LugLight.OFF) },
                needle = if (lesson.lugs == 0) 0.15f else null,
                showGauge = lesson.lugs == 0,
                numbered = lesson == Lesson.STAR,
            )
        }
        Text(stringResource(lesson.summary), style = MaterialTheme.typography.bodyLarge)
        stringArrayResource(lesson.steps).forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StageNumeral((index + 1).toString(), 26.dp, color = MaterialTheme.colorScheme.primary)
                Text(step, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
        PrimaryButton(
            stringResource(
                when (lesson.action) {
                    LessonAction.TUNER -> R.string.try_tuner
                    LessonAction.LUGS -> R.string.try_lugs
                    LessonAction.KIT -> R.string.try_kit
                },
            ),
            { onAction(lesson.action) },
            Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun LearnPreview() = PreviewFrame { LearnScreen(setOf(Lesson.SEAT.name)) {} }

@Preview(heightDp = 1100)
@Composable
private fun LessonPreview() = PreviewFrame(dark = false) { LessonScreen(Lesson.STAR, {}, {}) }
