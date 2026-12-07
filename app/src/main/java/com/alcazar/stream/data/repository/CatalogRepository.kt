package com.alcazar.stream.data.repository

import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.net.ProviderException
import com.alcazar.stream.data.provider.AvailabilityMode
import com.alcazar.stream.data.provider.ProviderAvailability
import com.alcazar.stream.data.provider.ProviderRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class ProviderStatus(
    val providerId: String,
    val displayName: String,
    val availability: ProviderAvailability,
) {
    val isAvailable: Boolean get() = availability is ProviderAvailability.Available
    val isDemo: Boolean
        get() = (availability as? ProviderAvailability.Available)?.mode == AvailabilityMode.DEMO
    val shortLabel: String
        get() = when (availability) {
            is ProviderAvailability.Available ->
                if (availability.mode == AvailabilityMode.DEMO) "Demo" else "Live"
            is ProviderAvailability.Unavailable -> "Unavailable"
        }
}

data class CatalogResult(
    val videos: List<Video>,
    val statuses: List<ProviderStatus>,
    val errors: List<String>,
)

/** Aggregates the independent provider slots into one catalog. */
class CatalogRepository(private val registry: ProviderRegistry) {

    suspend fun loadCatalog(): CatalogResult = coroutineScope {
        val adapters = registry.adapters()
        val statuses = adapters.map { adapter ->
            async {
                ProviderStatus(
                    providerId = adapter.id,
                    displayName = adapter.displayName,
                    availability = adapter.checkAvailability(),
                )
            }
        }.awaitAll()

        val errors = mutableListOf<String>()
        val catalogs = adapters.mapIndexed { index, adapter ->
            async {
                if (!statuses[index].isAvailable) return@async emptyList<Video>()
                try {
                    adapter.fetchCatalog()
                } catch (e: ProviderException) {
                    errors += "${adapter.displayName}: ${e.message}"
                    emptyList()
                } catch (e: Exception) {
                    errors += "${adapter.displayName}: ${e.message ?: "unexpected error"}"
                    emptyList()
                }
            }
        }.awaitAll()

        val byUid = LinkedHashMap<String, Video>()
        catalogs.flatten().forEach { video -> byUid.putIfAbsent(video.uid, video) }

        CatalogResult(
            videos = byUid.values.toList(),
            statuses = statuses,
            errors = errors.distinct(),
        )
    }

    suspend fun providerStatuses(): List<ProviderStatus> = coroutineScope {
        registry.adapters().map { adapter ->
            async {
                ProviderStatus(adapter.id, adapter.displayName, adapter.checkAvailability())
            }
        }.awaitAll()
    }

    suspend fun loadVideo(providerId: String, videoId: String): Video {
        val adapter = registry.adapter(providerId)
            ?: throw ProviderException(
                com.alcazar.stream.data.net.ProviderErrorKind.NOT_FOUND,
                "Unknown provider slot \"$providerId\".",
            )
        return adapter.fetchVideoDetails(videoId)
    }
}
