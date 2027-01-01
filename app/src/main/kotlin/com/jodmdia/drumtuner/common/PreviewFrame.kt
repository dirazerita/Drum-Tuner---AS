package com.jodmdia.drumtuner.common

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import com.jodmdia.drumtuner.core.ui.theme.DrumTunerTheme

/** Theme and background for previews and screenshot tests. Needs no Hilt, network or ads. */
@Composable
fun PreviewFrame(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        DrumTunerTheme(dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}
