package com.alcazar.stream.data.validation

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.VideoSource
import java.net.URI
import java.net.URISyntaxException

sealed interface SourceValidation {
    data class Valid(val source: VideoSource) : SourceValidation
    data class Invalid(val reason: String) : SourceValidation
}

/**
 * Validates provider-supplied playback URLs before they reach ExoPlayer.
 * Only HTTPS sources are accepted; credentials embedded in URLs are rejected.
 */
object SourceValidator {

    private const val ASSET_PREFIX = "file:///android_asset/"
    private const val ASSET_SCHEME_PREFIX = "asset:///"

    fun inferKind(url: String): StreamKind {
        val path = try {
            URI(url.trim()).path
        } catch (e: URISyntaxException) {
            null
        }?.lowercase() ?: return StreamKind.UNKNOWN
        return when {
            path.endsWith(".m3u8") -> StreamKind.HLS
            path.endsWith(".mpd") -> StreamKind.DASH
            path.endsWith(".mp4") || path.endsWith(".m4v") -> StreamKind.MP4
            else -> StreamKind.UNKNOWN
        }
    }

    /** Maps a provider's declared container (MIME type or shorthand) to a stream kind. */
    fun parseKind(declared: String?, url: String): StreamKind {
        val normalised = declared?.trim()?.lowercase().orEmpty()
        val fromDeclaration = when {
            normalised.startsWith("hls") -> StreamKind.HLS
            normalised.contains("m3u8") -> StreamKind.HLS
            normalised.contains("mpegurl") -> StreamKind.HLS
            normalised.startsWith("dash") -> StreamKind.DASH
            normalised.contains("mpd") -> StreamKind.DASH
            normalised.contains("dash+xml") -> StreamKind.DASH
            normalised.startsWith("mp4") -> StreamKind.MP4
            normalised.contains("progressive") -> StreamKind.MP4
            normalised.contains("video/mp4") -> StreamKind.MP4
            else -> StreamKind.UNKNOWN
        }
        if (fromDeclaration != StreamKind.UNKNOWN) return fromDeclaration
        val inferred = inferKind(url)
        return if (inferred != StreamKind.UNKNOWN) inferred else StreamKind.UNKNOWN
    }

    fun validate(source: VideoSource, allowHttpForTesting: Boolean = false): SourceValidation {
        val raw = source.url.trim()
        if (raw.isEmpty()) return SourceValidation.Invalid("The source URL is empty.")

        val uri = try {
            URI(raw)
        } catch (e: URISyntaxException) {
            return SourceValidation.Invalid("The source URL is malformed.")
        }

        val scheme = uri.scheme?.lowercase()
        val isHttps = scheme == "https"
        val isTestHttp = allowHttpForTesting && scheme == "http"
        if (!isHttps && !isTestHttp) {
            return SourceValidation.Invalid("Only HTTPS playback sources are allowed.")
        }
        if (uri.host.isNullOrBlank()) {
            return SourceValidation.Invalid("The source URL has no host.")
        }
        if (uri.userInfo != null) {
            return SourceValidation.Invalid("Source URLs must not embed credentials.")
        }

        val kind = if (source.kind == StreamKind.UNKNOWN) inferKind(raw) else source.kind
        if (kind == StreamKind.UNKNOWN) {
            return SourceValidation.Invalid("Unsupported stream format.")
        }

        return SourceValidation.Valid(source.copy(url = raw, kind = kind))
    }

    /** Subtitles may come from HTTPS or from the app's own bundled assets. */
    fun isAllowedSubtitleUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.startsWith(ASSET_PREFIX, ignoreCase = true)) return true
        if (trimmed.startsWith(ASSET_SCHEME_PREFIX, ignoreCase = true)) return true
        return try {
            URI(trimmed).scheme?.lowercase() == "https"
        } catch (e: URISyntaxException) {
            false
        }
    }
}
