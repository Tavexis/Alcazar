package com.alcazar.stream.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.data.repository.ResolutionResult
import com.alcazar.stream.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsUiState(
    val loading: Boolean = true,
    val video: Video? = null,
    val statuses: List<ProviderStatus> = emptyList(),
    val selectedProviderId: String? = null,
    val resolvingProviderId: String? = null,
    val resolvedProviderId: String? = null,
    val resolvedSource: VideoSource? = null,
    val resolvedProviderName: String? = null,
    val sourceError: String? = null,
    val resumePositionMs: Long = 0L,
    val error: String? = null,
) {
    val isResolving: Boolean get() = resolvingProviderId != null
    val canPlay: Boolean get() = resolvedSource != null && !isResolving
}

class DetailsViewModel(
    private val container: AppContainer,
    private val originProviderId: String,
    private val videoId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailsUiState())
    val state: StateFlow<DetailsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retryLoad() = load()

    fun selectProvider(providerId: String) {
        _state.update {
            it.copy(
                selectedProviderId = providerId,
                resolvingProviderId = providerId,
                sourceError = null,
            )
        }
        viewModelScope.launch {
            when (val result = container.streamResolver.resolve(providerId, videoId)) {
                is ResolutionResult.Success -> _state.update {
                    it.copy(
                        resolvingProviderId = null,
                        resolvedProviderId = result.providerId,
                        resolvedProviderName = result.providerName,
                        resolvedSource = result.source,
                        sourceError = null,
                    )
                }
                is ResolutionResult.Failure -> _state.update {
                    it.copy(
                        resolvingProviderId = null,
                        resolvedProviderId = null,
                        resolvedProviderName = null,
                        resolvedSource = null,
                        sourceError = result.message,
                    )
                }
            }
        }
    }

    fun retryResolution() {
        val provider = _state.value.selectedProviderId ?: _state.value.statuses.firstOrNull { it.isAvailable }?.providerId
        if (provider != null) selectProvider(provider)
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val statuses = runCatching { container.catalogRepository.providerStatuses() }
                .getOrDefault(emptyList())
            val video = runCatching { container.catalogRepository.loadVideo(originProviderId, videoId) }
                .getOrNull()

            val resume = video?.let { container.watchHistoryRepository.positionFor(it.uid) } ?: 0L
            _state.update {
                it.copy(
                    loading = false,
                    video = video,
                    statuses = statuses,
                    resumePositionMs = resume,
                    error = if (video == null) "This title could not be loaded from ${container.providerRegistry.displayName(originProviderId)}." else null,
                )
            }

            if (video == null) return@launch

            val preferred = statuses.firstOrNull { it.isAvailable && it.providerId == originProviderId }
                ?: statuses.firstOrNull { it.isAvailable }
            if (preferred != null) {
                selectProvider(preferred.providerId)
            } else {
                _state.update {
                    it.copy(
                        sourceError = "No provider slot is available. Enable demo mode or configure an authorised endpoint in Settings.",
                    )
                }
            }
        }
    }
}
