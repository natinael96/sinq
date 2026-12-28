package com.sinq.app.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing

/**
 * Sharing a passage: the picture as it will leave, on one of three grounds, or
 * the words alone. A passage too long for one picture is shown, and shared, as two.
 */
@Composable
fun ManuscriptCardPreviewSheet(
    passage: Passage,
    format: CopyFormat,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val s = LocalStrings.current
    var look by rememberSaveable { mutableStateOf(CardLook.GREEN) }
    var ratio by rememberSaveable { mutableStateOf(CardAspectRatio.SQUARE) }
    val parts = remember(passage, format, ratio) { ManuscriptCardGenerator.parts(passage, format, ratio) }
    val pictures = remember(parts, look) {
        parts.map { ManuscriptCardGenerator.renderBitmap(it, format, ratio, look).asImageBitmap() }
    }

    SinqSheet(s.shareAction, onDismiss) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pictures.forEach { picture ->
                Image(
                    picture, contentDescription = PassageFormat.heading(passage),
                    modifier = Modifier.weight(1f, fill = false).heightIn(max = 340.dp)
                        .aspectRatio(picture.width.toFloat() / picture.height, matchHeightConstraintsFirst = pictures.size == 1)
                        .clip(MaterialTheme.shapes.medium),
                )
            }
        }
        if (parts.size > 1) Text(
            s.shareSplit, Modifier.padding(top = Spacing.sm),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(CardLook.GREEN to s.lookGreen, CardLook.PARCHMENT to s.lookParchment, CardLook.BLACK to s.lookBlack).forEach { (value, name) ->
                SelectPill(name, look == value, { look = value }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(CardAspectRatio.SQUARE to s.shapeSquare, CardAspectRatio.STORY to s.shapeTall).forEach { (value, name) ->
                SelectPill(name, ratio == value, { ratio = value }, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SinqSoftButton(
                {
                    Sharing.share(context, PassageFormat.text(passage, format), PassageFormat.heading(passage), s)
                    onDismiss()
                },
                Modifier.weight(1f),
            ) { Text(s.asText) }
            SinqPrimaryButton(
                {
                    ManuscriptCardGenerator.shareCards(context, parts, format, ratio, look, s)
                    onDismiss()
                },
                Modifier.weight(1f),
            ) { Text(if (parts.size > 1) s.sharePictures else s.sharePicture) }
        }
    }
}
