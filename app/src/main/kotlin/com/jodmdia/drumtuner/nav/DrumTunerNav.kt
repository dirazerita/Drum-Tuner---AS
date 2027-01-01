package com.jodmdia.drumtuner.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jodmdia.drumtuner.R
import com.jodmdia.drumtuner.common.PreviewFrame
import com.jodmdia.drumtuner.core.ads.LocalAds
import com.jodmdia.drumtuner.core.ui.component.StageIcon
import com.jodmdia.drumtuner.kit.KitDetailRouteScreen
import com.jodmdia.drumtuner.kit.PlannerRoute
import com.jodmdia.drumtuner.kit.SavedKitsRoute
import com.jodmdia.drumtuner.learn.LearnRoute
import com.jodmdia.drumtuner.learn.Lesson
import com.jodmdia.drumtuner.learn.LessonAction
import com.jodmdia.drumtuner.learn.LessonRouteScreen
import com.jodmdia.drumtuner.lugs.HistoryRoute
import com.jodmdia.drumtuner.lugs.LugsRoute
import com.jodmdia.drumtuner.metronome.MetronomeRoute
import com.jodmdia.drumtuner.settings.LicensesScreen
import com.jodmdia.drumtuner.settings.SettingsRoute
import com.jodmdia.drumtuner.tuner.TunerRoute
import kotlin.reflect.KClass
import com.jodmdia.drumtuner.core.ui.R as UiR

enum class Tab(val route: Any, val type: KClass<*>, val label: Int, val icon: Int) {
    TUNER(TunerTab, TunerTab::class, R.string.tab_tuner, UiR.drawable.ic_tuner),
    LUGS(LugsTab, LugsTab::class, R.string.tab_lugs, UiR.drawable.ic_lugs),
    KIT(KitTab, KitTab::class, R.string.tab_kit, UiR.drawable.ic_kit),
    LEARN(LearnTab, LearnTab::class, R.string.tab_learn, UiR.drawable.ic_learn),
    METRONOME(MetronomeTab, MetronomeTab::class, R.string.tab_metronome, UiR.drawable.ic_metronome),
}

@Composable
fun DrumTunerNav(onShowIntro: () -> Unit, onTaskFinished: () -> Unit, navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    val current = Tab.entries.find { tab -> entry?.destination?.hasRoute(tab.type) == true }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val listening = current == Tab.TUNER || current == Tab.LUGS
    val ads = LocalAds.current
    LaunchedEffect(entry) {
        if (entry != null) {
            ads.setListeningScreen(listening)
            if (!listening) expanded = false
        }
    }
    val showTabs = current != null && !(expanded && listening)
    TabScaffold(current, showTabs, { navController.openTab(it) }) {
        NavHost(navController, startDestination = TunerTab) {
            composable<TunerTab> { TunerRoute(expanded, { expanded = it }, { navController.navigate(SettingsPage) }) }
            composable<LugsTab> { LugsRoute(expanded, { expanded = it }, { navController.navigate(HistoryPage) }, onTaskFinished) }
            composable<KitTab> {
                PlannerRoute({ navController.navigate(SavedKitsPage) }, { navController.navigate(KitDetailRoute(it)) })
            }
            composable<LearnTab> { LearnRoute({ navController.navigate(LessonPage(it.name)) }) }
            composable<MetronomeTab> { MetronomeRoute() }
            composable<SavedKitsPage> {
                SavedKitsRoute(navController::navigateUp, navController::navigateUp, { navController.navigate(KitDetailRoute(it)) })
            }
            composable<KitDetailRoute> {
                KitDetailRouteScreen(navController::navigateUp, { navController.openTab(Tab.TUNER) }, { navController.openTab(Tab.LUGS) })
            }
            composable<HistoryPage> { HistoryRoute(navController::navigateUp) }
            composable<LessonPage> { page ->
                val lesson = Lesson.entries.find { it.name == page.toRoute<LessonPage>().lesson } ?: Lesson.SEAT
                LessonRouteScreen(lesson, navController::navigateUp, { action ->
                    navController.openTab(
                        when (action) {
                            LessonAction.TUNER -> Tab.TUNER
                            LessonAction.LUGS -> Tab.LUGS
                            LessonAction.KIT -> Tab.KIT
                        },
                    )
                })
            }
            composable<SettingsPage> {
                SettingsRoute(navController::navigateUp, onShowIntro, { navController.navigate(LicensesPage) })
            }
            composable<LicensesPage> { LicensesScreen(navController::navigateUp) }
        }
    }
}

private fun NavHostController.openTab(tab: Tab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Tabs along the bottom on phones, in a rail at the side on wide screens. */
@Composable
fun TabScaffold(current: Tab?, showTabs: Boolean, onTab: (Tab) -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val rail = maxWidth >= 600.dp
        if (rail) {
            Row(Modifier.fillMaxSize()) {
                if (showTabs) TabRail(current, onTab)
                val sides = if (showTabs) WindowInsetsSides.End + WindowInsetsSides.Vertical else WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
                Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(sides))) { content() }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                val sides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                val area = Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
                Box(if (showTabs) area else area.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) { content() }
                if (showTabs) TabBar(current, onTab)
            }
        }
    }
}

@Composable
private fun TabBar(current: Tab?, onTab: (Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).selectableGroup(),
        ) {
            Tab.entries.forEach { tab -> TabItem(tab, tab == current, { onTab(tab) }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TabRail(current: Tab?, onTab: (Tab) -> Unit) {
    Surface(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                .verticalScroll(rememberScrollState())
                .widthIn(min = 92.dp, max = 120.dp)
                .padding(vertical = 12.dp)
                .selectableGroup(),
            Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Tab.entries.forEach { tab -> TabItem(tab, tab == current, { onTab(tab) }, Modifier.fillMaxWidth()) }
        }
    }
}

/** The chosen tab is lit from above by a small lamp, and its icon and label change weight of tone. */
@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 2.dp, vertical = 8.dp),
        Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = 18.dp, height = 3.dp).background(if (selected) color else Color.Transparent, CircleShape))
        CompositionLocalProvider(LocalContentColor provides color) {
            StageIcon(tab.icon)
            // Five labels share the width, so they grow only a little with the font size and shrink to fit.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
                BasicText(
                    stringResource(tab.label),
                    style = MaterialTheme.typography.labelSmall.copy(color = color, textAlign = TextAlign.Center),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                )
            }
        }
    }
}

@Preview
@Composable
private fun TabsPreview() = PreviewFrame { TabScaffold(Tab.LUGS, true, {}) {} }
