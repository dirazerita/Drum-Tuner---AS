package com.jodmdia.drumtuner.common

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.core.ui.R as UiR
import com.jodmdia.drumtuner.core.ui.component.Panel
import com.jodmdia.drumtuner.core.ui.component.PrimaryButton
import com.jodmdia.drumtuner.core.ui.component.StageIcon
import com.jodmdia.drumtuner.core.ui.component.StageIconButton

/** Widest comfortable column of text and controls. */
val CONTENT_WIDTH = 640.dp

@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = if (onBack == null) 20.dp else 8.dp, end = 8.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        if (onBack != null) StageIconButton(UiR.drawable.ic_back, stringResource(R.string.back), onBack)
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        actions()
    }
}

/** A scrolling screen whose content stays in a readable column on wide displays. */
@Composable
fun ScrollScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader(title, Modifier.widthIn(max = CONTENT_WIDTH + 40.dp), onBack, actions)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .widthIn(max = CONTENT_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
fun ListScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader(title, Modifier.widthIn(max = CONTENT_WIDTH + 40.dp), onBack, actions)
        LazyColumn(
            Modifier.weight(1f).widthIn(max = CONTENT_WIDTH).fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** A sheet that is either open to its full height or gone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSheetState(): SheetState =
    rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(title) },
        text = { Text(text) },
    )
}

/** Tells the listening screens when they are visible and whether the microphone is allowed. */
@Composable
fun ListeningEffect(onVisible: (Boolean) -> Unit, onGranted: (Boolean) -> Unit) {
    val context = LocalContext.current
    LifecycleStartEffect(Unit) {
        onGranted(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        onVisible(true)
        onStopOrDispose { onVisible(false) }
    }
}

@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

/** Says why the microphone is needed before the system asks. */
@Composable
fun MicrophonePanel(onGranted: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Without a rationale after a refusal the system no longer asks, so Settings is the way in.
        refused = !granted && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        onGranted(granted)
    }
    MicrophonePanelContent(
        refused = refused,
        onAllow = {
            if (refused) {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            } else {
                request.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun MicrophonePanelContent(refused: Boolean, onAllow: () -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StageIcon(UiR.drawable.ic_mic)
            Text(stringResource(R.string.mic_title), style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(R.string.mic_reason), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(if (refused) R.string.mic_refused else R.string.mic_without),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(stringResource(if (refused) R.string.mic_settings else R.string.mic_allow), onAllow, Modifier.fillMaxWidth())
    }
}

@Composable
fun Spread(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically, content)
}

@Composable
fun Centered(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), Alignment.Center) { content() }
}
