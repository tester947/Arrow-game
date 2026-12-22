package com.arrowescape.game.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

@Serializable
data class Settings(
    val musicOn: Boolean = true,
    val sfxOn: Boolean = true,
    val vibrationOn: Boolean = true,
    val notificationsOn: Boolean = false,
    val onboardingDone: Boolean = false,
    val selectedTheme: String = ProgressRepository.FREE_THEME,
)

/** Small user preferences in DataStore. Game progress lives in Room. */
class SettingsRepository(private val store: DataStore<Preferences>) {
    private object Keys {
        val music = booleanPreferencesKey("music")
        val sfx = booleanPreferencesKey("sfx")
        val vibration = booleanPreferencesKey("vibration")
        val notifications = booleanPreferencesKey("notifications")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val theme = stringPreferencesKey("theme")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            musicOn = p[Keys.music] ?: true,
            sfxOn = p[Keys.sfx] ?: true,
            vibrationOn = p[Keys.vibration] ?: true,
            notificationsOn = p[Keys.notifications] ?: false,
            onboardingDone = p[Keys.onboarding] ?: false,
            selectedTheme = p[Keys.theme] ?: ProgressRepository.FREE_THEME,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setMusic(on: Boolean) = store.edit { it[Keys.music] = on }
    suspend fun setSfx(on: Boolean) = store.edit { it[Keys.sfx] = on }
    suspend fun setVibration(on: Boolean) = store.edit { it[Keys.vibration] = on }
    suspend fun setNotifications(on: Boolean) = store.edit { it[Keys.notifications] = on }
    suspend fun setOnboardingDone(done: Boolean) = store.edit { it[Keys.onboarding] = done }
    suspend fun setTheme(id: String) = store.edit { it[Keys.theme] = id }

    suspend fun replace(s: Settings) = store.edit {
        it.clear()
        it[Keys.music] = s.musicOn
        it[Keys.sfx] = s.sfxOn
        it[Keys.vibration] = s.vibrationOn
        it[Keys.notifications] = s.notificationsOn
        it[Keys.onboarding] = s.onboardingDone
        it[Keys.theme] = s.selectedTheme
    }

    suspend fun clear() = store.edit { it.clear() }
}
