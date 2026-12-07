package com.alcazar.stream.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.repository.HistoryEntry
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val videos: List<Video> = emptyList(),
    val featured: List<Video> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val statuses: List<ProviderStatus> = emptyList(),
    val categories: List<String> = emptyList(),
    val selectedCategory: String? = null,
    val error: String? = null,
) {
    val visibleVideos: List<Video>
        get() = selectedCategory?.let { category ->
            videos.filter { category in it.genres }
        } ?: videos

    val availableSources: Int
        get() = statuses.count { it.isAvailable }
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsRepository.providerConfigs
                .debounce(400)
                .collectLatest { loadCatalog() }
        }
        viewModelScope.launch {
            container.watchHistoryRepository.entries.collect { entries ->
                _state.update { it.copy(history = entries) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { loadCatalog() }
    }

    fun selectCategory(category: String?) {
        _state.update { it.copy(selectedCategory = category) }
    }

    private suspend fun loadCatalog() {
        _state.update {
            it.copy(
                loading = it.videos.isEmpty(),
                refreshing = it.videos.isNotEmpty(),
                error = null,
            )
        }
        try {
            val result = container.catalogRepository.loadCatalog()
            val categories = result.videos
                .flatMap { it.genres }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .take(8)
            _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    videos = result.videos,
                    featured = result.videos.take(3),
                    statuses = result.statuses,
                    categories = categories,
                    selectedCategory = it.selectedCategory?.takeIf { category -> categories.contains(category) },
                    error = if (result.videos.isEmpty()) {
                        result.errors.firstOrNull() ?: "No provider slots are available. Open Settings to enable demo mode or connect a provider."
                    } else {
                        null
                    },
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    error = e.message ?: "Could not load the catalogue.",
                )
            }
        }
    }
}
