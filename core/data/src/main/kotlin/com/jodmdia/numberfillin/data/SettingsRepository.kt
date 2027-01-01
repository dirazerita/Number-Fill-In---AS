package com.jodmdia.numberfillin.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val highContrast: Boolean = false,
    val largePrint: Boolean = false,
    val leftHanded: Boolean = false,
    val markConflicts: Boolean = true,
    val showTimer: Boolean = true,
    val keepScreenOn: Boolean = false,
    val sound: Boolean = false,
    val vibration: Boolean = false,
    val tutorialSeen: Boolean = false,
)

/** Every on/off setting with its storage key. */
enum class Switch(internal val key: String, internal val default: Boolean) {
    HIGH_CONTRAST("high_contrast", false),
    LARGE_PRINT("large_print", false),
    LEFT_HANDED("left_handed", false),
    MARK_CONFLICTS("mark_conflicts", true),
    SHOW_TIMER("show_timer", true),
    KEEP_SCREEN_ON("keep_screen_on", false),
    SOUND("sound", false),
    VIBRATION("vibration", false),
    TUTORIAL_SEEN("tutorial_seen", false),
}

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {

    val settings: Flow<Settings> = store.data.map { stored ->
        fun on(switch: Switch) = stored[booleanPreferencesKey(switch.key)] ?: switch.default
        Settings(
            theme = ThemeChoice.entries.firstOrNull { it.name == stored[THEME] } ?: ThemeChoice.SYSTEM,
            highContrast = on(Switch.HIGH_CONTRAST),
            largePrint = on(Switch.LARGE_PRINT),
            leftHanded = on(Switch.LEFT_HANDED),
            markConflicts = on(Switch.MARK_CONFLICTS),
            showTimer = on(Switch.SHOW_TIMER),
            keepScreenOn = on(Switch.KEEP_SCREEN_ON),
            sound = on(Switch.SOUND),
            vibration = on(Switch.VIBRATION),
            tutorialSeen = on(Switch.TUTORIAL_SEEN),
        )
    }.distinctUntilChanged()

    suspend fun set(switch: Switch, on: Boolean) {
        store.edit { it[booleanPreferencesKey(switch.key)] = on }
    }

    suspend fun setTheme(theme: ThemeChoice) {
        store.edit { it[THEME] = theme.name }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
    }
}
