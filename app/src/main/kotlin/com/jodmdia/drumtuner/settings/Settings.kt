package com.jodmdia.drumtuner.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.BuildConfig
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.common.ScrollScreen
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.data.AppSettings
import com.jodmdia.drumtuner.core.data.LugTolerance
import com.jodmdia.drumtuner.core.data.NoteNameSetting
import com.jodmdia.drumtuner.core.data.Sensitivity
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.data.ThemeSetting
import com.jodmdia.drumtuner.core.ui.component.ChoiceRow
import com.jodmdia.drumtuner.core.ui.component.SectionTitle
import com.jodmdia.drumtuner.core.ui.component.StageIcon
import com.jodmdia.drumtuner.core.ui.component.StageIconButton
import com.jodmdia.drumtuner.core.ui.component.SwitchRow
import com.jodmdia.drumtuner.engine.note.A4_RANGE
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.jodmdia.drumtuner.core.ui.R as UiR

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun change(edit: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(edit) }
    }
}

data class SettingsActions(
    val onBack: () -> Unit = {},
    val onChange: ((AppSettings) -> AppSettings) -> Unit = {},
    val onPrivacyOptions: () -> Unit = {},
    val onIntro: () -> Unit = {},
    val onLicenses: () -> Unit = {},
)

@Composable
fun SettingsRoute(onBack: () -> Unit, onIntro: () -> Unit, onLicenses: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ads = LocalAds.current
    val activity = LocalActivity.current
    val privacyOptions by ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    SettingsScreen(
        settings, privacyOptions,
        SettingsActions(onBack, viewModel::change, { if (activity != null) ads.showPrivacyOptions(activity) }, onIntro, onLicenses),
    )
}

@Composable
fun SettingsScreen(settings: AppSettings, privacyOptions: Boolean = false, actions: SettingsActions = SettingsActions()) {
    val context = LocalContext.current
    ScrollScreen(stringResource(R.string.settings), onBack = actions.onBack) {
        SectionTitle(stringResource(R.string.settings_tuning))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reference_pitch), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.a4_value, settings.a4), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            StageIconButton(UiR.drawable.ic_minus, stringResource(R.string.a4_down), { actions.onChange { it.copy(a4 = it.a4 - 1) } }, enabled = settings.a4 > A4_RANGE.first)
            StageIconButton(UiR.drawable.ic_add, stringResource(R.string.a4_up), { actions.onChange { it.copy(a4 = it.a4 + 1) } }, enabled = settings.a4 < A4_RANGE.last)
        }
        Choice(R.string.note_names, NoteNameSetting.entries, settings.noteNames, { value -> actions.onChange { it.copy(noteNames = value) } }) {
            when (it) {
                NoteNameSetting.AUTO -> R.string.automatic
                NoteNameSetting.LETTERS -> R.string.notes_letters
                NoteNameSetting.GERMAN -> R.string.notes_german
                NoteNameSetting.SOLFEGE -> R.string.notes_solfege
            }
        }
        Choice(R.string.sensitivity, Sensitivity.entries, settings.sensitivity, { value -> actions.onChange { it.copy(sensitivity = value) } }, R.string.sensitivity_detail) {
            when (it) {
                Sensitivity.LOW -> R.string.sensitivity_low
                Sensitivity.NORMAL -> R.string.sensitivity_normal
                Sensitivity.HIGH -> R.string.sensitivity_high
            }
        }
        Choice(R.string.lug_tolerance, LugTolerance.entries, settings.lugTolerance, { value -> actions.onChange { it.copy(lugTolerance = value) } }, R.string.lug_tolerance_detail) {
            when (it) {
                LugTolerance.FINE -> R.string.tolerance_fine
                LugTolerance.NORMAL -> R.string.tolerance_normal
                LugTolerance.RELAXED -> R.string.tolerance_relaxed
            }
        }
        SwitchRow(stringResource(R.string.voice_prompts), settings.voicePrompts, { value -> actions.onChange { it.copy(voicePrompts = value) } }, detail = stringResource(R.string.voice_prompts_detail))
        SwitchRow(stringResource(R.string.keep_screen_on), settings.keepScreenOn, { value -> actions.onChange { it.copy(keepScreenOn = value) } })

        HorizontalDivider()
        SectionTitle(stringResource(R.string.settings_display))
        Choice(R.string.theme, ThemeSetting.entries, settings.theme, { value -> actions.onChange { it.copy(theme = value) } }) {
            when (it) {
                ThemeSetting.SYSTEM -> R.string.theme_system
                ThemeSetting.DARK -> R.string.theme_dark
                ThemeSetting.LIGHT -> R.string.theme_light
            }
        }
        if (Build.VERSION.SDK_INT >= 33) LinkRow(R.string.language) {
            context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        }

        HorizontalDivider()
        SectionTitle(stringResource(R.string.settings_privacy))
        Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchRow(stringResource(R.string.usage_statistics), settings.usageStatistics, { value -> actions.onChange { it.copy(usageStatistics = value) } }, detail = stringResource(R.string.usage_statistics_detail))
        if (privacyOptions) LinkRow(R.string.privacy_options, actions.onPrivacyOptions)
        if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) LinkRow(R.string.privacy_policy) { openWeb(context, BuildConfig.PRIVACY_POLICY_URL) }

        HorizontalDivider()
        SectionTitle(stringResource(R.string.settings_about))
        LinkRow(R.string.show_intro, actions.onIntro)
        LinkRow(R.string.licenses, actions.onLicenses)
        Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun <T> Choice(title: Int, options: List<T>, selected: T, onSelect: (T) -> Unit, detail: Int? = null, label: (T) -> Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        if (detail != null) Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ChoiceRow(options, selected, onSelect) { stringResource(label(it)) }
    }
}

@Composable
private fun LinkRow(title: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        StageIcon(UiR.drawable.ic_chevron)
    }
}

private fun openWeb(context: Context, address: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, address.toUri())) }
}

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    val text = remember(resources) { resources.openRawResource(R.raw.licenses).bufferedReader().use { it.readText() } }
    ScrollScreen(stringResource(R.string.licenses), onBack = onBack) {
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
    }
}

@Preview(heightDp = 1900)
@Composable
private fun SettingsPreview() = PreviewFrame { SettingsScreen(AppSettings(), privacyOptions = true) }
