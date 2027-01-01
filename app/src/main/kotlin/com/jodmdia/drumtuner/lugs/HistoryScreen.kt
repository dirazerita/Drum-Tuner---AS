package com.jodmdia.drumtuner.lugs

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.ConfirmDialog
import com.jodmdia.drumtuner.common.ListScreen
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.drumName
import com.jodmdia.drumtuner.common.formatDate
import com.jodmdia.drumtuner.common.formatHz
import com.jodmdia.drumtuner.common.hz
import com.jodmdia.drumtuner.common.label
import com.jodmdia.drumtuner.common.spread
import com.jodmdia.drumtuner.core.data.LugRound
import com.jodmdia.drumtuner.core.data.LugRoundRepository
import com.jodmdia.drumtuner.core.ui.component.EmptyState
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.engine.kit.DrumType
import com.jodmdia.drumtuner.engine.kit.Head
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jodmdia.drumtuner.core.ui.R as UiR

@HiltViewModel
class HistoryViewModel @Inject constructor(private val rounds: LugRoundRepository) : ViewModel() {
    /** Null until the first load, so that the empty text never flashes. */
    val state = rounds.rounds.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(id: Long) {
        viewModelScope.launch { rounds.delete(id) }
    }
}

@Composable
fun HistoryRoute(onBack: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val rounds by viewModel.state.collectAsStateWithLifecycle()
    HistoryScreen(rounds, onBack, viewModel::delete)
}

@Composable
fun HistoryScreen(rounds: List<LugRound>?, onBack: () -> Unit, onDelete: (Long) -> Unit) {
    val context = LocalContext.current
    val locale = currentLocale()
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    ListScreen(stringResource(R.string.history), onBack = onBack) {
        if (rounds == null) return@ListScreen
        if (rounds.isEmpty()) item { EmptyState(stringResource(R.string.history_empty), stringResource(R.string.history_empty_detail)) }
        items(rounds, key = { it.id }) { round ->
            val name = drumName(round.type, round.diameter)
            val head = stringResource(round.head.label)
            val change = stringResource(R.string.spread_line, spread(round.spreadBefore), spread(round.spreadAfter))
            val date = formatDate(round.takenAt, locale)
            val shared = stringResource(
                R.string.share_round, name, head, date, hz(round.goalHz), change,
                round.after.joinToString(" · ") { formatHz(it, locale) },
            )
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$name · $head", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    StageIconButton(UiR.drawable.ic_share, stringResource(R.string.share), { shareText(context, shared) })
                    StageIconButton(UiR.drawable.ic_delete, stringResource(R.string.delete), { deleting = round.id })
                }
                Text(change, style = MaterialTheme.typography.bodyLarge)
                Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    deleting?.let { id ->
        ConfirmDialog(
            stringResource(R.string.delete_round_title), stringResource(R.string.delete_round_text), stringResource(R.string.delete),
            onConfirm = {
                onDelete(id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

internal val previewRounds = listOf(
    LugRound(1, null, DrumType.RACK_TOM, 12.0, Head.BATTER, 1_798_800_000_000, 250.0, listOf(238.0, 258.0), listOf(249.5, 251.0)),
    LugRound(2, null, DrumType.SNARE, 14.0, Head.RESONANT, 1_798_600_000_000, 330.0, listOf(318.0, 335.0), listOf(328.5, 331.0)),
)

@Preview
@Composable
private fun HistoryPreview() = PreviewFrame { HistoryScreen(previewRounds, {}, {}) }
