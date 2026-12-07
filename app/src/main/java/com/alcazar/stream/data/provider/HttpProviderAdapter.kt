package com.alcazar.stream.data.provider

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.SubtitleTrack
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.net.ProviderErrorKind
import com.alcazar.stream.data.net.ProviderException
import com.alcazar.stream.data.validation.SourceValidator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InterruptedIOException
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * HTTP-backed provider adapter for the documented provider contract.
 *
 * Endpoint, token and demo flag all come from [ProviderConfig]; nothing is hardcoded per
 * provider. When no authorised endpoint is supplied the adapter reports a missing integration
 * instead of pretending to be connected.
 */
class HttpProviderAdapter(
    private val config: ProviderConfig,
    private val client: OkHttpClient,
    private val json: Json,
    private val requireHttps: Boolean = true,
) : ProviderAdapter {

    override val id: String get() = config.id
    override val displayName: String get() = config.displayName

    override suspend fun checkAvailability(): ProviderAvailability = withContext(Dispatchers.IO) {
        when {
            !config.enabled -> ProviderAvailability.Unavailable("Disabled in Settings.")
            config.demoMode -> ProviderAvailability.Available(AvailabilityMode.DEMO)
            config.baseUrl.isBlank() -> ProviderAvailability.Unavailable(
                "No authorised $displayName API configured. Add the operator-supplied base URL in Settings.",
                missingIntegration = true,
            )
            else -> {
                val base = normalizedBaseUrl()
                    ?: return@withContext ProviderAvailability.Unavailable(
                        "The $displayName endpoint must be a valid HTTPS URL.",
                        missingIntegration = true,
                    )
                try {
                    execute("$base/v1/health")
                    ProviderAvailability.Available(AvailabilityMode.LIVE)
                } catch (e: ProviderException) {
                    ProviderAvailability.Unavailable(e.message ?: "$displayName is unavailable.")
                }
            }
        }
    }

    override suspend fun fetchCatalog(): List<Video> = withContext(Dispatchers.IO) {
        ensureUsable()
        if (config.demoMode) {
            DemoCatalog.videosFor(config.id)
        } else {
            getJson<ProviderCatalogDto>("/v1/catalog").items.map { it.toVideo(config.id) }
        }
    }

    override suspend fun fetchVideoDetails(videoId: String): Video = withContext(Dispatchers.IO) {
        ensureUsable()
        if (config.demoMode) {
            val video = DemoCatalog.find(videoId)
                ?: throw ProviderException(
                    ProviderErrorKind.NOT_FOUND,
                    "$displayName has no title with id \"$videoId\" in demo mode.",
                )
            DemoCatalog.withProvider(video, config.id)
        } else {
            getJson<ProviderItemDto>("/v1/items/${pathSegment(videoId)}").toVideo(config.id)
        }
    }

    override suspend fun resolveSources(videoId: String): List<VideoSource> = withContext(Dispatchers.IO) {
        ensureUsable()
        if (config.demoMode) {
            val sources = DemoCatalog.sourcesFor(videoId)
            if (sources.isEmpty()) {
                throw ProviderException(
                    ProviderErrorKind.NOT_FOUND,
                    "$displayName has no demo source for \"$videoId\".",
                )
            }
            sources
        } else {
            getJson<ProviderSourcesDto>("/v1/items/${pathSegment(videoId)}/sources")
                .sources
                .map { it.toVideoSource() }
        }
    }

    private fun ensureUsable() {
        if (!config.enabled) {
            throw ProviderException(ProviderErrorKind.INVALID_CONFIGURATION, "$displayName is disabled in Settings.")
        }
    }

    private fun normalizedBaseUrl(): String? {
        val raw = config.baseUrl.trim().removeSuffix("/")
        if (raw.isEmpty()) return null
        val url = raw.toHttpUrlOrNull() ?: return null
        if (requireHttps && !url.isHttps) return null
        return url.toString().trimEnd('/')
    }

    private fun endpoint(): String = normalizedBaseUrl() ?: throw ProviderException(
        ProviderErrorKind.INVALID_CONFIGURATION,
        "$displayName has no valid ${if (requireHttps) "HTTPS " else ""}endpoint configured.",
    )

    private inline fun <reified T> getJson(path: String): T {
        val payload = execute(endpoint() + path)
        return try {
            json.decodeFromString<T>(payload)
        } catch (e: SerializationException) {
            throw ProviderException(
                ProviderErrorKind.INVALID_RESPONSE,
                "$displayName returned a response that does not match the documented provider contract.",
                e,
            )
        } catch (e: IllegalArgumentException) {
            throw ProviderException(
                ProviderErrorKind.INVALID_RESPONSE,
                "$displayName returned an unreadable response.",
                e,
            )
        }
    }

    private fun execute(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .apply {
                config.apiToken.trim().takeIf { it.isNotEmpty() }?.let { token ->
                    header("Authorization", "Bearer $token")
                }
            }
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ProviderException(httpKind(response.code), httpMessage(response.code))
                }
                response.body?.string().orEmpty()
            }
        } catch (e: ProviderException) {
            throw e
        } catch (e: InterruptedIOException) {
            throw ProviderException(
                ProviderErrorKind.TIMEOUT,
                "$displayName did not respond in time. Please try again.",
                e,
            )
        } catch (e: UnknownHostException) {
            throw ProviderException(
                ProviderErrorKind.NETWORK,
                "$displayName could not be reached. Check your connection and the endpoint.",
                e,
            )
        } catch (e: IOException) {
            throw ProviderException(
                ProviderErrorKind.NETWORK,
                "A network error occurred while contacting $displayName.",
                e,
            )
        }
    }

    private fun httpKind(code: Int): ProviderErrorKind = when {
        code == 401 || code == 403 -> ProviderErrorKind.AUTH
        code == 404 -> ProviderErrorKind.NOT_FOUND
        code == 429 -> ProviderErrorKind.RATE_LIMIT
        code >= 500 -> ProviderErrorKind.SERVER
        else -> ProviderErrorKind.HTTP
    }

    private fun httpMessage(code: Int): String = when (code) {
        401, 403 -> "$displayName rejected the credentials. Verify the provider token in Settings."
        404 -> "$displayName does not expose the requested resource."
        429 -> "$displayName rate-limited this request. Please wait before trying again."
        in 500..599 -> "$displayName is having server trouble (HTTP $code)."
        else -> "$displayName returned HTTP $code."
    }

    private fun pathSegment(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

private fun ProviderItemDto.toVideo(providerId: String): Video = Video(
    providerId = providerId,
    id = id,
    uid = "$providerId:$id",
    title = title,
    description = description,
    year = year,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    genres = genres,
    durationMinutes = durationMinutes,
    isDemo = false,
)

private fun ProviderSourceDto.toVideoSource(): VideoSource {
    val kind = SourceValidator.parseKind(type, url)
    return VideoSource(
        url = url,
        kind = if (kind == StreamKind.UNKNOWN) StreamKind.UNKNOWN else kind,
        label = label.ifBlank { kind.name },
        qualityLabel = quality,
        subtitles = subtitles
            .filter { SourceValidator.isAllowedSubtitleUrl(it.url) }
            .map { SubtitleTrack(label = it.label.ifBlank { it.language }, language = it.language, url = it.url) },
    )
}
