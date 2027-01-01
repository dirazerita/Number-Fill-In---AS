package com.jodmdia.numberfillin

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class LibraryRoute(val size: Int)

@Serializable
data class PlayRoute(val puzzle: String)

@Serializable
data class ResultRoute(
    val puzzle: String,
    val elapsedMillis: Long,
    val bestMillis: Long,
    val newBest: Boolean,
    val hintsUsed: Int,
)

@Serializable
data object CalendarRoute

@Serializable
data object StatisticsRoute

@Serializable
data object SettingsRoute

@Serializable
data object LicencesRoute

@Serializable
data object HowToRoute
