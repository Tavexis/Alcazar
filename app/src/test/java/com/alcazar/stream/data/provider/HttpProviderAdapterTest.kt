package com.alcazar.stream.data.provider

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.net.ProviderErrorKind
import com.alcazar.stream.data.net.ProviderException
import com.alcazar.stream.data.validation.SourceValidation
import com.alcazar.stream.data.validation.SourceValidator
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class HttpProviderAdapterTest {

    private lateinit var server: MockWebServer
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .callTimeout(3, TimeUnit.SECONDS)
        .build()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun adapter(config: ProviderConfig) =
        HttpProviderAdapter(config, client, json, requireHttps = false)

    private fun liveConfig(token: String = "") = ProviderConfig(
        id = "light",
        displayName = "Light",
        enabled = true,
        demoMode = false,
        baseUrl = server.url("/").toString(),
        apiToken = token,
    )

    @Test
    fun `demo mode is available without an endpoint and serves verifiable sources`() = runTest {
        val provider = adapter(ProviderConfig("light", "Light"))
        val availability = provider.checkAvailability()
        assertEquals(ProviderAvailability.Available(AvailabilityMode.DEMO), availability)

        val catalog = provider.fetchCatalog()
        assertEquals(5, catalog.size)
        assertTrue(catalog.all { it.isDemo && it.providerId == "light" })

        val sources = provider.resolveSources("big-buck-bunny")
        assertTrue(sources.isNotEmpty())
        sources.forEach { source ->
            assertTrue(SourceValidator.validate(source) is SourceValidation.Valid)
        }
    }

    @Test
    fun `live provider reports available when health check succeeds`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"ok"}"""))
        val availability = adapter(liveConfig()).checkAvailability()

        assertEquals(ProviderAvailability.Available(AvailabilityMode.LIVE), availability)
        val request = server.takeRequest()
        assertEquals("/v1/health", request.path)
    }

    @Test
    fun `auth failure is surfaced without leaking token`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"nope"}"""))
        val availability = adapter(liveConfig(token = "super-secret")).checkAvailability()

        assertTrue(availability is ProviderAvailability.Unavailable)
        val reason = (availability as ProviderAvailability.Unavailable).reason
        assertTrue(reason.contains("credentials"))
        assertTrue(!reason.contains("super-secret"))
        assertEquals("Bearer super-secret", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `missing endpoint is reported as missing integration`() = runTest {
        val availability = adapter(liveConfig().copy(baseUrl = "")).checkAvailability()
        assertTrue(availability is ProviderAvailability.Unavailable)
        assertTrue((availability as ProviderAvailability.Unavailable).missingIntegration)
    }

    @Test
    fun `catalog and sources follow the documented contract`() = runTest {
        val provider = adapter(liveConfig())

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"items":[
                  {"id":"m1","title":"Movie One","year":2021,"genres":["Drama"],
                   "posterUrl":"https://cdn.example.com/p1.jpg","durationMinutes":101},
                  {"id":"m2","title":"Movie Two","year":2022}
                ]}
                """.trimIndent(),
            ),
        )
        val catalog = provider.fetchCatalog()
        assertEquals(2, catalog.size)
        assertEquals("light:m1", catalog[0].uid)
        assertEquals(2021, catalog[0].year)
        assertEquals(listOf("Drama"), catalog[0].genres)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"sources":[{"url":"https://cdn.example.com/master.m3u8","type":"HLS",
                             "label":"Adaptive HLS","quality":"auto",
                             "subtitles":[{"url":"https://cdn.example.com/en.vtt","language":"en","label":"English"}]}]}
                """.trimIndent(),
            ),
        )
        val sources = provider.resolveSources("m1")
        assertEquals(1, sources.size)
        assertEquals(StreamKind.HLS, sources[0].kind)
        assertEquals("Adaptive HLS", sources[0].label)
        assertEquals(1, sources[0].subtitles.size)
    }

    @Test
    fun `server errors map to typed provider failures`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        val error = runCatching { adapter(liveConfig()).fetchCatalog() }.exceptionOrNull()

        assertNotNull(error)
        assertTrue(error is ProviderException)
        assertEquals(ProviderErrorKind.SERVER, (error as ProviderException).kind)
    }

    @Test
    fun `rate limiting maps to a typed provider failure`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        val error = runCatching { adapter(liveConfig()).fetchCatalog() }.exceptionOrNull()

        assertTrue(error is ProviderException)
        assertEquals(ProviderErrorKind.RATE_LIMIT, (error as ProviderException).kind)
    }

    @Test
    fun `disabled provider does not make network calls`() = runTest {
        val availability = adapter(liveConfig().copy(enabled = false)).checkAvailability()
        assertEquals(
            ProviderAvailability.Unavailable("Disabled in Settings."),
            availability,
        )
        assertEquals(0, server.requestCount)
    }
}
