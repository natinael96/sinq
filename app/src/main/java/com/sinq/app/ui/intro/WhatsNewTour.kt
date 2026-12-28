package com.sinq.app.ui.intro

import androidx.compose.material3.ExperimentalMaterial3Api
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sinq.app.data.TourRepository
import com.sinq.app.model.Tour
import com.sinq.app.ui.common.PageActions
import com.sinq.app.ui.common.SinqPrimaryButton
import com.sinq.app.ui.common.SinqSoftButton
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.settings.versionLabel
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One page of a walk-through: a picture of the app's own page or an icon, and what it is for. */
internal class Slide(val title: String, val body: String, val icon: ImageVector? = null, val image: ImageBitmap? = null, val route: String? = null)

/** The newest tour, in pictures: opened from ምን አዲስ ነገር አለ. */
@Composable
fun WhatsNewTour(onBack: () -> Unit, onOpenRoute: (String) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    // The pictures come with the words, so no page is ever shown without its own.
    val tour by produceState<Pair<Tour, List<ImageBitmap?>>?>(null) {
        val newest = TourRepository.content(context).tours.maxByOrNull { it.versionCode } ?: return@produceState
        value = newest to withContext(Dispatchers.IO) { newest.pages.map { page -> page.image?.let { open(context, it) } } }
    }
    tour?.let { (shown, pictures) ->
        Slides(
            shown.title.pick(s.isAmharic),
            shown.pages.mapIndexed { i, it -> Slide(it.title.pick(s.isAmharic), it.body.pick(s.isAmharic), image = pictures[i], route = it.route) },
            onBack, onOpenRoute, versionLabel(shown.version, s.isAmharic),
        )
    }
}

/** Pages turned by swipe or button; the last one closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Slides(title: String, slides: List<Slide>, onBack: () -> Unit, onOpenRoute: ((String) -> Unit)? = null, subtitle: String? = null) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { slides.size }
    val last = pager.currentPage == slides.lastIndex
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SinqTopBar(title = title, onBack = onBack, subtitle = subtitle) },
        bottomBar = {
            PageActions {
                val route = slides.getOrNull(pager.currentPage)?.route
                if (route != null && onOpenRoute != null) SinqSoftButton({ onOpenRoute(route) }, Modifier.weight(1f)) { Text(s.helpGoThere) }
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
                    slide.icon?.let { Icon(it, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.secondary) }
                    slide.image?.let {
                        Image(
                            it, contentDescription = null, contentScale = ContentScale.FillWidth,
                            modifier = Modifier.padding(top = Spacing.md).fillMaxWidth(0.72f).widthIn(max = 320.dp)
                                .shadow(6.dp, MaterialTheme.shapes.large).clip(MaterialTheme.shapes.large),
                        )
                    }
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

private fun open(context: Context, path: String): ImageBitmap? =
    runCatching { context.assets.open("content/tour/$path").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }.getOrNull()
