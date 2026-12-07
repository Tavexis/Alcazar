package com.alcazar.stream.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val loading: Boolean = true,
    val query: String = "",
    val allVideos: List<Video> = emptyList(),
    val results: List<Video> = emptyList(),
    val genres: List<String> = emptyList(),
    val selectedGenre: String? = null,
    val error: String? = null,
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
        recompute()
    }

    fun selectGenre(genre: String?) {
        _state.update { it.copy(selectedGenre = if (it.selectedGenre == genre) null else genre) }
        recompute()
    }

    fun retry() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        _state.update { it.copy(loading = true, error = null) }
        try {
            val result = container.catalogRepository.loadCatalog()
            val genres = result.videos.flatMap { it.genres }.distinct().sorted()
            _state.update {
                it.copy(
                    loading = false,
                    allVideos = result.videos,
                    genres = genres,
                    error = if (result.videos.isEmpty()) {
                        result.errors.firstOrNull() ?: "No provider slots are available."
                    } else {
                        null
                    },
                )
            }
            recompute()
        } catch (e: Exception) {
            _state.update {
                it.copy(loading = false, error = e.message ?: "Search could not be loaded.")
            }
        }
    }

    private fun recompute() {
        val state = _state.value
        val query = state.query.trim()
        val genre = state.selectedGenre
        val results = state.allVideos.filter { video ->
            val matchesGenre = genre == null || genre in video.genres
            val matchesQuery = query.isEmpty() ||
                video.title.contains(query, ignoreCase = true) ||
                video.description.contains(query, ignoreCase = true) ||
                video.genres.any { it.contains(query, ignoreCase = true) }
            matchesGenre && matchesQuery
        }
        _state.update { it.copy(results = results) }
    }
}
