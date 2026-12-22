package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.BuildConfig
import com.example.domain.model.AgeGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.historiasDataStore: DataStore<Preferences> by preferencesDataStore(name = "historias_prefs")

class OnboardingPreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val BEDTIME_DARK_MODE = booleanPreferencesKey("bedtime_dark_mode")
        val READER_FONT_SCALE = floatPreferencesKey("reader_font_scale")
        val PREFERRED_AGE_GROUP = stringPreferencesKey("preferred_age_group")
        val AD_TEST_MODE_ENABLED = booleanPreferencesKey("ad_test_mode_enabled")
    }

    val onboardingDone: Flow<Boolean> = context.historiasDataStore.data
        .map { prefs -> prefs[Keys.ONBOARDING_DONE] ?: false }

    val bedtimeDarkMode: Flow<Boolean> = context.historiasDataStore.data
        .map { prefs -> prefs[Keys.BEDTIME_DARK_MODE] ?: false }

    val readerFontScale: Flow<Float> = context.historiasDataStore.data
        .map { prefs -> prefs[Keys.READER_FONT_SCALE] ?: 1.0f }

    val preferredAgeGroup: Flow<AgeGroup> = context.historiasDataStore.data
        .map { prefs ->
            val raw = prefs[Keys.PREFERRED_AGE_GROUP]
            AgeGroup.entries.firstOrNull { it.name == raw } ?: AgeGroup.AGE_6_8
        }

    val adTestModeEnabled: Flow<Boolean> = context.historiasDataStore.data
        .map { prefs -> prefs[Keys.AD_TEST_MODE_ENABLED] ?: BuildConfig.DEBUG }

    suspend fun setOnboardingDone(done: Boolean) {
        context.historiasDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = done
        }
    }

    suspend fun setBedtimeDarkMode(enabled: Boolean) {
        context.historiasDataStore.edit { prefs ->
            prefs[Keys.BEDTIME_DARK_MODE] = enabled
        }
    }

    suspend fun setReaderFontScale(scale: Float) {
        context.historiasDataStore.edit { prefs ->
            prefs[Keys.READER_FONT_SCALE] = scale.coerceIn(0.85f, 1.45f)
        }
    }

    suspend fun setPreferredAgeGroup(ageGroup: AgeGroup) {
        context.historiasDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_AGE_GROUP] = ageGroup.name
        }
    }

    suspend fun setAdTestModeEnabled(enabled: Boolean) {
        context.historiasDataStore.edit { prefs ->
            prefs[Keys.AD_TEST_MODE_ENABLED] = enabled
        }
    }
}
