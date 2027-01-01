package com.jodmdia.drumtuner

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.drumtuner.common.CoreActions
import com.jodmdia.drumtuner.common.LocalNoteDisplay
import com.jodmdia.drumtuner.common.currentLocale
import com.jodmdia.drumtuner.common.noteDisplay
import com.jodmdia.drumtuner.core.ads.AdsManager
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.data.SettingsRepository
import com.jodmdia.drumtuner.core.data.ThemeSetting
import com.jodmdia.drumtuner.core.ui.theme.DrumTunerTheme
import com.jodmdia.drumtuner.nav.DrumTunerNav
import com.jodmdia.drumtuner.onboarding.OnboardingScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    /** Null until the settings are read, which the splash screen covers. */
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun finishOnboarding() {
        viewModelScope.launch { repository.update { it.copy(onboardingDone = true) } }
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var ads: AdsManager

    @Inject
    lateinit var coreActions: CoreActions

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }
        // Runs after the first frame, so that consent and ads never delay the start.
        window.decorView.post { if (!isFinishing) ads.onLaunch(this) }
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val current = settings ?: return@setContent
            val dark = when (current.theme) {
                ThemeSetting.SYSTEM -> isSystemInDarkTheme()
                ThemeSetting.DARK -> true
                ThemeSetting.LIGHT -> false
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalAds provides ads, LocalNoteDisplay provides current.noteDisplay(currentLocale())) {
                DrumTunerTheme(dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        var introAgain by rememberSaveable { mutableStateOf(false) }
                        if (!current.onboardingDone || introAgain) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
                                OnboardingScreen({
                                    introAgain = false
                                    viewModel.finishOnboarding()
                                })
                            }
                        } else {
                            DrumTunerNav(onShowIntro = { introAgain = true }, onTaskFinished = { coreActions.offerReview(this@MainActivity) })
                        }
                    }
                }
            }
        }
    }
}
