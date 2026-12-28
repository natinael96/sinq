package com.sinq.app.ui.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.sinq.app.ui.strings.Strings
import java.io.File
import java.io.FileOutputStream

/**
 * Generates and shares traditional Ethiopian manuscript cards (የብራና ሰሌዳ).
 *
 * Guarantees per Section 8:
 * - Every card includes the source reference (book, chapter, verse) and edition name.
 * - App attribution watermark ("— ስንቅ") is governed by the Settings toggle (on by default),
 *   while the source reference remains always present.
 */
enum class CardAspectRatio(val label: String, val width: Int, val height: Int) {
    SQUARE("Square (1:1)", 1080, 1080),
    STORY("Story (9:16)", 1080, 1920);
}

/** The three grounds a passage can be shared on. */
enum class CardLook(val ground: Int, val ink: Int, val rubric: Int, val border: Int, val muted: Int) {
    GREEN(0xFF0E3B31.toInt(), 0xFFFAF7EF.toInt(), 0xFFE0BC65.toInt(), 0xFFA88D4C.toInt(), 0xFFC3D0CA.toInt()),
    PARCHMENT(0xFFFAF7EF.toInt(), 0xFF1C1B1F.toInt(), 0xFF931A1D.toInt(), 0xFFD6C7A1.toInt(), 0xFF5C5749.toInt()),
    BLACK(0xFF000000.toInt(), 0xFFEDE7D9.toInt(), 0xFFE0BC65.toInt(), 0xFF5F5230.toInt(), 0xFFA9A293.toInt()),
}

object ManuscriptCardGenerator {

    private const val TAG = "ManuscriptCardGenerator"
    private const val CARD_WIDTH = 1080
    private const val MIN_CARD_HEIGHT = 1080
    private const val PADDING = 72

    private const val FOOTER = 140

    private fun bodyLayout(passage: Passage, format: CopyFormat, ratio: CardAspectRatio, ink: Int): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = if (ratio == CardAspectRatio.STORY) 46f else 42f
            typeface = Typeface.DEFAULT
            textAlign = Paint.Align.LEFT
        }
        val text = PassageFormat.body(passage, format).ifBlank { "..." }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, ratio.width - PADDING * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(16f, 1.3f)
            .setIncludePad(false)
            .build()
    }

    private fun headerHeight(passage: Passage) = if (PassageFormat.heading(passage).isNullOrBlank()) 40 else 130

    /** The passage as it will be drawn: whole, or in two when one picture cannot hold it. */
    fun parts(passage: Passage, format: CopyFormat, ratio: CardAspectRatio): List<Passage> {
        val room = ratio.height - PADDING * 2 - FOOTER - headerHeight(passage)
        return if (bodyLayout(passage, format, ratio, 0).height <= room) listOf(passage) else PassageFormat.halves(passage)
    }

    fun renderBitmap(
        passage: Passage,
        format: CopyFormat,
        ratio: CardAspectRatio = CardAspectRatio.SQUARE,
        look: CardLook = CardLook.PARCHMENT,
    ): Bitmap {
        val cardWidth = ratio.width

        // 1. Text paints
        val rubricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.rubric
            textSize = if (ratio == CardAspectRatio.STORY) 42f else 38f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        val referencePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.muted
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.LEFT
        }

        val watermarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.rubric
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }

        val headingText = PassageFormat.heading(passage) ?: ""
        val referenceText = PassageFormat.cardReference(passage)
        val attributionText = PassageFormat.cardAttribution(format)

        val bodyLayout = bodyLayout(passage, format, ratio, look.ink)

        val headerHeight = headerHeight(passage)
        val footerHeight = FOOTER
        val totalBlockHeight = headerHeight + bodyLayout.height + footerHeight

        val cardHeight = when (ratio) {
            CardAspectRatio.SQUARE -> maxOf(MIN_CARD_HEIGHT, totalBlockHeight + (PADDING * 2))
            CardAspectRatio.STORY -> maxOf(ratio.height, totalBlockHeight + (PADDING * 2))
        }

        val startY = when (ratio) {
            CardAspectRatio.STORY -> ((cardHeight - totalBlockHeight) / 2f).coerceAtLeast(PADDING.toFloat())
            CardAspectRatio.SQUARE -> {
                if (cardHeight > totalBlockHeight + (PADDING * 2)) {
                    ((cardHeight - totalBlockHeight) / 2f).coerceAtLeast(PADDING.toFloat())
                } else {
                    PADDING.toFloat()
                }
            }
        }

        val bitmap = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw the ground
        canvas.drawColor(look.ground)

        // Draw double gold fillet framing
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.border
            style = Paint.Style.STROKE
        }

        // Outer border
        borderPaint.strokeWidth = 6f
        canvas.drawRect(28f, 28f, cardWidth - 28f, cardHeight - 28f, borderPaint)

        // Inner border
        borderPaint.strokeWidth = 2f
        canvas.drawRect(42f, 42f, cardWidth - 42f, cardHeight - 42f, borderPaint)

        // Draw ornamental corner rosettes (፨)
        val rosettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.rubric
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("፨", 35f, 48f, rosettePaint)
        canvas.drawText("፨", cardWidth - 35f, 48f, rosettePaint)
        canvas.drawText("፨", 35f, cardHeight - 34f, rosettePaint)
        canvas.drawText("፨", cardWidth - 35f, cardHeight - 34f, rosettePaint)

        // Draw Header / Heading
        var currentY = startY + 30f
        if (headingText.isNotBlank()) {
            canvas.drawText("✦  $headingText  ✦", cardWidth / 2f, currentY + 30f, rubricPaint)
            currentY += headerHeight
        } else {
            currentY += 40f
        }

        // Draw Body text
        canvas.save()
        canvas.translate(PADDING.toFloat(), currentY)
        bodyLayout.draw(canvas)
        canvas.restore()

        // Draw Footer: source reference is ALWAYS present
        val footerY = if (ratio == CardAspectRatio.STORY) {
            maxOf(cardHeight - PADDING.toFloat(), currentY + bodyLayout.height + 80f)
                .coerceAtMost(cardHeight - 40f)
        } else {
            cardHeight - PADDING.toFloat()
        }
        if (referenceText.isNotBlank()) {
            canvas.drawText(referenceText, PADDING.toFloat(), footerY, referencePaint)
        }

        // Draw Watermark attribution if enabled by settings toggle
        if (attributionText != null) {
            canvas.drawText(attributionText, cardWidth - PADDING.toFloat(), footerY, watermarkPaint)
        }

        return bitmap
    }

    /**
     * Draws [passages] one card each, writes them to the local cache, and opens the Android share sheet.
     */
    fun shareCards(
        context: Context,
        passages: List<Passage>,
        format: CopyFormat,
        ratio: CardAspectRatio,
        look: CardLook,
        strings: Strings,
    ): Boolean {
        return runCatching {
            val shareDir = File(context.cacheDir, "shares").apply { mkdirs() }
            val uris = passages.mapIndexed { i, passage ->
                val imageFile = File(shareDir, if (i == 0) "manuscript_card.png" else "manuscript_card_${i + 1}.png")
                FileOutputStream(imageFile).use { out ->
                    renderBitmap(passage, format, ratio, look).compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
            }
            val shareIntent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/png"
                if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.first())
                else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_SUBJECT, PassageFormat.heading(passages.first()) ?: "ስንቅ")
            }

            context.startActivity(Intent.createChooser(shareIntent, strings.sharePicture))
            true
        }.onFailure {
            Log.e(TAG, "Failed to share manuscript card", it)
            Toast.makeText(context, strings.shareFailed, Toast.LENGTH_SHORT).show()
        }.getOrDefault(false)
    }
}
