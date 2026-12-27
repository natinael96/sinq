package com.sinq.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Entity(tableName = "corpus_docs")
data class CorpusDocEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String,
    val target_id: String,
    val source_label: String,
    val target_index: Int,
    val title: String,
    val route: String,
    val haystack: String,
    val verse_starts: String? = null,
    val verse_numbers: String? = null,
)

@Dao
interface CorpusDao {
    @Query("SELECT * FROM corpus_docs WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun page(after: Long, limit: Int): List<CorpusDocEntity>

    /** The whole corpus, a page at a time so no page outgrows a cursor window. */
    suspend fun all(): List<CorpusDocEntity> = buildList {
        while (true) {
            val rows = page(after = lastOrNull()?.id ?: 0, limit = 200)
            if (rows.isEmpty()) break
            addAll(rows)
        }
    }

    @Query("SELECT count(*) FROM corpus_docs")
    suspend fun count(): Int
}

@Database(entities = [CorpusDocEntity::class], version = 1, exportSchema = false)
abstract class CorpusDatabase : RoomDatabase() {
    abstract fun corpusDao(): CorpusDao

    private val populateMutex = Mutex()

    /**
     * Checks if the search corpus database is populated and up to date for the
     * installed app version. If empty or stale (e.g. first launch or app update),
     * re-indexes bundled JSON assets into the database.
     */
    suspend fun ensurePopulated(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentVersion = com.sinq.app.BuildConfig.VERSION_CODE
        if (prefs.getInt(KEY_INDEXED_VERSION, -1) == currentVersion && corpusDao().count() > 0) {
            return
        }
        populateMutex.withLock {
            if (prefs.getInt(KEY_INDEXED_VERSION, -1) != currentVersion || corpusDao().count() == 0) {
                app.deleteDatabase(OLD_NAME)
                CorpusIndexer.populate(app, this)
                prefs.edit().putInt(KEY_INDEXED_VERSION, currentVersion).apply()
            }
        }
    }

    companion object {
        private const val NAME = "sinq_corpus_2.db"

        /** Up to 1.9.2: held a second, folded copy of every text and an FTS index. */
        private const val OLD_NAME = "sinq_corpus.db"
        private const val PREFS_NAME = "sinq_corpus_meta"
        private const val KEY_INDEXED_VERSION = "indexed_version_code"

        @Volatile
        private var instance: CorpusDatabase? = null

        fun get(context: Context): CorpusDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CorpusDatabase::class.java,
                    NAME,
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { instance = it }
            }
    }
}
