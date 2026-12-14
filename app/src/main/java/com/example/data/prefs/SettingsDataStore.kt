package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "blaze_zone_settings")

data class GameSettings(
    val soundEnabled: Boolean = true,
    val aimAssistEnabled: Boolean = true,
    val autoLootEnabled: Boolean = true,
    val showDamageNumbers: Boolean = true,
    val sensitivity: Float = 1.0f,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val AIM_ASSIST = booleanPreferencesKey("aim_assist_enabled")
        val AUTO_LOOT = booleanPreferencesKey("auto_loot_enabled")
        val DAMAGE_NUMBERS = booleanPreferencesKey("damage_numbers")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            aimAssistEnabled = prefs[Keys.AIM_ASSIST] ?: true,
            autoLootEnabled = prefs[Keys.AUTO_LOOT] ?: true,
            showDamageNumbers = prefs[Keys.DAMAGE_NUMBERS] ?: true,
            sensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setAimAssistEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AIM_ASSIST] = enabled }
    }

    suspend fun setAutoLootEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_LOOT] = enabled }
    }

    suspend fun setShowDamageNumbers(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DAMAGE_NUMBERS] = enabled }
    }

    suspend fun setSensitivity(value: Float) {
        context.settingsDataStore.edit { it[Keys.SENSITIVITY] = value.coerceIn(0.5f, 1.8f) }
    }
}
