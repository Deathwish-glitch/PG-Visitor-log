package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pg_visitor_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        val CACHED_PG_NAME = stringPreferencesKey("cached_pg_name")
        val CACHED_WEB_APP_URL = stringPreferencesKey("cached_web_app_url")
    }

    val hasSeenOnboarding: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_ONBOARDING] ?: false
    }

    val cachedPgName: Flow<String> = context.dataStore.data.map { prefs ->
        com.example.domain.PgQrConfig.normalizePgName(prefs[Keys.CACHED_PG_NAME])
    }

    val cachedWebAppUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CACHED_WEB_APP_URL] ?: ""
    }

    suspend fun setHasSeenOnboarding(seen: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEN_ONBOARDING] = seen }
    }

    suspend fun updateCachedSettings(pgName: String, webAppUrl: String) {
        context.dataStore.edit { prefs ->
            if (pgName.isNotBlank()) prefs[Keys.CACHED_PG_NAME] = pgName
            prefs[Keys.CACHED_WEB_APP_URL] = webAppUrl.trim()
        }
    }
}
