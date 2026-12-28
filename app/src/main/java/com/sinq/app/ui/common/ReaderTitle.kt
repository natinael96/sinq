package com.sinq.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import com.sinq.app.search.AmharicSearch
import com.sinq.app.ui.strings.LocalStrings
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.reading.geezNumeral
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont

/**
 * A reader's own name, and the way to move within it.
 *
 * The chapter used to be a strip of pills above the text, drawn on every screen
 * of every chapter whether or not anyone was changing chapters — and in
 * መዝሙረ ዳዊት it showed four of a hundred and fifty, so the common case was
 * scrolling it sideways. Here the chapter IS the title's second line: it says
 * where you are, and tapping it is how you go somewhere else. The row the strip
 * occupied goes back to the reading.
 *
 * [position] is what is at the top of the screen out of the whole — "፲፪ / ፵፭".
 * Where the content is countable that is a better answer to "where am I" than
 * any bar can give, and unlike the mark down the edge it is legible without
 * scrolling.
 */
@Composable
fun ReaderTitleBar(
    title: String,
    chapterLabel: String?,
    pickable: Boolean,
    onPick: () -> Unit,
    position: String? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.small)
                .then(if (pickable) Modifier.heightIn(min = 48.dp).clickable(onClick = onPick) else Modifier)
                .padding(horizontal = if (pickable) Spacing.xs else 0.dp, vertical = 2.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.inReadingFont(),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (chapterLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = Spacing.xxs),
                ) {
                    Text(
                        chapterLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (pickable) {
                        Spacer(Modifier.width(Spacing.xs))
                        Icon(
                            Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(IconSize.small),
                        )
                    }
                }
            }
        }
        if (position != null) {
            Spacer(Modifier.width(Spacing.sm))
            Text(
                position,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Whether the contents entry numbered [number] and named [label] answers [query]. */
internal fun contentsMatch(query: String, number: Int, label: String?): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (q.all { it.isDigit() }) return number.toString().startsWith(q)
    if (q.all { it in '፩'..'፼' }) return geezNumeral(number).startsWith(q)
    return label != null && AmharicSearch.fold(q) in AmharicSearch.fold(label)
}

/** Contents this short are seen at a glance and need no search. */
private const val SEARCH_ABOVE = 20

/**
 * What a reading holds, and the way to any part of it. The same sheet in every
 * reader, in two forms: numbers alone make a grid, names make a list.
 *
 * It opens at the part being read. [labelFor] returns null where a part has no
 * name; [numberFor] is for a reading that does not begin at one, as a day's
 * psalms do not. [marked] have been read. [groupFor] heads each run of parts
 * that share it, and [header] stands above them all.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ChapterSheet(
    count: Int,
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    marked: Set<Int> = emptySet(),
    numberFor: (Int) -> Int = { it + 1 },
    groupFor: (Int) -> String? = { null },
    header: (@Composable () -> Unit)? = null,
    labelFor: (Int) -> String? = { null },
) {
    val s = LocalStrings.current
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(count, query) { (0 until count).filter { contentsMatch(query, numberFor(it), labelFor(it)) } }
    val named = remember(count) { (0 until count).any { !labelFor(it).isNullOrBlank() } }
    val room = LocalConfiguration.current.screenHeightDp.dp * 0.6f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                .padding(horizontal = Spacing.screen),
        ) {
            Text(s.contents, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(Spacing.md))
            header?.invoke()
            if (count > SEARCH_ABOVE) {
                SoftField(query, { query = it }, s.contentsFind, Modifier.fillMaxWidth())
                Spacer(Modifier.height(Spacing.md))
            }
            if (shown.isEmpty()) {
                Text(s.noResults, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (named) {
                val at = (shown.indexOf(current) - 2).coerceAtLeast(0)
                LazyColumn(
                    state = rememberLazyListState(at),
                    modifier = Modifier.heightIn(max = room),
                    contentPadding = PaddingValues(bottom = Spacing.xxl),
                ) {
                    itemsIndexed(shown, key = { _, it -> it }) { n, i ->
                        val group = groupFor(i)
                        if (group != null && (n == 0 || groupFor(shown[n - 1]) != group)) {
                            SectionHeader(group, Modifier.padding(top = Spacing.md, bottom = Spacing.xs))
                        }
                        ContentsRow(geezNumeral(numberFor(i)), labelFor(i).orEmpty(), i == current, i in marked) { onPick(i) }
                    }
                }
            } else {
                NumberGrid(shown.map(numberFor), shown.indexOf(current), room, { shown[it] in marked }) { onPick(shown[it]) }
            }
        }
    }
}

@Composable
private fun ContentsRow(number: String, label: String, current: Boolean, read: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (current) gold.copy(alpha = 0.16f) else Color.Transparent)
            .selectable(selected = current, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(number, style = MaterialTheme.typography.labelLarge, color = gold, modifier = Modifier.widthIn(min = 44.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.inReadingFont(),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (read) {
            Icon(Icons.Outlined.Check, contentDescription = s.readingDone, tint = gold, modifier = Modifier.size(IconSize.small))
        }
    }
}

/**
 * Numbers in rows of [columns], each its own 48dp square. [current] is tinted
 * strongly, the ones [marked] says are read lightly; both are spoken as well.
 */
@Composable
fun NumberGrid(
    numbers: List<Int>,
    current: Int,
    maxHeight: Dp,
    marked: (Int) -> Boolean,
    columns: Int = 6,
    onPick: (Int) -> Unit,
) {
    val s = LocalStrings.current
    val gold = MaterialTheme.colorScheme.secondary
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = rememberLazyGridState((current - 2 * columns).coerceAtLeast(0) / columns * columns),
        modifier = Modifier.heightIn(max = maxHeight),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        contentPadding = PaddingValues(bottom = Spacing.xxl),
    ) {
        items(numbers.size, key = { numbers[it] }) { i ->
            val read = marked(i)
            NumberCell(
                label = geezNumeral(numbers[i]),
                fill = when {
                    i == current -> gold
                    read -> gold.copy(alpha = 0.22f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                },
                ink = if (i == current) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                spoken = if (read) "${geezNumeral(numbers[i])}፣ ${s.readingDone}" else geezNumeral(numbers[i]),
                selected = i == current,
                onClick = { onPick(i) },
            )
        }
    }
}

/** One square of a grid of numbers: a chapter, a psalm, a day. */
@Composable
fun NumberCell(
    label: String,
    fill: Color,
    ink: Color,
    spoken: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(fill)
            .selectable(selected = selected, onClick = onClick)
            .semantics { contentDescription = spoken }
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}

/** A field with no line around it: a search in a sheet, a name to add. */
@Composable
fun SoftField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = Icons.Outlined.Search,
    singleLine: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val fill = groupedCardColor()
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder) },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(IconSize.medium)) } },
        trailingIcon = trailing,
        singleLine = singleLine,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.large,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = fill,
            errorContainerColor = fill,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        ),
    )
}
