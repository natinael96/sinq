package com.sinq.app.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sinq.app.BuildConfig
import com.sinq.app.ui.common.NavRow
import com.sinq.app.ui.common.PRIVACY_URL
import com.sinq.app.ui.common.RowGroup
import com.sinq.app.ui.common.SectionHeader
import com.sinq.app.ui.common.SinqSheet
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.openUrl
import com.sinq.app.ui.common.reportMistake
import com.sinq.app.ui.common.writeToUs
import com.sinq.app.ui.reading.ReadingColumn
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import com.sinq.app.ui.theme.inLatin

/** ስለ ስንቅ — the promise about what is written here first, then where the texts come from, then how to reach us. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit = {}) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var reading by rememberSaveable { mutableStateOf<String?>(null) }
    val row = remember { Modifier.heightIn(min = 56.dp) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = s.about, onBack = onBack) },
    ) { inner ->
        ReadingColumn(innerPadding = inner) {
            item(key = "name") {
                Column(Modifier.padding(top = Spacing.md, bottom = Spacing.lg)) {
                    Text("ስንቅ", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        s.aboutVersion(versionLabel(BuildConfig.VERSION_NAME, s.isAmharic)),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        s.aboutTagline, Modifier.padding(top = Spacing.sm),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                RowGroup(
                    listOf { NavRow(s.aboutPlain, { reading = "privacy" }, row, subtitle = s.aboutPlainSub, leadingIcon = Icons.Outlined.Lock) },
                )
            }
            item(key = "texts") {
                SectionHeader(s.aboutTexts, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        { NavRow(s.aboutSourceTitle, { reading = "source" }, row, leadingIcon = Icons.Outlined.AutoStories) },
                        { NavRow(s.aboutFontTitle, { reading = "fonts" }, row, leadingIcon = Icons.Outlined.FormatSize) },
                        { NavRow(s.licensesTitle, onOpenLicenses, row, leadingIcon = Icons.Outlined.FactCheck) },
                    ),
                )
            }
            item(key = "reach") {
                SectionHeader(s.aboutReach, Modifier.padding(top = Spacing.xl, bottom = Spacing.sm))
                RowGroup(
                    listOf(
                        { NavRow(s.supportEmailTitle, { writeToUs(context) }, row, subtitle = s.supportEmailSubtitle, leadingIcon = Icons.Outlined.Email) },
                        { NavRow(s.reportMistake, { reportMistake(context, "", s) }, row, subtitle = s.reportMistakeSub, leadingIcon = Icons.Outlined.Report) },
                    ),
                )
                // A small truth, thinly set.
                TextButton(
                    onClick = { openUrl(context, "https://t.me/buna_builds") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl).heightIn(min = 48.dp),
                ) { Text("powered by 2ቡና", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    reading?.let { which ->
        val (title, body) = when (which) {
            "privacy" -> s.aboutPrivacyTitle to s.aboutPrivacyBody
            "source" -> s.aboutSourceTitle to s.aboutSourceBody
            else -> s.aboutFontTitle to s.aboutFontBody
        }
        SinqSheet(title, onDismiss = { reading = null }) {
            Text(body, style = MaterialTheme.typography.bodyLarge.inLatin(), color = MaterialTheme.colorScheme.onSurface)
            if (which == "privacy") RowGroup(
                listOf { NavRow(s.aboutPrivacyLink, { openUrl(context, PRIVACY_URL) }, row) },
                Modifier.padding(top = Spacing.lg),
            )
        }
    }
}
