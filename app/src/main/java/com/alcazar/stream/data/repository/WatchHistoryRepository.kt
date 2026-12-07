package com.alcazar.stream.data.repository

import android.content.Context
import com.alcazar.stream.data.model.Video
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class HistoryEntry(
    val uid: String,
    val providerId: String,
    val videoId: String,
    val title: String,
    val posterUrl: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** Watch history and resume positions, kept locally. */
class WatchHistoryRepository(
    context: Context,
    private val json: Json,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    fun record(video: Video, positionMs: Long, durationMs: Long) {
        if (positionMs <= 0 && durationMs <= 0) return
        val entry = HistoryEntry(
            uid = video.uid,
            providerId = video.providerId,
            videoId = video.id,
            title = video.title,
            posterUrl = video.posterUrl,
            positionMs = positionMs.coerceAtLeast(0),
            durationMs = durationMs.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis(),
        )
        val next = (listOf(entry) + _entries.value.filterNot { it.uid == video.uid })
            .take(MAX_ENTRIES)
        _entries.value = next
        persist(next)
    }

    fun positionFor(uid: String): Long =
        _entries.value.firstOrNull { it.uid == uid }?.positionMs ?: 0L

    fun providerFor(uid: String): String? =
        _entries.value.firstOrNull { it.uid == uid }?.providerId

    fun clear() {
        _entries.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    private fun load(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<HistoryEntry>>(raw)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun persist(entries: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, json.encodeToString(entries)).apply()
    }

    private companion object {
        const val PREFS_NAME = "alcazar_history"
        const val KEY_HISTORY = "entries"
        const val MAX_ENTRIES = 30
    }
}
