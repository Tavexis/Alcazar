package com.alcazar.stream.data.repository

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.net.ProviderException
import com.alcazar.stream.data.provider.ProviderAdapter
import com.alcazar.stream.data.provider.ProviderAvailability
import com.alcazar.stream.data.provider.ProviderRegistry
import com.alcazar.stream.data.validation.SourceValidation
import com.alcazar.stream.data.validation.SourceValidator
import java.io.IOException

sealed interface ResolutionResult {
    data class Success(
        val providerId: String,
        val providerName: String,
        val source: VideoSource,
        val alternates: List<VideoSource>,
    ) : ResolutionResult

    data class Failure(
        val providerId: String,
        val message: String,
    ) : ResolutionResult
}

/**
 * Source selection pipeline: availability -> authorised source request -> validation -> delivery.
 * Never loops: each call performs exactly one resolution attempt.
 */
class StreamResolver(
    private val adapterProvider: (String) -> ProviderAdapter?,
) {
    constructor(registry: ProviderRegistry) : this({ registry.adapter(it) })

    suspend fun resolve(providerId: String, videoId: String): ResolutionResult {
        val adapter = adapterProvider(providerId)
            ?: return ResolutionResult.Failure(providerId, "Unknown provider slot \"$providerId\".")

        when (val availability = adapter.checkAvailability()) {
            is ProviderAvailability.Unavailable ->
                return ResolutionResult.Failure(
                    providerId,
                    "${adapter.displayName} is unavailable. ${availability.reason}",
                )
            is ProviderAvailability.Available -> Unit
        }

        val sources = try {
            adapter.resolveSources(videoId)
        } catch (e: ProviderException) {
            return ResolutionResult.Failure(
                providerId,
                e.message ?: "${adapter.displayName} could not resolve a source.",
            )
        } catch (e: IOException) {
            return ResolutionResult.Failure(
                providerId,
                "A network error occurred while resolving ${adapter.displayName}.",
            )
        }

        if (sources.isEmpty()) {
            return ResolutionResult.Failure(
                providerId,
                "${adapter.displayName} returned no playback sources for this title.",
            )
        }

        var firstInvalidReason: String? = null
        val valid = sources.mapNotNull { source ->
            when (val result = SourceValidator.validate(source)) {
                is SourceValidation.Valid -> result.source
                is SourceValidation.Invalid -> {
                    if (firstInvalidReason == null) firstInvalidReason = result.reason
                    null
                }
            }
        }

        if (valid.isEmpty()) {
            return ResolutionResult.Failure(
                providerId,
                "${adapter.displayName} returned a source that was rejected: ${firstInvalidReason ?: "invalid URL"}",
            )
        }

        val ordered = valid.sortedBy { kindPriority(it) }
        return ResolutionResult.Success(
            providerId = adapter.id,
            providerName = adapter.displayName,
            source = ordered.first(),
            alternates = ordered.drop(1),
        )
    }

    private fun kindPriority(source: VideoSource): Int = when (source.kind) {
        StreamKind.HLS -> 0
        StreamKind.DASH -> 1
        StreamKind.MP4 -> 2
        StreamKind.UNKNOWN -> 3
    }
}
