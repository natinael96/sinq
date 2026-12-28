package com.sinq.app.ui.nisiha

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sinq.app.model.JournalKind
import com.sinq.app.ui.journal.JournalEntryScreen

/**
 * A private confession preparation note, behind the journal's own passphrase gate,
 * with hardware-backed AES-256-GCM encryption at rest and an explicit "ተናዝዣለሁ" act
 * that destroys it.
 */
@Composable
fun ConfessionPrepScreen(onBack: () -> Unit, onOpenPenance: () -> Unit) = JournalEntryScreen(
    entryId = null,
    initialKind = JournalKind.CONFESSION_DRAFT,
    anchorRoute = null,
    anchorLabel = null,
    onBack = onBack,
    onOpenAnchor = {},
    onOpenPenance = onOpenPenance,
    confessionOnly = true,
)
