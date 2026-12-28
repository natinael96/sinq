package com.sinq.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sinq.app.model.Bookmark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.userDataStore by preferencesDataStore(name = "user_data")

/** Bookmarks (section-level), recently opened hours, and per-hour scroll memory. */
object UserDataRepository {

    private const val MAX_RECENTS = 4
    private const val MAX_RECENT_SEARCHES = 8

    private val KEY_BOOKMARKS = stringPreferencesKey("bookmarks_json")
    private val KEY_RECENTS = stringPreferencesKey("recents_json")
    private val KEY_PROGRESS = stringPreferencesKey("progress_json")
    private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_json")

    // encodeDefaults keeps every field in the stored JSON (a bookmark with
    // sectionIndex 0 would otherwise omit it, which older app versions — whose
    // model has no default — fail to decode, wiping the list on downgrade).
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val bookmarkListSerializer = ListSerializer(Bookmark.serializer())
    private val stringListSerializer = ListSerializer(String.serializer())

    // ---- Bookmarks ----

    fun bookmarks(context: Context): Flow<List<Bookmark>> =
        context.userDataStore.data.map { prefs ->
            prefs[KEY_BOOKMARKS]?.let {
                runCatching { json.decodeFromString(bookmarkListSerializer, it) }.getOrNull()
            } ?: emptyList()
        }

    // Identity is the (hourId, sectionId) pair: sectionId alone is not unique —
    // a psalm added into an hour shares its "ps_N" id with the Psalter's copy,
    // and matching by id only made one toggle delete the other's bookmark.
    suspend fun toggleBookmark(context: Context, bookmark: Bookmark) {
        context.userDataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let {
                runCatching { json.decodeFromString(bookmarkListSerializer, it) }.getOrNull()
            } ?: emptyList()
            val next = if (current.any { it.hourId == bookmark.hourId && it.sectionId == bookmark.sectionId }) {
                current.filterNot { it.hourId == bookmark.hourId && it.sectionId == bookmark.sectionId }
            } else {
                current + bookmark
            }
            prefs[KEY_BOOKMARKS] = json.encodeToString(bookmarkListSerializer, next)
        }
    }

    /** Add restored bookmarks that aren't already present, keyed by (hour, section). */
    suspend fun mergeBookmarks(context: Context, restored: List<Bookmark>) {
        if (restored.isEmpty()) return
        context.userDataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let {
                runCatching { json.decodeFromString(bookmarkListSerializer, it) }.getOrNull()
            } ?: emptyList()
            val have = current.mapTo(mutableSetOf()) { it.hourId to it.sectionId }
            val next = current + restored.filter { (it.hourId to it.sectionId) !in have }
            prefs[KEY_BOOKMARKS] = json.encodeToString(bookmarkListSerializer, next)
        }
    }

    suspend fun setBookmarks(context: Context, bookmarks: List<Bookmark>) {
        context.userDataStore.edit { prefs ->
            prefs[KEY_BOOKMARKS] = json.encodeToString(bookmarkListSerializer, bookmarks)
        }
    }

    suspend fun removeBookmark(context: Context, hourId: String, sectionId: String) {
        context.userDataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let {
                runCatching { json.decodeFromString(bookmarkListSerializer, it) }.getOrNull()
            } ?: emptyList()
            prefs[KEY_BOOKMARKS] = json.encodeToString(
                bookmarkListSerializer,
                current.filterNot { it.hourId == hourId && it.sectionId == sectionId },
            )
        }
    }

    // ---- Recents ----

    fun recents(context: Context): Flow<List<String>> =
        context.userDataStore.data.map { prefs ->
            prefs[KEY_RECENTS]?.let {
                runCatching { json.decodeFromString(stringListSerializer, it) }.getOrNull()
            } ?: emptyList()
        }

    suspend fun recordRecent(context: Context, hourId: String) {
        context.userDataStore.edit { prefs ->
            val current = prefs[KEY_RECENTS]?.let {
                runCatching { json.decodeFromString(stringListSerializer, it) }.getOrNull()
            } ?: emptyList()
            val next = (listOf(hourId) + current.filterNot { it == hourId }).take(MAX_RECENTS)
            prefs[KEY_RECENTS] = json.encodeToString(stringListSerializer, next)
        }
    }

    // ---- Recent searches (most recent first) ----

    fun recentSearches(context: Context): Flow<List<String>> =
        context.userDataStore.data.map { prefs ->
            prefs[KEY_RECENT_SEARCHES]?.let {
                runCatching { json.decodeFromString(stringListSerializer, it) }.getOrNull()
            } ?: emptyList()
        }

    suspend fun addRecentSearch(context: Context, query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        context.userDataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_SEARCHES]?.let {
                runCatching { json.decodeFromString(stringListSerializer, it) }.getOrNull()
            } ?: emptyList()
            val next = (listOf(q) + current.filterNot { it.equals(q, ignoreCase = true) })
                .take(MAX_RECENT_SEARCHES)
            prefs[KEY_RECENT_SEARCHES] = json.encodeToString(stringListSerializer, next)
        }
    }

    suspend fun clearRecentSearches(context: Context) {
        context.userDataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
    }

    @kotlinx.serialization.Serializable
    data class ReaderPosition(val sectionId: String, val index: Int, val offset: Int = 0)

    private val KEY_READER_POSITIONS = stringPreferencesKey("reader_positions_json")

    suspend fun readerPosition(context: Context, hourId: String): ReaderPosition? {
        val raw = context.userDataStore.data.first()[KEY_READER_POSITIONS] ?: return null
        return runCatching { json.decodeFromString<Map<String, ReaderPosition>>(raw)[hourId] }.getOrNull()
    }

    internal fun resolvePosition(position: ReaderPosition?, sectionIds: List<String>, fallback: Int): Int =
        position?.sectionId?.let { sectionIds.indexOf(it).takeIf { index -> index >= 0 } }
            ?: fallback.coerceIn(0, (sectionIds.size - 1).coerceAtLeast(0))

    // ---- Scroll memory (hourId -> section index) ----

    suspend fun savedPosition(context: Context, hourId: String): Int {
        val map = context.userDataStore.data.first()[KEY_PROGRESS]?.let {
            runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
        } ?: emptyMap()
        return map[hourId] ?: 0
    }

    suspend fun savePosition(context: Context, hourId: String, index: Int, sectionId: String? = null, offset: Int = 0) {
        context.userDataStore.edit { prefs ->
            if (sectionId != null) {
                val positions = runCatching {
                    json.decodeFromString<Map<String, ReaderPosition>>(prefs[KEY_READER_POSITIONS] ?: "{}")
                }.getOrDefault(emptyMap())
                prefs[KEY_READER_POSITIONS] = json.encodeToString(positions +
                    (hourId to ReaderPosition(sectionId, index, offset.coerceAtLeast(0))))
            }
            val map = prefs[KEY_PROGRESS]?.let {
                runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
            } ?: emptyMap()
            prefs[KEY_PROGRESS] = json.encodeToString(map + (hourId to index))
        }
    }

    /** The last Bible chapter or psalm read, which መጻሕፍት offers to continue. */
    const val LAST_SCRIPTURE = "scripture:last"

    /** The last book of the shelf that was open, by its id. */
    const val LAST_BOOK = "book:last"

    /** Every reader's kept place, for the lists that show how far a book has been read. */
    fun positions(context: Context): Flow<Map<String, ReaderPosition>> =
        context.userDataStore.data.map { prefs ->
            runCatching { json.decodeFromString<Map<String, ReaderPosition>>(prefs[KEY_READER_POSITIONS] ?: "{}") }
                .getOrDefault(emptyMap())
        }

    /** A chapter lately read, and the day it was. */
    @kotlinx.serialization.Serializable
    data class RecentChapter(val book: String, val chapter: Int, val epochDay: Long)

    private val KEY_RECENT_CHAPTERS = stringPreferencesKey("recent_chapters_json")
    private const val MAX_RECENT_CHAPTERS = 4

    private fun recentChaptersIn(raw: String?): List<RecentChapter> =
        runCatching { json.decodeFromString<List<RecentChapter>>(raw ?: "[]") }.getOrDefault(emptyList())

    fun recentChapters(context: Context): Flow<List<RecentChapter>> =
        context.userDataStore.data.map { recentChaptersIn(it[KEY_RECENT_CHAPTERS]) }

    /** Keeps the place in Scripture as a whole, and the chapter among the latest read. */
    suspend fun saveLastScripture(context: Context, bookKey: String, chapter: Int, verse: Int = 0) {
        savePosition(context, LAST_SCRIPTURE, chapter, bookKey, verse)
        context.userDataStore.edit { prefs ->
            val now = RecentChapter(bookKey, chapter, java.time.LocalDate.now().toEpochDay())
            val rest = recentChaptersIn(prefs[KEY_RECENT_CHAPTERS])
                .filterNot { it.book == bookKey && it.chapter == chapter }
            prefs[KEY_RECENT_CHAPTERS] = json.encodeToString((listOf(now) + rest).take(MAX_RECENT_CHAPTERS))
        }
    }

    private val KEY_SCRIPTURE_POSITIONS = stringPreferencesKey("scripture_verse_positions_json")

    fun scriptureVerseKey(edition: String, bookKey: String, chapter: Int, verse: Int): String =
        "scripture:$edition:$bookKey:$chapter:$verse"

    suspend fun scripturePosition(context: Context, bookKey: String, chapter: Int): String? {
        val raw = context.userDataStore.data.first()[KEY_SCRIPTURE_POSITIONS] ?: return null
        val map = runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull() ?: return null
        return map["$bookKey:$chapter"]
    }

    suspend fun saveScripturePosition(
        context: Context,
        bookKey: String,
        chapter: Int,
        verse: Int,
        edition: String = ScriptureRepository.BIBLE_EDITION,
    ) {
        val key = "$bookKey:$chapter"
        val verseKey = scriptureVerseKey(edition, bookKey, chapter, verse)
        context.userDataStore.edit { prefs ->
            val map = runCatching {
                json.decodeFromString<Map<String, String>>(prefs[KEY_SCRIPTURE_POSITIONS] ?: "{}")
            }.getOrDefault(emptyMap())
            prefs[KEY_SCRIPTURE_POSITIONS] = json.encodeToString(map + (key to verseKey))
        }
    }
}
