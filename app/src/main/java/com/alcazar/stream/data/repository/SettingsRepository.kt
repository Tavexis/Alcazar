package com.alcazar.stream.data.repository

import android.content.Context
import com.alcazar.stream.data.provider.ProviderConfig
import com.alcazar.stream.data.provider.ProviderDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PlaybackSettings(
    val autoplay: Boolean = true,
    val defaultSpeed: Float = 1f,
)

/** Local settings for provider slots and playback preferences. */
class SettingsRepository(
    context: Context,
    private val json: Json,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _providerConfigs = MutableStateFlow(loadProviderConfigs())
    val providerConfigs: StateFlow<List<ProviderConfig>> = _providerConfigs.asStateFlow()

    private val _playback = MutableStateFlow(loadPlayback())
    val playback: StateFlow<PlaybackSettings> = _playback.asStateFlow()

    fun updateProvider(config: ProviderConfig) {
        val next = _providerConfigs.value.map { if (it.id == config.id) config else it }
        _providerConfigs.value = next
        prefs.edit().putString(KEY_PROVIDERS, json.encodeToString(next)).apply()
    }

    fun setPlayback(settings: PlaybackSettings) {
        _playback.value = settings
        prefs.edit().putString(KEY_PLAYBACK, json.encodeToString(settings)).apply()
    }

    fun resetProviders() {
        _providerConfigs.value = ProviderDefaults.slots
        prefs.edit().remove(KEY_PROVIDERS).apply()
    }

    private fun loadProviderConfigs(): List<ProviderConfig> {
        val raw = prefs.getString(KEY_PROVIDERS, null) ?: return ProviderDefaults.slots
        return try {
            ProviderDefaults.merged(json.decodeFromString<List<ProviderConfig>>(raw))
        } catch (e: Exception) {
            ProviderDefaults.slots
        }
    }

    private fun loadPlayback(): PlaybackSettings {
        val raw = prefs.getString(KEY_PLAYBACK, null) ?: return PlaybackSettings()
        return try {
            json.decodeFromString<PlaybackSettings>(raw)
        } catch (e: Exception) {
            PlaybackSettings()
        }
    }

    private companion object {
        const val PREFS_NAME = "alcazar_settings"
        const val KEY_PROVIDERS = "provider_configs"
        const val KEY_PLAYBACK = "playback_settings"
    }
}
