package com.alcazar.stream.data.provider

import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource

enum class AvailabilityMode { LIVE, DEMO }

/** Result of an availability probe for one provider slot. */
sealed interface ProviderAvailability {
    data class Available(val mode: AvailabilityMode) : ProviderAvailability
    data class Unavailable(
        val reason: String,
        /**
         * True when the slot has no authorised API configured/documentation supplied.
         * Used to distinguish "not integrated yet" from a transient runtime failure.
         */
        val missingIntegration: Boolean = false,
    ) : ProviderAvailability
}

/**
 * Contract every streaming provider slot implements.
 *
 * Implementations must only talk to endpoints their operator explicitly authorises for
 * third-party access, and must never bypass DRM or authentication.
 */
interface ProviderAdapter {
    val id: String
    val displayName: String

    suspend fun checkAvailability(): ProviderAvailability

    /** Titles the provider exposes for this app. */
    suspend fun fetchCatalog(): List<Video>

    /** Full metadata for one title. */
    suspend fun fetchVideoDetails(videoId: String): Video

    /** Authorised playback sources for one title. */
    suspend fun resolveSources(videoId: String): List<VideoSource>
}
