package com.alcazar.stream.di

import android.content.Context
import com.alcazar.stream.data.provider.ProviderRegistry
import com.alcazar.stream.data.repository.CatalogRepository
import com.alcazar.stream.data.repository.SettingsRepository
import com.alcazar.stream.data.repository.StreamResolver
import com.alcazar.stream.data.repository.WatchHistoryRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manual dependency container; keeps networking, provider, UI and playback layers separate. */
class AppContainer(context: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    val settingsRepository = SettingsRepository(context, json)
    val watchHistoryRepository = WatchHistoryRepository(context, json)
    val providerRegistry = ProviderRegistry(settingsRepository, httpClient, json)
    val catalogRepository = CatalogRepository(providerRegistry)
    val streamResolver = StreamResolver(providerRegistry)
}
