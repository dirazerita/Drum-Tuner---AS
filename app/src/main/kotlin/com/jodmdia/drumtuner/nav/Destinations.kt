package com.jodmdia.drumtuner.nav

import kotlinx.serialization.Serializable

@Serializable
data object TunerTab

@Serializable
data object LugsTab

@Serializable
data object KitTab

@Serializable
data object LearnTab

@Serializable
data object MetronomeTab

@Serializable
data object SavedKitsPage

@Serializable
data class KitDetailRoute(val id: Long)

@Serializable
data object HistoryPage

@Serializable
data class LessonPage(val lesson: String)

@Serializable
data object SettingsPage

@Serializable
data object LicensesPage
