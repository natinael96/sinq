package com.sinq.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sinq.app.model.CommunionPlan
import com.sinq.app.model.EveningReview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

private val Context.devotionDataStore by preferencesDataStore(name = "devotion")

/**
 * The evening review and the preparation for Holy Communion. Like
 * [PenanceRepository] this is its own store and absent from [BackupRepository]:
 * the page says the notes stay on this phone, so they do.
 */
object DevotionRepository {

    private val KEY_REVIEW = stringPreferencesKey("evening_review")
    private val KEY_COMMUNION = stringPreferencesKey("communion_plan")
    private val KEY_ROPE_VIBRATES = booleanPreferencesKey("rope_vibrates")
    private val KEY_ROPE_VOLUME = booleanPreferencesKey("rope_volume_keys")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** One at a time and in order, and not tied to a page: a note typed just before leaving is still saved. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    fun review(context: Context): Flow<EveningReview> =
        context.devotionDataStore.data.map { it.read(KEY_REVIEW, EveningReview.serializer()) ?: EveningReview() }

    fun communion(context: Context): Flow<CommunionPlan> =
        context.devotionDataStore.data.map { it.read(KEY_COMMUNION, CommunionPlan.serializer()) ?: CommunionPlan() }

    fun updateReview(context: Context, change: (EveningReview) -> EveningReview) =
        update(context, KEY_REVIEW, EveningReview.serializer(), EveningReview(), change)

    /** Past notes go when the app is opened, whether or not the review is. */
    suspend fun clearPastReview(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val today = EveningReview.dayAt(now)
        val kept = review(context).first()
        if (kept.notes.isNotEmpty() && kept.day != today.toString()) updateReview(context) { it.forDay(today) }
    }

    fun updateCommunion(context: Context, change: (CommunionPlan) -> CommunionPlan) =
        update(context, KEY_COMMUNION, CommunionPlan.serializer(), CommunionPlan(), change)

    fun ropeVibrates(context: Context): Flow<Boolean> = context.devotionDataStore.data.map { it[KEY_ROPE_VIBRATES] ?: true }

    fun setRopeVibrates(context: Context, on: Boolean) = set(context, KEY_ROPE_VIBRATES, on)

    /** Off until asked for: it takes the volume buttons from everything else. */
    fun ropeVolumeKeys(context: Context): Flow<Boolean> = context.devotionDataStore.data.map { it[KEY_ROPE_VOLUME] ?: false }

    fun setRopeVolumeKeys(context: Context, on: Boolean) = set(context, KEY_ROPE_VOLUME, on)

    private fun set(context: Context, key: Preferences.Key<Boolean>, on: Boolean) {
        val app = context.applicationContext
        writes.launch { runCatching { app.devotionDataStore.edit { it[key] = on } } }
    }

    private fun <T> Preferences.read(key: Preferences.Key<String>, serializer: KSerializer<T>): T? =
        this[key]?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }

    private fun <T> update(
        context: Context,
        key: Preferences.Key<String>,
        serializer: KSerializer<T>,
        empty: T,
        change: (T) -> T,
    ) {
        val app = context.applicationContext
        writes.launch {
            runCatching { app.devotionDataStore.edit { it[key] = json.encodeToString(serializer, change(it.read(key, serializer) ?: empty)) } }
        }
    }
}
