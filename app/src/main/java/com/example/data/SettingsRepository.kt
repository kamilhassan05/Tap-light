package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tapLightDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taplight_settings"
)

data class TapLightSettings(
    val sensitivity: Float = DEFAULT_SENSITIVITY,
    val serviceEnabled: Boolean = false,
    val hapticEnabled: Boolean = true,
    val allowFaceDown: Boolean = true,
) {
    companion object {
        const val DEFAULT_SENSITIVITY = 0.60f
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val ALLOW_FACE_DOWN = booleanPreferencesKey("allow_face_down")
    }

    val settingsFlow: Flow<TapLightSettings> = context.tapLightDataStore.data.map { prefs ->
        TapLightSettings(
            sensitivity = (prefs[Keys.SENSITIVITY] ?: TapLightSettings.DEFAULT_SENSITIVITY)
                .coerceIn(0f, 1f),
            serviceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
            hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            allowFaceDown = prefs[Keys.ALLOW_FACE_DOWN] ?: true,
        )
    }

    suspend fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        context.tapLightDataStore.edit { prefs ->
            prefs[Keys.SENSITIVITY] = clamped
        }
    }

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.tapLightDataStore.edit { prefs ->
            prefs[Keys.SERVICE_ENABLED] = enabled
        }
    }

    suspend fun setHapticEnabled(enabled: Boolean) {
        context.tapLightDataStore.edit { prefs ->
            prefs[Keys.HAPTIC_ENABLED] = enabled
        }
    }

    suspend fun setAllowFaceDown(allowed: Boolean) {
        context.tapLightDataStore.edit { prefs ->
            prefs[Keys.ALLOW_FACE_DOWN] = allowed
        }
    }
}
