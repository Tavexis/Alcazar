package com.alcazar.stream.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.validation.SourceValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Owns the single ExoPlayer instance and translates it into immutable UI state.
 *
 * Audio focus is handled by ExoPlayer. Playback errors trigger at most one automatic retry for
 * transient network failures; after that the UI shows the failure and the user decides.
 */
class Media3PlayerManager(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    var currentSource: VideoSource? = null
        private set

    private var autoRetryUsed = false
    private var released = false
    private var progressJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()

        override fun onPlaybackStateChanged(playbackState: Int) {
            publish()
            if (playbackState == Player.STATE_ENDED) {
                _state.update { it.copy(ended = true, isPlaying = false, isBuffering = false) }
            }
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) = publish()

        override fun onVideoSizeChanged(videoSize: VideoSize) = publish()

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = publish()

        override fun onPlayerError(error: PlaybackException) = handlePlayerError(error)
    }

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        setHandleAudioBecomingNoisy(true)
        addListener(listener)
    }

    init {
        startProgressUpdates()
    }

    fun prepare(source: VideoSource, startPositionMs: Long, autoplay: Boolean, speed: Float = 1f) {
        if (released) return
        currentSource = source
        autoRetryUsed = false
        _state.update {
            it.copy(
                error = null,
                ended = false,
                isBuffering = true,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = 0L,
            )
        }
        player.setMediaItem(buildMediaItem(source), startPositionMs.coerceAtLeast(0L))
        player.setPlaybackSpeed(speed)
        player.playWhenReady = autoplay
        player.prepare()
        publish()
    }

    fun play() {
        if (released) return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        player.play()
    }

    fun pause() {
        if (!released) player.pause()
    }

    fun togglePlayPause() {
        if (released) return
        if (player.isPlaying || player.playWhenReady) {
            player.pause()
        } else {
            play()
        }
    }

    fun seekTo(positionMs: Long) {
        if (released) return
        val duration = sanitizedDuration()
        val target = if (duration > 0) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun seekBy(offsetMs: Long) {
        seekTo(player.currentPosition + offsetMs)
    }

    fun setSpeed(speed: Float) {
        if (released) return
        val clamped = speed.coerceIn(0.25f, 3f)
        player.setPlaybackSpeed(clamped)
        publish()
    }

    /** Retry the current source once at the current position. */
    fun retryCurrentSource() {
        val source = currentSource ?: return
        prepare(source, player.currentPosition.coerceAtLeast(0L), autoplay = true, speed = _state.value.speed)
    }

    fun selectAudio(option: TrackOption) = applyTrackOverride(C.TRACK_TYPE_AUDIO, option)

    fun selectSubtitle(option: TrackOption) = applyTrackOverride(C.TRACK_TYPE_TEXT, option)

    fun selectQuality(option: TrackOption) = applyTrackOverride(C.TRACK_TYPE_VIDEO, option)

    fun disableSubtitles() {
        if (released) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        publish()
    }

    fun useAutomaticQuality() {
        if (released) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .build()
        publish()
    }

    private fun applyTrackOverride(trackType: Int, option: TrackOption) {
        if (released) return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        publish()
    }

    fun release() {
        if (released) return
        released = true
        progressJob?.cancel()
        scope.cancel()
        player.removeListener(listener)
        player.release()
    }

    private fun buildMediaItem(source: VideoSource): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(source.url)
            .setMediaId(source.url)

        when (source.kind) {
            StreamKind.HLS -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamKind.DASH -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamKind.MP4 -> builder.setMimeType(MimeTypes.VIDEO_MP4)
            StreamKind.UNKNOWN -> Unit
        }

        val subtitleConfigs = source.subtitles
            .filter { SourceValidator.isAllowedSubtitleUrl(it.url) }
            .map { track ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.url))
                    .setMimeType(subtitleMimeType(track.url))
                    .setLanguage(track.language)
                    .setLabel(track.label)
                    .build()
            }

        if (subtitleConfigs.isNotEmpty()) {
            builder.setSubtitleConfigurations(subtitleConfigs)
        }

        return builder.build()
    }

    private fun subtitleMimeType(url: String): String = when {
        url.substringBefore('?').endsWith(".srt", ignoreCase = true) -> MimeTypes.APPLICATION_SUBRIP
        url.substringBefore('?').endsWith(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
        else -> MimeTypes.TEXT_VTT
    }

    private fun handlePlayerError(error: PlaybackException) {
        val source = currentSource
        if (!autoRetryUsed && source != null && isTransient(error)) {
            autoRetryUsed = true
            _state.update { it.copy(error = null, isBuffering = true) }
            scope.launch {
                delay(RETRY_DELAY_MS)
                if (released) return@launch
                val resumeAt = player.currentPosition.coerceAtLeast(0L)
                player.setMediaItem(buildMediaItem(source), resumeAt)
                player.playWhenReady = true
                player.prepare()
            }
            return
        }

        _state.update {
            it.copy(
                error = PlaybackError(friendlyMessage(error), retryable = true),
                isBuffering = false,
                isPlaying = false,
            )
        }
    }

    private fun isTransient(error: PlaybackException): Boolean = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_TIMEOUT,
        -> true
        else -> false
    }

    private fun friendlyMessage(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "The stream server returned an HTTP error. The source may have expired."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_TIMEOUT,
        -> "The stream could not be reached. Check your connection."
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "The stream file was not found at the provider's URL."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        -> "This stream could not be parsed. The provider may have changed the format."
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        -> "This device cannot decode the stream's video format."
        else -> error.message ?: "Playback failed (${error.errorCodeName})."
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                if (!released) publishPosition()
                delay(500)
            }
        }
    }

    private fun publishPosition() {
        val duration = sanitizedDuration()
        _state.update {
            it.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
                speed = player.playbackParameters.speed,
                ended = player.playbackState == Player.STATE_ENDED,
                tracks = buildTrackOptions(),
            )
        }
    }

    private fun publish() {
        val duration = sanitizedDuration()
        _state.update {
            it.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                speed = player.playbackParameters.speed,
                tracks = buildTrackOptions(),
                ended = player.playbackState == Player.STATE_ENDED,
            )
        }
    }

    private fun sanitizedDuration(): Long {
        val duration = player.duration
        return if (duration == C.TIME_UNSET || duration < 0) 0L else duration
    }

    private fun buildTrackOptions(): TrackOptions {
        val groups = player.currentTracks.groups
        val audio = mutableListOf<TrackOption>()
        val subtitles = mutableListOf<TrackOption>()
        val video = mutableListOf<TrackOption>()
        var subtitlesEnabled = false

        groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (trackIndex in 0 until group.length) {
                        if (group.isTrackSupported(trackIndex)) {
                            audio += TrackOption(
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = audioLabel(group.getTrackFormat(trackIndex)),
                                selected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (trackIndex in 0 until group.length) {
                        if (group.isTrackSelected(trackIndex)) subtitlesEnabled = true
                        if (group.isTrackSupported(trackIndex)) {
                            subtitles += TrackOption(
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = textLabel(group.getTrackFormat(trackIndex)),
                                selected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                }

                C.TRACK_TYPE_VIDEO -> {
                    for (trackIndex in 0 until group.length) {
                        if (group.isTrackSupported(trackIndex)) {
                            video += TrackOption(
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = videoLabel(group.getTrackFormat(trackIndex)),
                                selected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                }
            }
        }

        val distinctQualities = video.distinctBy { it.label }
        val selectedQuality = distinctQualities.firstOrNull { it.selected }?.label ?: "Auto"

        return TrackOptions(
            audio = audio.distinctBy { it.label },
            subtitles = subtitles,
            videoQualities = distinctQualities,
            subtitlesEnabled = subtitlesEnabled,
            selectedQuality = selectedQuality,
        )
    }

    private fun audioLabel(format: Format): String {
        val language = format.language?.takeIf { it.isNotBlank() && it != "und" }
            ?.let { runCatching { Locale.forLanguageTag(it).displayLanguage }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
        val channels = when (format.channelCount) {
            1 -> "Mono"
            2 -> "Stereo"
            in 3..8 -> "${format.channelCount} channels"
            else -> null
        }
        return listOfNotNull(language ?: "Audio", channels).joinToString(" · ")
    }

    private fun textLabel(format: Format): String =
        format.label
            ?: format.language?.takeIf { it.isNotBlank() && it != "und" }
            ?: "Subtitles"

    private fun videoLabel(format: Format): String = when {
        format.height > 0 -> "${format.height}p"
        format.bitrate > 0 -> "${format.bitrate / 1000} kbps"
        else -> "Auto"
    }

    private companion object {
        const val RETRY_DELAY_MS = 1_500L
    }
}
