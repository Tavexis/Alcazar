package com.alcazar.stream.player

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.data.repository.ResolutionResult
import com.alcazar.stream.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val loading: Boolean = true,
    val title: String = "",
    val providerId: String = "",
    val providerName: String = "",
    val sourceLabel: String? = null,
    val error: String? = null,
    val statuses: List<ProviderStatus> = emptyList(),
)

class PlayerViewModel(
    application: Application,
    private val container: AppContainer,
    private val initialProviderId: String,
    private val videoId: String,
) : AndroidViewModel(application) {

    private val manager = Media3PlayerManager(application)
    val player = manager.player
    val playback: StateFlow<PlaybackState> = manager.state

    private val _ui = MutableStateFlow(
        PlayerUiState(providerId = initialProviderId),
    )
    val ui: StateFlow<PlayerUiState> = _ui.asStateFlow()

    private var video: Video? = null
    private var alternates: List<VideoSource> = emptyList()
    private var startJob: Job? = null

    init {
        start(initialProviderId)
        viewModelScope.launch {
            while (isActive) {
                delay(5_000)
                recordProgress()
            }
        }
    }

    fun start(providerId: String = _ui.value.providerId) {
        startJob?.cancel()
        startJob = viewModelScope.launch {
            _ui.update {
                it.copy(loading = true, error = null, providerId = providerId)
            }

            val loaded = video ?: runCatching {
                container.catalogRepository.loadVideo(providerId, videoId)
            }.onSuccess { video = it }.getOrNull()

            val historyTitle = container.watchHistoryRepository.entries.value
                .firstOrNull { it.videoId == videoId }?.title
            _ui.update {
                it.copy(
                    title = loaded?.title ?: historyTitle ?: videoId,
                    providerName = container.providerRegistry.displayName(providerId),
                )
            }

            val statuses = runCatching { container.catalogRepository.providerStatuses() }
                .getOrDefault(emptyList())
            _ui.update { it.copy(statuses = statuses) }

            when (val result = container.streamResolver.resolve(providerId, videoId)) {
                is ResolutionResult.Success -> {
                    alternates = result.alternates
                    val startPosition = loaded?.let {
                        container.watchHistoryRepository.positionFor(it.uid)
                    } ?: 0L
                    val settings = container.settingsRepository.playback.value
                    _ui.update {
                        it.copy(
                            loading = false,
                            providerName = result.providerName,
                            sourceLabel = result.source.label,
                            error = null,
                        )
                    }
                    manager.prepare(
                        source = result.source,
                        startPositionMs = startPosition,
                        autoplay = settings.autoplay,
                        speed = settings.defaultSpeed,
                    )
                }
                is ResolutionResult.Failure -> _ui.update {
                    it.copy(
                        loading = false,
                        error = result.message,
                        providerName = container.providerRegistry.displayName(providerId),
                    )
                }
            }
        }
    }

    fun switchProvider(providerId: String) {
        if (providerId == _ui.value.providerId && _ui.value.error == null) return
        video = null
        alternates = emptyList()
        start(providerId)
    }

    fun refreshStatuses() {
        viewModelScope.launch {
            val statuses = runCatching { container.catalogRepository.providerStatuses() }
                .getOrDefault(_ui.value.statuses)
            _ui.update { it.copy(statuses = statuses) }
        }
    }

    fun retry() {
        val alternate = alternates.firstOrNull()
        if (alternate != null) {
            alternates = alternates.drop(1)
            _ui.update { it.copy(error = null, sourceLabel = alternate.label) }
            manager.prepare(
                source = alternate,
                startPositionMs = playback.value.positionMs,
                autoplay = true,
                speed = playback.value.speed,
            )
            return
        }
        if (_ui.value.error != null) {
            start(_ui.value.providerId)
        } else {
            manager.retryCurrentSource()
        }
    }

    fun togglePlayPause() = manager.togglePlayPause()

    fun pause() = manager.pause()

    fun seekTo(positionMs: Long) = manager.seekTo(positionMs)

    fun seekBy(offsetMs: Long) = manager.seekBy(offsetMs)

    fun setSpeed(speed: Float) = manager.setSpeed(speed)

    fun selectAudio(option: TrackOption) = manager.selectAudio(option)

    fun selectSubtitle(option: TrackOption) = manager.selectSubtitle(option)

    fun disableSubtitles() = manager.disableSubtitles()

    fun selectQuality(option: TrackOption) = manager.selectQuality(option)

    fun useAutomaticQuality() = manager.useAutomaticQuality()

    private fun recordProgress() {
        val current = video ?: return
        val state = playback.value
        if (state.durationMs <= 0) return
        if (state.positionMs <= 0) return
        container.watchHistoryRepository.record(current, state.positionMs, state.durationMs)
    }

    override fun onCleared() {
        recordProgress()
        manager.release()
        super.onCleared()
    }
}
