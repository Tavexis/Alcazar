package com.alcazar.stream.data.provider

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.validation.SourceValidation
import com.alcazar.stream.data.validation.SourceValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoCatalogTest {

    @Test
    fun `demo catalog exposes unique titles through every slot`() {
        val videos = DemoCatalog.videosFor("light")
        assertEquals(5, videos.size)
        assertEquals(videos.size, videos.map { it.title }.distinct().size)
        assertTrue(videos.all { it.isDemo && it.uid.startsWith("demo/") })
    }

    @Test
    fun `every demo source is a valid https stream`() {
        val videos = DemoCatalog.videosFor("light")
        val sources = videos.flatMap { it.sources }
        assertTrue(sources.isNotEmpty())
        sources.forEach { source ->
            val validation = SourceValidator.validate(source)
            assertTrue("Rejected demo source ${source.url}: $validation", validation is SourceValidation.Valid)
        }
    }

    @Test
    fun `demo catalog covers hls dash and mp4`() {
        val kinds = DemoCatalog.videosFor("light")
            .flatMap { it.sources }
            .map { it.kind }
            .toSet()
        assertTrue("HLS missing", StreamKind.HLS in kinds)
        assertTrue("DASH missing", StreamKind.DASH in kinds)
        assertTrue("MP4 missing", StreamKind.MP4 in kinds)
    }
}
