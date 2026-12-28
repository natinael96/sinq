package com.sinq.app.ui.common

import androidx.core.net.toUri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import com.sinq.app.ui.strings.Strings

/**
 * The passage itself plus context lines: where it's from ([kicker]), what it is ([title]),
 * and the day it belongs to ([dateLabel]).
 */
data class SharePayload(
    val body: String,
    val kicker: String? = null,
    val title: String? = null,
    val dateLabel: String? = null,
) {
    /** The payload as plain text, for the clipboard and the text share sheet. */
    fun asText(): String = buildString {
        kicker?.takeIf { it.isNotBlank() && it != title }?.let { append(it); append("\n") }
        val heading = listOfNotNull(title, dateLabel).joinToString(" — ")
        if (heading.isNotBlank()) {
            append(heading)
            append("\n\n")
        }
        append(body.trimEnd())
    }
}

/**
 * Copying and sharing prayer text. Everything that leaves the app carries the
 * same signature line, so a verse forwarded into a chat still says where it
 * came from.
 */
object Sharing {

    private const val TAG = "Sharing"

    /** The line appended to every shared or copied passage. */
    private const val SIGNATURE = "— ስንቅ"

    /** [body] with the app signature appended, separated by a blank line. */
    fun sign(body: String): String = body.trimEnd() + "\n\n" + SIGNATURE

    /**
     * Put [body] on the clipboard — unsigned. A share leaves for someone else
     * and says where it came from; a copy is the person quoting Scripture into
     * their own notes, and the app's name in it is only something to delete.
     * Android 13+ shows its own copy confirmation, so the toast is only for
     * older versions that show nothing.
     */
    fun copy(context: Context, body: String, s: Strings) {
        val clip = context.getSystemService(ClipboardManager::class.java) ?: return
        clip.setPrimaryClip(ClipData.newPlainText(SIGNATURE, body.trimEnd()))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, s.copiedToast, Toast.LENGTH_SHORT).show()
        }
    }

    /** Open the system share sheet with [body], signed. */
    fun share(
        context: Context,
        body: String,
        subject: String? = null,
        strings: Strings? = null,
    ): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sign(body))
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        return runCatching {
            context.startActivity(Intent.createChooser(send, null))
            true
        }.onFailure {
            Log.e(TAG, "Unable to open text share sheet", it)
            strings?.let { s -> Toast.makeText(context, s.shareFailed, Toast.LENGTH_SHORT).show() }
        }
            .getOrDefault(false)
    }
}

private const val SUPPORT_EMAIL = "natinael.96@gmail.com"

/** Opens the phone's own mail app on a letter to us; nothing is sent from here. */
fun writeToUs(context: Context, subject: String = "Sinq Feedback", body: String? = null) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = "mailto:$SUPPORT_EMAIL".toUri()
        putExtra(Intent.EXTRA_SUBJECT, subject)
        body?.let { putExtra(Intent.EXTRA_TEXT, it) }
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, com.sinq.app.R.string.external_link_unavailable, Toast.LENGTH_LONG).show() }
}

/** The same letter with the place already written in, for the reader to check and send. */
fun reportMistake(context: Context, place: String, s: Strings) =
    writeToUs(context, "Sinq: ${s.reportMistake}", s.reportMistakeBody(place))
