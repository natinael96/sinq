package com.sinq.app.ui.intro

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** One page of a walk-through: what a thing is, and what it is for. */
internal class Slide(val title: String, val body: String, val icon: ImageVector)

/** Pages turned by swipe or button; the last one closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Slides(title: String, slides: List<Slide>, onBack: () -> Unit) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { slides.size }
    val last = pager.currentPage == slides.lastIndex
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = title, onBack = onBack) },
        bottomBar = {
            PageActions {
                SinqPrimaryButton(
                    { if (last) onBack() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    Modifier.weight(1f),
                ) { Text(if (last) s.gotIt else s.next) }
            }
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner), horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val slide = slides[i]
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(slide.icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        slide.title, Modifier.padding(top = Spacing.lg).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center,
                    )
                    Text(
                        slide.body, Modifier.padding(vertical = Spacing.sm).widthIn(max = 480.dp),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                }
            }
            Row(Modifier.padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                slides.indices.forEach { i ->
                    val here = i == pager.currentPage
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            if (here) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        ),
                    )
                }
            }
        }
    }
}
