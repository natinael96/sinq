package com.sinq.app.ui.catena

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.sinq.app.ui.common.SinqTopBar
import com.sinq.app.ui.common.openUrl
import com.sinq.app.ui.strings.LocalStrings
import com.sinq.app.ui.theme.IconSize
import com.sinq.app.ui.theme.Spacing

/** The one host this screen will render. Anything else leaves for a real browser. */
private const val CATENA_HOST = "catenabible.com"

/**
 * The Fathers on a verse, at catenabible.com, showing only the early ones.
 *
 * Catena sorts its commentators by tradition and will serve a single tradition
 * if asked. It is asked with a cookie, `commentaryTag`, which its own Settings
 * panel writes and its server reads: with `EF` set, Matthew 5:4 comes back with
 * eleven commentaries instead of nineteen, and Haydock, the Glossa and
 * Theophylact are not among them. The site's own words for that group are "all
 * fathers venerated in all churches in communion with the Church of
 * Alexandria", which is the Church this app is for.
 *
 * That cookie is why this is a WebView and not the Custom Tab it used to be. A
 * Custom Tab is Chrome, with Chrome's cookies, and an app cannot write to them.
 * A WebView has a cookie jar of its own, so the preference is set here, applies
 * only here, and never touches what the reader has chosen in their own browser.
 *
 * The page is still plainly theirs: the address is in the bar, and the action in
 * the corner hands the same URL to a real browser.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CatenaScreen(url: String, reference: String, onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var failed by remember(url) { mutableStateOf(false) }
    var shown by remember(url) { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    // Before anything loads. Session-scoped would be lost between visits, so it
    // is given a year and rewritten on each entry, which also repairs it if the
    // site's own Settings panel has since overwritten it.
    remember(url) { setEarlyFathersCookie(); true }

    BackHandler(enabled = webView?.canGoBack() == true) { webView?.goBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SinqTopBar(
                title = s.commentaryAction,
                subtitle = reference.takeIf { it.isNotBlank() } ?: CATENA_HOST,
                accentLine = s.catenaEarlyFathers,
                onBack = onBack,
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            // Said before anything is read: whose words these are.
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f))
                    .padding(start = Spacing.screen, end = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    s.catenaNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
                )
                TextButton(onClick = { openUrl(context, webView?.url ?: url) }) {
                    Text(s.catenaOpenInBrowser)
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(IconSize.small))
                }
            }
            if (failed) {
                com.sinq.app.ui.common.StatePanel(
                    title = s.contentUnavailable,
                    body = s.catenaOfflineBody,
                    actionLabel = s.retryAction, onAction = { failed = false; shown = false; webView?.reload() },
                )
            }
            Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = if (failed) Modifier.size(0.dp) else Modifier.fillMaxSize(),
                factory = { ctx ->
                    buildWebView(ctx, onProgress = { if (it >= 70) shown = true }, onError = { failed = true }).also { webView = it }
                },
                onRelease = { view -> keepCookies(); view.stopLoading(); view.destroy(); webView = null },
                update = { view ->
                    if (view.url == null) view.loadUrl(url)
                },
            )
            // Over the page until it has something to show, so a night reader
            // is not met by the site's white ground first.
            if (!failed && !shown) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { PagePlaceholder() }
            }
            }
        }
    }

    // Leaving the app from here is the moment a fresh sign-in would be lost.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { keepCookies() }
}

/** The shape of a page of commentary, in the app's own colours, while it comes. */
@Composable
private fun PagePlaceholder() {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Column(
        Modifier.fillMaxSize().padding(Spacing.screen).clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        listOf(0.45f, 1f, 1f, 0.8f, 0f, 0.35f, 1f, 0.95f, 1f, 0.6f).forEach { width ->
            Box(Modifier.fillMaxWidth(width).height(if (width in 0.01f..0.5f) 20.dp else 14.dp).background(ink, CircleShape))
        }
    }
}

/**
 * Write the cookies to disk now.
 *
 * Someone who signs in to Catena should still be signed in tomorrow. Android
 * writes cookies in its own time, and an app closed before it does loses them.
 * The page's own storage, which the sign-in also uses, is already kept.
 */
private fun keepCookies() {
    runCatching { CookieManager.getInstance().flush() }
}

/**
 * Ask Catena for the early fathers alone.
 *
 * `commentaryTag` is read by their server, so it has to be in the jar before the
 * first request rather than set from inside the page.
 */
private fun setEarlyFathersCookie() {
    runCatching {
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setCookie("https://$CATENA_HOST", "commentaryTag=EF; path=/; max-age=31536000")
            flush()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun buildWebView(context: Context, onProgress: (Int) -> Unit, onError: () -> Unit): WebView =
    WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(AndroidColor.TRANSPARENT)
        // Catena renders its commentaries in the browser, so the page is blank
        // without this, and keeps its sign-in in cookies and page storage.
        // Nothing else is granted: no file access, and no bridge into the app.
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

        webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress)
            }
        }
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) = keepCookies()
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                if (request.isForMainFrame) onError()
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                if (request.isForMainFrame) onError()
            }
            // This screen is Catena's, and only Catena's. A link anywhere else —
            // the OrthodoxWiki pages behind each Father's name, their Facebook —
            // is somebody else's site and belongs in a real browser.
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val host = request.url.host.orEmpty()
                if (host == CATENA_HOST || host.endsWith(".$CATENA_HOST")) return false
                openUrl(view.context, request.url.toString())
                return true
            }
        }
    }
