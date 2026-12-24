package com.example.game

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.prismPopDataStore: DataStore<Preferences> by preferencesDataStore(name = "prismpop_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val BEST_BLITZ = intPreferencesKey("best_blitz")
        val BEST_CLASSIC = intPreferencesKey("best_classic")
        val BEST_SURGE = intPreferencesKey("best_surge")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val bestScoresFlow: Flow<BestScores> = context.prismPopDataStore.data.map { prefs ->
        BestScores(
            blitz = prefs[Keys.BEST_BLITZ] ?: 0,
            classic = prefs[Keys.BEST_CLASSIC] ?: 0,
            surge = prefs[Keys.BEST_SURGE] ?: 0,
        )
    }

    val settingsFlow: Flow<SettingsState> = context.prismPopDataStore.data.map { prefs ->
        SettingsState(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        )
    }

    suspend fun saveBestScore(mode: GameMode, score: Int) {
        val key = when (mode) {
            GameMode.BLITZ -> Keys.BEST_BLITZ
            GameMode.CLASSIC -> Keys.BEST_CLASSIC
            GameMode.SURGE -> Keys.BEST_SURGE
        }
        context.prismPopDataStore.edit { prefs ->
            val current = prefs[key] ?: 0
            if (score > current) {
                prefs[key] = score
            }
        }
    }

    suspend fun resetBestScores() {
        context.prismPopDataStore.edit { prefs ->
            prefs[Keys.BEST_BLITZ] = 0
            prefs[Keys.BEST_CLASSIC] = 0
            prefs[Keys.BEST_SURGE] = 0
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.prismPopDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.prismPopDataStore.edit { prefs ->
            prefs[Keys.MUSIC_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.prismPopDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }
}
