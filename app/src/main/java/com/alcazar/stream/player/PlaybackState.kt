package com.alcazar.stream.player

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
)

data class TrackOptions(
    val audio: List<TrackOption> = emptyList(),
    val subtitles: List<TrackOption> = emptyList(),
    val videoQualities: List<TrackOption> = emptyList(),
    val subtitlesEnabled: Boolean = false,
    val selectedQuality: String = "Auto",
)

data class PlaybackError(
    val message: String,
    val retryable: Boolean = true,
)

data class PlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val speed: Float = 1f,
    val tracks: TrackOptions = TrackOptions(),
    val error: PlaybackError? = null,
    val ended: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
)
