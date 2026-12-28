package com.sinq.app.ui.reading

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.sinq.app.R
import java.io.File
import kotlin.math.ceil

/** One heading of the map and the books under it, as the picture draws them. */
internal class MapPictureGroup(val title: String, val books: List<ReadingMapBook>)

private const val COLUMNS = 8
private const val WIDTH = 1080
private const val EDGE = 64f
private const val GAP = 10f
private const val HEAD = 64f

/** The whole map on one card: green ground, gold for what has been read. */
internal fun mapPicture(context: Context, title: String, line: String, groups: List<MapPictureGroup>): Bitmap {
    val cell = (WIDTH - 2 * EDGE - (COLUMNS - 1) * GAP) / COLUMNS
    val rows = groups.sumOf { ceil(it.books.size / COLUMNS.toDouble()).toInt() }
    val height = (230 + groups.size * HEAD + rows * (cell * 0.72f + GAP) + 110).toInt()
    val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFF0E3B31.toInt())
    val face = runCatching { ResourcesCompat.getFont(context, R.font.abyssinica_sil) }.getOrNull()
    fun ink(size: Float, color: Long, center: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face; textSize = size; this.color = color.toInt()
        textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
    }
    canvas.drawText(title, EDGE, 110f, ink(56f, 0xFFF4F1E4))
    canvas.drawText(line, EDGE, 165f, ink(32f, 0xFFE0BC65))
    var y = 215f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val high = cell * 0.72f
    groups.forEach { group ->
        canvas.drawText(group.title, EDGE, y + 38f, ink(28f, 0xFFB9CCC0))
        y += HEAD
        group.books.chunked(COLUMNS).forEach { row ->
            row.forEachIndexed { i, book ->
                val x = EDGE + i * (cell + GAP)
                val part = if (book.chapters > 0) book.read / book.chapters.toFloat() else 0f
                fill.color = 0xFF1D4D42.toInt()
                canvas.drawRoundRect(RectF(x, y, x + cell, y + high), 14f, 14f, fill)
                if (part > 0f) {
                    canvas.save()
                    canvas.clipRect(x, y + high * (1 - part), x + cell, y + high)
                    fill.color = if (part >= 1f) 0xFFE0BC65.toInt() else 0xFF7F7F4B.toInt()
                    canvas.drawRoundRect(RectF(x, y, x + cell, y + high), 14f, 14f, fill)
                    canvas.restore()
                }
                canvas.drawText(
                    book.short, x + cell / 2, y + high / 2 + 10f,
                    ink(26f, if (part >= 1f) 0xFF0E3B31 else 0xFFEDE8D9, center = true),
                )
            }
            y += high + GAP
        }
    }
    canvas.drawText("ስንቅ", WIDTH / 2f, height - 44f, ink(32f, 0xFFE0BC65, center = true))
    return bitmap
}

/** Hands the picture to the phone's own share sheet; it is made here and sent nowhere. */
internal fun shareMapPicture(context: Context, bitmap: Bitmap, title: String): Boolean = runCatching {
    val file = File(File(context.cacheDir, "shares").apply { mkdirs() }, "reading_map.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            title,
        ),
    )
    true
}.getOrDefault(false)
