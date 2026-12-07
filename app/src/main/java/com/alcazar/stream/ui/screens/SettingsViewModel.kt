package com.alcazar.stream.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alcazar.stream.data.provider.ProviderAvailability
import com.alcazar.stream.data.provider.ProviderConfig
import com.alcazar.stream.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val providers: StateFlow<List<ProviderConfig>> = container.settingsRepository.providerConfigs
    val playback = container.settingsRepository.playback

    private val _testResults = MutableStateFlow<Map<String, String>>(emptyMap())
    val testResults: StateFlow<Map<String, String>> = _testResults.asStateFlow()

    fun setEnabled(providerId: String, enabled: Boolean) =
        update(providerId) { it.copy(enabled = enabled) }

    fun setDemoMode(providerId: String, demo: Boolean) =
        update(providerId) { it.copy(demoMode = demo) }

    fun setBaseUrl(providerId: String, value: String) =
        update(providerId) { it.copy(baseUrl = value.trim()) }

    fun setToken(providerId: String, value: String) =
        update(providerId) { it.copy(apiToken = value.trim()) }

    fun setAutoplay(enabled: Boolean) {
        container.settingsRepository.setPlayback(
            container.settingsRepository.playback.value.copy(autoplay = enabled),
        )
    }

    fun testConnection(providerId: String) {
        viewModelScope.launch {
            _testResults.update { it + (providerId to "Checking…") }
            val adapter = container.providerRegistry.adapter(providerId)
            val message = when (val availability = adapter?.checkAvailability()) {
                is ProviderAvailability.Available ->
                    if (availability.mode == com.alcazar.stream.data.provider.AvailabilityMode.DEMO) {
                        "Demo mode is ready (public test streams)."
                    } else {
                        "Connected: provider health check succeeded."
                    }
                is ProviderAvailability.Unavailable -> availability.reason
                null -> "Unknown provider slot."
            }
            _testResults.update { it + (providerId to message) }
        }
    }

    fun clearHistory() {
        container.watchHistoryRepository.clear()
    }

    private fun update(providerId: String, transform: (ProviderConfig) -> ProviderConfig) {
        val current = container.settingsRepository.providerConfigs.value
            .firstOrNull { it.id == providerId } ?: return
        container.settingsRepository.updateProvider(transform(current))
    }
}
