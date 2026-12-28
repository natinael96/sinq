package com.sinq.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.theme.Spacing

/** A run of a saying: plain words, or one the source explains in {braces} after it. */
internal data class SayingPart(val text: String, val meaning: String? = null)

private val EXPLAINED = Regex("""([\p{L}’'-]+)\s*\{([^}]*)\}""")

/** The saying with each {explanation} taken off the page and tied to the word before it. */
internal fun sayingParts(raw: String): List<SayingPart> = buildList {
    var from = 0
    EXPLAINED.findAll(raw).forEach { match ->
        if (match.range.first > from) add(SayingPart(raw.substring(from, match.range.first)))
        add(SayingPart(match.groupValues[1], match.groupValues[2].trim()))
        from = match.range.last + 1
    }
    if (from < raw.length) add(SayingPart(raw.substring(from)))
}

/**
 * A saying set large. The desert's own words — accidie, synaxis — carry a dotted
 * line, and a tap says underneath what they mean.
 */
@Composable
internal fun SayingText(raw: String, style: TextStyle, modifier: Modifier = Modifier) {
    val parts = remember(raw) { sayingParts(raw.trim()) }
    var explained by remember(raw) { mutableStateOf<SayingPart?>(null) }
    var layout by remember(raw) { mutableStateOf<TextLayoutResult?>(null) }
    val gold = MaterialTheme.colorScheme.secondary
    val dotted = remember(parts) { mutableListOf<IntRange>() }
    val text = remember(parts) {
        dotted.clear()
        buildAnnotatedString {
            append("«")
            parts.forEach { part ->
                if (part.meaning == null) append(part.text) else {
                    val start = length
                    withLink(LinkAnnotation.Clickable(part.text) { explained = part.takeIf { explained != part } }) { append(part.text) }
                    dotted += start until length
                }
            }
            append("»")
        }
    }
    Column(modifier) {
        Text(
            text,
            style = style,
            color = MaterialTheme.colorScheme.onBackground,
            onTextLayout = { layout = it },
            modifier = Modifier.drawBehind {
                val at = layout ?: return@drawBehind
                dotted.forEach { word ->
                    word.groupBy { at.getLineForOffset(it) }.forEach { (line, letters) ->
                        val left = at.getBoundingBox(letters.first()).left
                        val right = at.getBoundingBox(letters.last()).right
                        val y = at.getLineBaseline(line) + 4.dp.toPx()
                        var x = left
                        while (x <= right) {
                            drawCircle(gold, 1.dp.toPx(), Offset(x, y))
                            x += 4.dp.toPx()
                        }
                    }
                }
            },
        )
        explained?.let {
            Text(
                "${it.text} — ${it.meaning}",
                style = MaterialTheme.typography.bodyMedium,
                color = gold,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
    }
}
