package com.financeapp.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "financeapp_settings",
)

private object Keys {
    val code = stringPreferencesKey("currency_code")
    val symbol = stringPreferencesKey("currency_symbol")
    val decimals = intPreferencesKey("decimal_places")
    val goal = longPreferencesKey("monthly_goal_cents")
    val theme = stringPreferencesKey("theme_mode")
    val privacy = booleanPreferencesKey("privacy_mode")
    val name = stringPreferencesKey("display_name")
}

private fun Preferences.toSettings(): AppSettings = AppSettings(
    currencyCode = this[Keys.code] ?: "TZS",
    currencySymbol = this[Keys.symbol] ?: "TSh",
    decimalPlaces = this[Keys.decimals] ?: 0,
    monthlyGoalCents = this[Keys.goal] ?: 0L,
    themeMode = this[Keys.theme] ?: "system",
    privacyMode = this[Keys.privacy] ?: false,
    displayName = this[Keys.name] ?: "",
)

private fun androidx.datastore.preferences.core.MutablePreferences.applySettings(settings: AppSettings) {
    this[Keys.code] = settings.currencyCode
    this[Keys.symbol] = settings.currencySymbol
    this[Keys.decimals] = settings.decimalPlaces.coerceIn(0, 2)
    this[Keys.goal] = settings.monthlyGoalCents.coerceAtLeast(0L)
    this[Keys.theme] = settings.themeMode
    this[Keys.privacy] = settings.privacyMode
    this[Keys.name] = settings.displayName
}

class SettingsStore(private val context: Context) {
    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { preferences ->
            preferences.applySettings(transform(preferences.toSettings()))
        }
    }

    suspend fun replace(settings: AppSettings) = update { settings }
}
