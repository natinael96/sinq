package com.sinq.app.data

import android.content.Context
import com.sinq.app.model.KidaseIndex
import com.sinq.app.model.KidaseText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Loads the bundled መጽሐፈ ቅዳሴ, one text of one edition at a time. */
object KidaseRepository {

    const val AMHARIC = "am"
    const val GEEZ = "ge"

    /** The order of service, whose texts are read one after another. */
    const val ORDER = "order"

    private const val DIR = "content/kidase"
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var index: KidaseIndex? = null

    suspend fun index(context: Context): KidaseIndex =
        index ?: withContext(Dispatchers.IO) {
            json.decodeFromString<KidaseIndex>(read(context, "$DIR/index.json")).also { index = it }
        }

    suspend fun text(context: Context, id: String, edition: String): KidaseText = withContext(Dispatchers.IO) {
        json.decodeFromString(read(context, "$DIR/$edition/$id.json"))
    }

    private fun read(context: Context, path: String): String =
        context.applicationContext.assets.open(path).use { it.readBytes().decodeToString() }
}
