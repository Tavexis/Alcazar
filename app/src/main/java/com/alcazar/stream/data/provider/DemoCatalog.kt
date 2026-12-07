package com.alcazar.stream.data.provider

import com.alcazar.stream.data.model.SubtitleTrack
import com.alcazar.stream.data.model.StreamKind
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.model.VideoSource

/**
 * Built-in demo library used when a provider slot runs in demo mode.
 *
 * Every URL below is a public, openly published test stream used for development and
 * player verification (Blender open movies, W3C media tests, Mux, Apple and Shaka test assets).
 * These are NOT provider APIs: demo mode exists so playback can be exercised without an
 * authorised provider integration, and the UI labels it as such.
 */
object DemoCatalog {

    private const val POSTER_BASE = "file:///android_asset/posters/"
    private const val SUBTITLE_BASE = "asset:///subtitles/"

    private val sampleCaptions = listOf(
        SubtitleTrack("English (sample captions)", "en", "${SUBTITLE_BASE}sample_en.vtt"),
        SubtitleTrack("Español (muestra)", "es", "${SUBTITLE_BASE}sample_es.vtt"),
    )

    private data class DemoEntry(
        val id: String,
        val title: String,
        val description: String,
        val year: Int?,
        val posterFile: String,
        val genres: List<String>,
        val durationMinutes: Int?,
        val sources: List<VideoSource>,
    )

    private val entries: List<DemoEntry> = listOf(
        DemoEntry(
            id = "big-buck-bunny",
            title = "Big Buck Bunny",
            description = "Blender Foundation's open movie about a gentle giant rabbit who takes " +
                "revenge on three bullying rodents. Streamed here from public HLS, DASH and MP4 " +
                "test harnesses to verify adaptive playback.",
            year = 2008,
            posterFile = "big_buck_bunny.jpg",
            genres = listOf("Animation", "Comedy", "Family"),
            durationMinutes = 10,
            sources = listOf(
                VideoSource(
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    kind = StreamKind.HLS,
                    label = "HLS adaptive (Mux test stream)",
                    subtitles = sampleCaptions,
                ),
                VideoSource(
                    url = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd",
                    kind = StreamKind.DASH,
                    label = "MPEG-DASH adaptive (Akamai test asset)",
                    subtitles = sampleCaptions,
                ),
                VideoSource(
                    url = "https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/720/Big_Buck_Bunny_720_10s_1MB.mp4",
                    kind = StreamKind.MP4,
                    label = "Progressive MP4 (10s clip)",
                    qualityLabel = "720p",
                    subtitles = sampleCaptions,
                ),
            ),
        ),
        DemoEntry(
            id = "sintel",
            title = "Sintel",
            description = "The Blender Foundation's short fantasy film about a lone warrior and " +
                "her dragon companion. The public trailer is used to verify progressive MP4 playback.",
            year = 2010,
            posterFile = "sintel.jpg",
            genres = listOf("Animation", "Fantasy", "Adventure"),
            durationMinutes = 1,
            sources = listOf(
                VideoSource(
                    url = "https://media.w3.org/2010/05/sintel/trailer.mp4",
                    kind = StreamKind.MP4,
                    label = "Progressive MP4 (W3C media test)",
                    qualityLabel = "480p",
                    subtitles = sampleCaptions,
                ),
                VideoSource(
                    url = "https://download.blender.org/durian/trailer/sintel_trailer-720p.mp4",
                    kind = StreamKind.MP4,
                    label = "Progressive MP4, 720p (Blender)",
                    qualityLabel = "720p",
                ),
            ),
        ),
        DemoEntry(
            id = "bipbop",
            title = "BipBop",
            description = "Apple's public HLS reference stream. It exposes a master playlist with " +
                "multiple bitrate variants and is used to verify HLS switching and seeking.",
            year = null,
            posterFile = "bipbop.jpg",
            genres = listOf("Test stream", "HLS"),
            durationMinutes = 10,
            sources = listOf(
                VideoSource(
                    url = "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8",
                    kind = StreamKind.HLS,
                    label = "HLS adaptive (Apple reference)",
                ),
            ),
        ),
        DemoEntry(
            id = "angel-one",
            title = "Angel One",
            description = "A public Shaka Player demo asset used to exercise MPEG-DASH playback, " +
                "track enumeration and adaptive quality selection.",
            year = null,
            posterFile = "angel_one.jpg",
            genres = listOf("Test stream", "DASH"),
            durationMinutes = 1,
            sources = listOf(
                VideoSource(
                    url = "https://storage.googleapis.com/shaka-demo-assets/angel-one/dash.mpd",
                    kind = StreamKind.DASH,
                    label = "MPEG-DASH adaptive (Shaka demo asset)",
                ),
            ),
        ),
        DemoEntry(
            id = "big-buck-bunny-hls",
            title = "Big Buck Bunny: Dark Truths",
            description = "A second Big Buck Bunny HLS presentation published by the Shaka Player " +
                "project, useful for checking playlist parsing across different packagers.",
            year = 2008,
            posterFile = "dark_truths.jpg",
            genres = listOf("Animation", "Test stream", "HLS"),
            durationMinutes = 10,
            sources = listOf(
                VideoSource(
                    url = "https://storage.googleapis.com/shaka-demo-assets/bbb-dark-truths-hls/hls.m3u8",
                    kind = StreamKind.HLS,
                    label = "HLS adaptive (Shaka demo asset)",
                ),
            ),
        ),
    )

    /** Catalog as served by one demo-mode provider slot. */
    fun videosFor(providerId: String): List<Video> = entries.map { entry ->
        Video(
            providerId = providerId,
            id = entry.id,
            uid = "demo/${entry.id}",
            title = entry.title,
            description = entry.description,
            year = entry.year,
            posterUrl = "$POSTER_BASE${entry.posterFile}",
            backdropUrl = "$POSTER_BASE${entry.posterFile}",
            genres = entry.genres,
            durationMinutes = entry.durationMinutes,
            isDemo = true,
            sources = entry.sources,
        )
    }

    fun find(videoId: String): Video? = entries.firstOrNull { it.id == videoId }?.let { entry ->
        Video(
            providerId = "",
            id = entry.id,
            uid = "demo/${entry.id}",
            title = entry.title,
            description = entry.description,
            year = entry.year,
            posterUrl = "$POSTER_BASE${entry.posterFile}",
            backdropUrl = "$POSTER_BASE${entry.posterFile}",
            genres = entry.genres,
            durationMinutes = entry.durationMinutes,
            isDemo = true,
            sources = entry.sources,
        )
    }

    fun sourcesFor(videoId: String): List<VideoSource> =
        entries.firstOrNull { it.id == videoId }?.sources.orEmpty()

    fun withProvider(video: Video, providerId: String): Video = video.copy(providerId = providerId)
}
