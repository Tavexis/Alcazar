package com.alcazar.stream.data.model

/** Container/transport of a playback source. DRM-protected streams are intentionally unsupported. */
enum class StreamKind { HLS, DASH, MP4, UNKNOWN }

/** An external subtitle track advertised by a provider (or bundled demo captions). */
data class SubtitleTrack(
    val label: String,
    val language: String,
    val url: String,
)

/** A single playable source returned by an authorised provider API. */
data class VideoSource(
    val url: String,
    val kind: StreamKind,
    val label: String,
    val qualityLabel: String? = null,
    val subtitles: List<SubtitleTrack> = emptyList(),
)

/**
 * A catalog entry as exposed by one provider.
 *
 * [uid] is the app-wide identity of the entry. Demo entries share one identity across provider
 * slots (the same test title can be played from any slot); live entries are namespaced per provider.
 */
data class Video(
    val providerId: String,
    val id: String,
    val uid: String,
    val title: String,
    val description: String,
    val year: Int?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val genres: List<String>,
    val durationMinutes: Int?,
    val isDemo: Boolean,
    val sources: List<VideoSource> = emptyList(),
) {
    val displayYear: String? get() = year?.takeIf { it > 0 }?.toString()

    val durationLabel: String?
        get() = durationMinutes?.takeIf { it > 0 }?.let { "$it min" }

    val metaLine: String
        get() = listOfNotNull(displayYear, durationLabel, genres.firstOrNull()).joinToString(" · ")
}
