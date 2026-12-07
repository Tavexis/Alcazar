package com.alcazar.stream.data.validation

import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.VideoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceValidatorTest {

    private fun source(url: String, kind: StreamKind = StreamKind.UNKNOWN) =
        VideoSource(url = url, kind = kind, label = "test")

    @Test
    fun `https hls source is accepted`() {
        val result = SourceValidator.validate(source("https://cdn.example.com/live/master.m3u8"))
        assertTrue(result is SourceValidation.Valid)
        assertEquals(StreamKind.HLS, (result as SourceValidation.Valid).source.kind)
    }

    @Test
    fun `http source is rejected`() {
        val result = SourceValidator.validate(source("http://cdn.example.com/live/master.m3u8"))
        assertTrue(result is SourceValidation.Invalid)
        assertTrue((result as SourceValidation.Invalid).reason.contains("HTTPS"))
    }

    @Test
    fun `file and data urls are rejected`() {
        assertTrue(SourceValidator.validate(source("file:///sdcard/movie.mp4")) is SourceValidation.Invalid)
        assertTrue(SourceValidator.validate(source("data:video/mp4;base64,AAAA")) is SourceValidation.Invalid)
    }

    @Test
    fun `credentials embedded in url are rejected`() {
        val result = SourceValidator.validate(source("https://user:pass@cdn.example.com/master.m3u8"))
        assertTrue(result is SourceValidation.Invalid)
        assertTrue((result as SourceValidation.Invalid).reason.contains("credentials"))
    }

    @Test
    fun `declared type is mapped to stream kind`() {
        assertEquals(StreamKind.DASH, SourceValidator.parseKind("DASH", "https://cdn.example.com/manifest"))
        assertEquals(StreamKind.HLS, SourceValidator.parseKind("application/vnd.apple.mpegurl", "https://cdn.example.com/x"))
        assertEquals(StreamKind.MP4, SourceValidator.parseKind("progressive", "https://cdn.example.com/x"))
        assertEquals(StreamKind.MP4, SourceValidator.parseKind(null, "https://cdn.example.com/movie.mp4?token=1"))
    }

    @Test
    fun `unknown format without extension is rejected`() {
        val result = SourceValidator.validate(source("https://cdn.example.com/playback/12345"))
        assertTrue(result is SourceValidation.Invalid)
        assertEquals("Unsupported stream format.", (result as SourceValidation.Invalid).reason)
    }

    @Test
    fun `asset subtitles are allowed but arbitrary files are not`() {
        assertTrue(SourceValidator.isAllowedSubtitleUrl("file:///android_asset/subtitles/sample_en.vtt"))
        assertTrue(SourceValidator.isAllowedSubtitleUrl("asset:///subtitles/sample_en.vtt"))
        assertTrue(SourceValidator.isAllowedSubtitleUrl("https://cdn.example.com/sub.vtt"))
        assertTrue(!SourceValidator.isAllowedSubtitleUrl("file:///sdcard/sub.vtt"))
    }
}
