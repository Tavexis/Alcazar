package com.alcazar.stream.data.repository

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource
import com.alcazar.stream.data.provider.AvailabilityMode
import com.alcazar.stream.data.provider.ProviderAdapter
import com.alcazar.stream.data.provider.ProviderAvailability
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamResolverTest {

    private class FakeAdapter(
        override val id: String = "light",
        override val displayName: String = "Light",
        private val availability: ProviderAvailability = ProviderAvailability.Available(AvailabilityMode.DEMO),
        private val sources: List<VideoSource> = emptyList(),
    ) : ProviderAdapter {
        override suspend fun checkAvailability(): ProviderAvailability = availability
        override suspend fun fetchCatalog(): List<Video> = emptyList()
        override suspend fun fetchVideoDetails(videoId: String): Video = error("not used")
        override suspend fun resolveSources(videoId: String): List<VideoSource> = sources
    }

    private fun resolver(adapter: ProviderAdapter) = StreamResolver { id ->
        if (id == adapter.id) adapter else null
    }

    @Test
    fun `unavailable provider fails with a meaningful message`() = runTest {
        val adapter = FakeAdapter(
            availability = ProviderAvailability.Unavailable("No authorised API configured.", true),
        )
        val result = resolver(adapter).resolve("light", "m1")

        assertTrue(result is ResolutionResult.Failure)
        val message = (result as ResolutionResult.Failure).message
        assertTrue(message.contains("unavailable"))
        assertTrue(message.contains("No authorised API configured."))
    }

    @Test
    fun `unknown provider is rejected`() = runTest {
        val result = StreamResolver { null }.resolve("ghost", "m1")
        assertTrue(result is ResolutionResult.Failure)
    }

    @Test
    fun `hls is preferred over dash and mp4`() = runTest {
        val adapter = FakeAdapter(
            sources = listOf(
                VideoSource("https://cdn.example.com/movie.mp4", StreamKind.MP4, "MP4"),
                VideoSource("https://cdn.example.com/manifest.mpd", StreamKind.DASH, "DASH"),
                VideoSource("https://cdn.example.com/master.m3u8", StreamKind.HLS, "HLS"),
            ),
        )
        val result = resolver(adapter).resolve("light", "m1")

        assertTrue(result is ResolutionResult.Success)
        val success = result as ResolutionResult.Success
        assertEquals(StreamKind.HLS, success.source.kind)
        assertEquals(2, success.alternates.size)
        assertEquals(StreamKind.DASH, success.alternates[0].kind)
    }

    @Test
    fun `insecure or malformed sources are rejected`() = runTest {
        val adapter = FakeAdapter(
            sources = listOf(
                VideoSource("http://cdn.example.com/master.m3u8", StreamKind.HLS, "Insecure"),
                VideoSource("not a url", StreamKind.MP4, "Broken"),
            ),
        )
        val result = resolver(adapter).resolve("light", "m1")

        assertTrue(result is ResolutionResult.Failure)
        assertTrue((result as ResolutionResult.Failure).message.contains("rejected"))
    }

    @Test
    fun `empty source list fails instead of looping`() = runTest {
        val result = resolver(FakeAdapter()).resolve("light", "m1")
        assertTrue(result is ResolutionResult.Failure)
        assertTrue((result as ResolutionResult.Failure).message.contains("no playback sources"))
    }
}
