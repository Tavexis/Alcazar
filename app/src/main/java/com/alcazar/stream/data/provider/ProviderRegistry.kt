package com.alcazar.stream.data.provider

import com.alcazar.stream.data.repository.SettingsRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/** Builds a fresh adapter per configured slot so settings changes apply immediately. */
class ProviderRegistry(
    private val settings: SettingsRepository,
    private val client: OkHttpClient,
    private val json: Json,
) {
    fun adapters(): List<ProviderAdapter> =
        settings.providerConfigs.value.map { HttpProviderAdapter(it, client, json) }

    fun adapter(providerId: String): ProviderAdapter? =
        adapters().firstOrNull { it.id == providerId }

    fun displayName(providerId: String): String =
        settings.providerConfigs.value.firstOrNull { it.id == providerId }?.displayName
            ?: providerId.replaceFirstChar { it.uppercase() }
}
