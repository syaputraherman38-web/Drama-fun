package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.funDramaPrefs: DataStore<Preferences> by preferencesDataStore(name = "fundrama_prefs")

data class UserAppPreferences(
    val onboardingSeen: Boolean = false,
    val autoNextEpisode: Boolean = true,
    val notifyNewDramas: Boolean = true,
    val notifyVipStatus: Boolean = true,
    val preferredQuality: String = "Auto",
    val preferredSubtitle: String = "Indonesia",
    val defaultPlaybackSpeed: Float = 1.0f
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val AUTO_NEXT_EPISODE = booleanPreferencesKey("auto_next_episode")
        val NOTIFY_NEW_DRAMAS = booleanPreferencesKey("notify_new_dramas")
        val NOTIFY_VIP_STATUS = booleanPreferencesKey("notify_vip_status")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val PREFERRED_SUBTITLE = stringPreferencesKey("preferred_subtitle")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.funDramaPrefs.data.map { prefs ->
        UserAppPreferences(
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
            autoNextEpisode = prefs[Keys.AUTO_NEXT_EPISODE] ?: true,
            notifyNewDramas = prefs[Keys.NOTIFY_NEW_DRAMAS] ?: true,
            notifyVipStatus = prefs[Keys.NOTIFY_VIP_STATUS] ?: true,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "Auto",
            preferredSubtitle = prefs[Keys.PREFERRED_SUBTITLE] ?: "Indonesia",
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
        )
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        context.funDramaPrefs.edit { it[Keys.ONBOARDING_SEEN] = seen }
    }

    suspend fun setAutoNextEpisode(enabled: Boolean) {
        context.funDramaPrefs.edit { it[Keys.AUTO_NEXT_EPISODE] = enabled }
    }

    suspend fun setNotifyNewDramas(enabled: Boolean) {
        context.funDramaPrefs.edit { it[Keys.NOTIFY_NEW_DRAMAS] = enabled }
    }

    suspend fun setNotifyVipStatus(enabled: Boolean) {
        context.funDramaPrefs.edit { it[Keys.NOTIFY_VIP_STATUS] = enabled }
    }

    suspend fun setPreferredQuality(quality: String) {
        context.funDramaPrefs.edit { it[Keys.PREFERRED_QUALITY] = quality }
    }

    suspend fun setPreferredSubtitle(subtitle: String) {
        context.funDramaPrefs.edit { it[Keys.PREFERRED_SUBTITLE] = subtitle }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.funDramaPrefs.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }
}
