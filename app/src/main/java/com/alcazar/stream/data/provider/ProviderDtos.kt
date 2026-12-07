package com.alcazar.stream.data.provider

import kotlinx.serialization.Serializable

/**
 * Wire contract for a provider that has granted third-party access.
 * The operator documents these endpoints; the app ships none of them.
 */
@Serializable
data class ProviderCatalogDto(
    val items: List<ProviderItemDto> = emptyList(),
)

@Serializable
data class ProviderItemDto(
    val id: String,
    val title: String,
    val description: String = "",
    val year: Int? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val genres: List<String> = emptyList(),
    val durationMinutes: Int? = null,
)

@Serializable
data class ProviderSourcesDto(
    val sources: List<ProviderSourceDto> = emptyList(),
)

@Serializable
data class ProviderSourceDto(
    val url: String,
    val type: String? = null,
    val label: String = "",
    val quality: String? = null,
    val subtitles: List<ProviderSubtitleDto> = emptyList(),
)

@Serializable
data class ProviderSubtitleDto(
    val url: String,
    val label: String = "",
    val language: String = "und",
)
