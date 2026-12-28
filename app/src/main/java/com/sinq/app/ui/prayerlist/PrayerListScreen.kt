package com.sinq.app.ui.prayerlist

import com.sinq.app.ui.common.rememberUndo
import com.sinq.app.ui.common.rememberFlowLoad
import com.sinq.app.ui.common.numeral
import com.sinq.app.ui.common.contentLoadScreen
import com.sinq.app.ui.common.SwitchBar
import com.sinq.app.ui.common.SwipeToRemove
import com.sinq.app.ui.common.SoftField
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.OverflowMenu
import com.sinq.app.ui.common.MenuAction
import com.sinq.app.ui.common.ListRow
import com.sinq.app.ui.common.GroupedRow
import com.sinq.app.ui.reading.ReadingColumn
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sinq.app.data.PrayerListRepository
import com.sinq.app.model.PrayerPerson
import com.sinq.app.ui.common.SinqDivider
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.StatePanel
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inReadingFont
import com.sinq.app.ui.theme.sinqColors
import kotlinx.coroutines.launch

/**
 * The people the user remembers in prayer — a diptych, read down.
 *
 * The two groups are the ones the ጸሎተ ማርያም at the foot already prays apart:
 * ሕያዋን and ነፍሳተ ሙታን, each under its own name. A group appears only when it
 * holds someone, so a list of three living people looks like a list of three
 * names.
 *
 * Nothing carries a delete button. A swipe removes, and the way back is offered
 * at the foot, putting the person where they were — these are the people
 * someone remembers in prayer.
 */
@OptIn(ExperimentalMaterial3Api::class) // SinqTopBar wraps material3's TopAppBar
@Composable
fun PrayerListScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val undo = rememberUndo()
    val load = rememberFlowLoad { PrayerListRepository.people(context) }
    if (contentLoadScreen(load, s.prayerListTitle, onBack)) return
    val people = load.value ?: return

    // Held by id rather than by value so an edit saved from the sheet does not
    // leave a stale copy on screen, and so rotation keeps the sheet open.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var praying by rememberSaveable { mutableStateOf(false) }
    val editing = people.firstOrNull { it.id == editingId }

    fun remove(person: PrayerPerson) {
        // Read the position before the removal: undo has to restore where the
        // name sat, not just the name, because the list is recited in order.
        val index = people.indexOfFirst { it.id == person.id }
        undo.run(s.personRemoved(person.name), undo = { PrayerListRepository.insertAt(context, person, index) }) {
            PrayerListRepository.remove(context, person.id)
        }
    }

    val living = people.filterNot { it.departed }
    val departed = people.filter { it.departed }

    if (praying) {
        androidx.activity.compose.BackHandler { praying = false }
        com.sinq.app.ui.common.ReaderAwake(always = true)
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { SinqTopBar(title = s.prayerListTitle, onBack = { praying = false }) },
        ) { inner ->
            ReadingColumn(innerPadding = inner) {
                listOf(s.living to living, s.prayerListDeparted to departed).forEach { (heading, names) ->
                    if (names.isNotEmpty()) item(key = heading) { SectionHeader(heading, Modifier.padding(top = Spacing.xl, bottom = Spacing.md)) }
                    items(names, key = { it.id }) {
                        Text(
                            it.name,
                            style = MaterialTheme.typography.headlineMedium.inReadingFont(),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(vertical = Spacing.sm),
                        )
                    }
                }
                item(key = "marian") { MarianConclusion() }
            }
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undo.host) },
        topBar = {
            SinqTopBar(
                title = s.prayerListTitle,
                // How many names are being carried, without counting them.
                subtitle = people.takeIf { it.isNotEmpty() }?.let { s.prayerListCount(it.size) },
                onBack = onBack,
                actions = { if (people.isNotEmpty()) OverflowMenu(listOf(MenuAction(s.prayView, Icons.Outlined.Visibility) { praying = true })) },
            )
        },
        bottomBar = { AddName { name, isDeparted -> PrayerListRepository.add(context, name, "", isDeparted) } },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            if (people.isEmpty()) item(key = "none") {
                StatePanel(s.noPrayerListTitle, Modifier.padding(top = Spacing.xxl), body = s.noPrayerListBody, icon = Icons.Outlined.VolunteerActivism)
            }
            listOf(s.living to living, s.prayerListDeparted to departed).forEach { (heading, names) ->
                if (names.isNotEmpty()) item(key = heading) {
                    SectionHeader(heading, Modifier.padding(top = Spacing.lg, bottom = Spacing.sm), trailing = {
                        Text(s.numeral(names.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    })
                }
                items(names.size, key = { names[it].id }) { i ->
                    val person = names[i]
                    GroupedRow(first = i == 0, last = i == names.lastIndex) {
                        SwipeToRemove(onRemove = { remove(person) }) {
                            ListRow(person.name, Modifier.heightIn(min = 56.dp), subtitle = person.note.ifBlank { null }, onClick = { editingId = person.id })
                        }
                    }
                }
            }
            item(key = "marian") { MarianConclusion() }
        }
    }

    if (editing != null) PersonSheet(editing, onDismiss = { editingId = null }, onRemove = { editingId = null; remove(editing) }) { name, note, isDeparted ->
        editingId = null
        scope.launch { PrayerListRepository.edit(context, editing.id, name, note, isDeparted) }
    }
}

/**
 * The way in, always there: a name, enter, and the next name.
 *
 * The switch between the living and the departed shows once the field is in
 * use, so an open list is not crowded by a choice nobody is making.
 */
@Composable
private fun AddName(onAdd: suspend (String, Boolean) -> Unit) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf("") }
    var isDeparted by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun commit() {
        val name = draft.trim()
        if (name.isEmpty()) return
        draft = ""
        scope.launch {
            failed = runCatching { onAdd(name, isDeparted) }.isFailure
            // What was typed is never lost to a failed write.
            if (failed && draft.isEmpty()) draft = name
        }
    }
    PageActions {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (failed) Text(s.entrySaveFailed, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            if (focused || draft.isNotEmpty()) SwitchBar(
                options = listOf(false to s.livingShort, true to s.departedShort), selected = isDeparted, onSelect = { isDeparted = it },
            )
            SoftField(
                draft, { draft = it }, s.addNameHint,
                Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                leadingIcon = Icons.Outlined.PersonAddAlt,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
                trailing = if (draft.isBlank()) null else {
                    { IconButton(onClick = ::commit) { Icon(Icons.Outlined.Check, contentDescription = s.save, tint = MaterialTheme.colorScheme.secondary) } }
                },
            )
        }
    }
}

private const val MARIAN_INVOCATION = "ጸሎታ ለማርያም ወስእለታ"
private val MARIAN_LINES = listOf(
    "ጸሎታ ለማርያም ወስእለታ ያድነነ እመዓተ ወልዳ።",
    "ጸሎታ ለማርያም ወስእለታ ለርእሰ ሊቃነ ጳጳሳት አባ እገሌ ይዕቀቦ እመዓተ ወልዳ።",
    "ጸሎታ ለማርያም ወስእለታ ለብፁዕ ሊቀ ጳጳስ አባ እገሌ ይዕቀቦ እመዓተ ወልዳ።",
    "ጸሎታ ለማርያም ወስእለታ ለሀገሪትነ ኢትዮጵያ ይዕቀባ እመዓተ ወልዳ።",
    "ጸሎታ ለማርያም ወስእለታ ለሕዝበ ክርስቲያን ይዕቀቦሙ እመዓተ ወልዳ።",
    "ጸሎታ ለማርያም ወስእለታ ለነፍሳተ ሙታን ያድኖን እመዓተ ወልዳ።",
)

/**
 * The prayer said over the names, under a rule rather than inside a card: it is
 * the text of the page, not an object on it.
 *
 * The invocation is [sinqColors.arke], the liturgical red the መልክእ reader,
 * ማኅሌት and ስንክሳር all use. It was `colorScheme.error` — the colour this app
 * tints every remove icon with — which put sacred text in the danger colour.
 */
@Composable
private fun MarianConclusion() {
    val red = sinqColors.arke
    val body = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        SinqDivider()
        Spacer(Modifier.height(Spacing.md))
        Text(
            "ጸሎተ ማርያም",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(Spacing.sm))
        SelectionContainer {
            Text(
                buildAnnotatedString {
                    MARIAN_LINES.forEachIndexed { index, line ->
                        withStyle(SpanStyle(color = red, fontWeight = FontWeight.SemiBold)) {
                            append(MARIAN_INVOCATION)
                        }
                        withStyle(SpanStyle(color = body)) { append(line.removePrefix(MARIAN_INVOCATION)) }
                        if (index != MARIAN_LINES.lastIndex) append("\n\n")
                    }
                },
                style = MaterialTheme.typography.bodyMedium.inReadingFont().copy(lineHeight = 23.sp),
            )
        }
    }
}

/** A name, what is asked for them, and which of the two groups they are prayed in. */
@Composable
private fun PersonSheet(
    person: PrayerPerson,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onSave: (name: String, note: String, departed: Boolean) -> Unit,
) {
    val s = LocalStrings.current
    // Saveable so a rotation mid-entry keeps what was typed.
    var name by rememberSaveable { mutableStateOf(person.name) }
    var note by rememberSaveable { mutableStateOf(person.note) }
    var isDeparted by rememberSaveable { mutableStateOf(person.departed) }
    SinqSheet(s.editPerson, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SoftField(name, { name = it }, s.personNameLabel, Modifier.fillMaxWidth(), leadingIcon = null)
            SoftField(note, { note = it }, s.prayerNoteLabel, Modifier.fillMaxWidth(), leadingIcon = null, singleLine = false)
            SwitchBar(options = listOf(false to s.livingShort, true to s.departedShort), selected = isDeparted, onSelect = { isDeparted = it })
            SinqPrimaryButton(onClick = { onSave(name.trim(), note.trim(), isDeparted) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(s.save) }
            TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) { Text(s.remove, color = MaterialTheme.colorScheme.error) }
        }
    }
}
