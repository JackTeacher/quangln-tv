package com.quangln.tv.ui.shared

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VodEmbedPlayerOverlay(
    request: VodEmbedRequest,
    isTv: Boolean,
    isFullscreen: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize(),
    onToggleFullscreen: ((Boolean) -> Unit)? = null,
    onRotateOrientation: (() -> Unit)? = null,
    onSwitchToExoPlayer: (Channel) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val vodAccent = Color(0xFF8B5CF6)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)

    var showControls by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var detectedM3u8Url by remember(request.episode.url) { mutableStateOf<String?>(null) }
    var actionHint by remember { mutableStateOf<String?>(null) }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    val loadedUrlHolder = remember { arrayOfNulls<String>(1) }
    val initialRootDomainHolder = remember { arrayOf("") }
    val customViewHolder = remember { arrayOfNulls<View>(1) }
    val customCallbackHolder = remember { arrayOfNulls<WebChromeClient.CustomViewCallback>(1) }
    val containerHolder = remember { arrayOfNulls<FrameLayout>(1) }

    val rootFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    val handleExitFullscreen = {
        if (customViewHolder[0] != null) {
            runCatching {
                customViewHolder[0]?.let { cv -> containerHolder[0]?.removeView(cv) }
                customCallbackHolder[0]?.onCustomViewHidden()
            }
            customViewHolder[0] = null
            customCallbackHolder[0] = null
        }
        onToggleFullscreen?.invoke(false)
    }

    val handleRotateAction = {
        if (isFullscreen && onRotateOrientation != null) {
            onRotateOrientation()
        } else {
            val nextFullscreen = !isFullscreen
            if (!nextFullscreen && customViewHolder[0] != null) {
                runCatching {
                    customViewHolder[0]?.let { cv -> containerHolder[0]?.removeView(cv) }
                    customCallbackHolder[0]?.onCustomViewHidden()
                }
                customViewHolder[0] = null
                customCallbackHolder[0] = null
            }
            onToggleFullscreen?.invoke(nextFullscreen)
        }
    }

    if (!isTv && (isFullscreen || onToggleFullscreen == null)) {
        BackHandler {
            if (isFullscreen && onToggleFullscreen != null) {
                handleExitFullscreen()
            } else {
                onClose()
            }
        }
    }

    LaunchedEffect(showControls, interactionTick, isTv) {
        if (showControls) {
            delay(5000)
            showControls = false
        }
    }

    LaunchedEffect(showControls, isTv) {
        if (isTv) {
            delay(60)
            runCatching {
                if (showControls) closeFocus.requestFocus() else rootFocus.requestFocus()
            }
        }
    }

    LaunchedEffect(actionHint) {
        if (actionHint != null) {
            delay(1400)
            actionHint = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                customCallbackHolder[0]?.onCustomViewHidden()
                customViewHolder[0]?.let { cv -> containerHolder[0]?.removeView(cv) }
            }
            customViewHolder[0] = null
            customCallbackHolder[0] = null
            webViewHolder[0]?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.clearHistory()
                    wv.removeAllViews()
                    wv.destroy()
                }
            }
            webViewHolder[0] = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable(enabled = isTv)
            .onPreviewKeyEvent { keyEvt ->
                val native = keyEvt.nativeKeyEvent
                if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (native.keyCode) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                        onClose()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                        if (!showControls) {
                            showControls = true
                            interactionTick++
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (showControls) {
                            showControls = false
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                        if (!showControls) {
                            webViewHolder[0]?.let { wv ->
                                toggleEmbedVideoPlayback(wv)
                                actionHint = "Phát / Tạm dừng"
                            }
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!showControls) {
                            webViewHolder[0]?.let { wv ->
                                seekEmbedVideo(wv, -10)
                                actionHint = "Tua lùi -10s"
                            }
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!showControls) {
                            webViewHolder[0]?.let { wv ->
                                seekEmbedVideo(wv, 10)
                                actionHint = "Tua tới +10s"
                            }
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                val rootFrame = FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
                val webView = WebView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    isFocusable = !isTv
                    isFocusableInTouchMode = !isTv
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        setSupportMultipleWindows(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view == null) return
                            customViewHolder[0]?.let { old -> rootFrame.removeView(old) }
                            customViewHolder[0] = view
                            customCallbackHolder[0] = callback
                            rootFrame.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                            mainHandler.post { currentOnToggleFullscreen?.invoke(true) }
                        }

                        override fun onHideCustomView() {
                            customViewHolder[0]?.let { cv -> rootFrame.removeView(cv) }
                            customViewHolder[0] = null
                            customCallbackHolder[0]?.onCustomViewHidden()
                            customCallbackHolder[0] = null
                            mainHandler.post { currentOnToggleFullscreen?.invoke(false) }
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            isPageLoading = false
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, req: WebResourceRequest?): Boolean {
                            val target = req?.url ?: return false
                            val scheme = target.scheme?.lowercase(Locale.US).orEmpty()
                            if (scheme != "http" && scheme != "https") return true
                            if (req.isForMainFrame) {
                                val targetRoot = extractRootDomain(target.toString())
                                val allowedRoot = initialRootDomainHolder[0]
                                if (allowedRoot.isNotBlank() &&
                                    targetRoot.isNotBlank() &&
                                    targetRoot != allowedRoot
                                ) {
                                    return true
                                }
                            }
                            return false
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            req: WebResourceRequest?
                        ): android.webkit.WebResourceResponse? {
                            val reqUrl = req?.url?.toString().orEmpty()
                            if (reqUrl.startsWith("http", ignoreCase = true) &&
                                reqUrl.contains(".m3u8", ignoreCase = true) &&
                                detectedM3u8Url == null
                            ) {
                                mainHandler.post {
                                    if (detectedM3u8Url == null) {
                                        detectedM3u8Url = reqUrl
                                        showControls = true
                                        interactionTick++
                                    }
                                }
                            }
                            return null
                        }
                    }
                    loadedUrlHolder[0] = request.episode.url
                    initialRootDomainHolder[0] = extractRootDomain(request.episode.url)
                    val headers = if (request.item.referer.isNotBlank()) {
                        mapOf("Referer" to request.item.referer)
                    } else {
                        emptyMap()
                    }
                    loadUrl(request.episode.url, headers)
                }
                rootFrame.addView(webView)
                webViewHolder[0] = webView
                containerHolder[0] = rootFrame
                rootFrame
            },
            update = {
                val targetUrl = request.episode.url
                if (loadedUrlHolder[0] != targetUrl) {
                    loadedUrlHolder[0] = targetUrl
                    initialRootDomainHolder[0] = extractRootDomain(targetUrl)
                    isPageLoading = true
                    detectedM3u8Url = null
                    val headers = if (request.item.referer.isNotBlank()) {
                        mapOf("Referer" to request.item.referer)
                    } else {
                        emptyMap()
                    }
                    webViewHolder[0]?.loadUrl(targetUrl, headers)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isPageLoading) {
            CircularProgressIndicator(
                color = vodAccent,
                modifier = Modifier.align(Alignment.Center).size(38.dp)
            )
        }

        if (actionHint != null) {
            Surface(
                color = Color(0xCC020617),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, vodAccent),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = actionHint.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        if (showControls) {
            EmbedPlayerTopBar(
                title = request.item.title,
                episodeLabel = request.episode.label,
                detectedM3u8Url = detectedM3u8Url,
                isTv = isTv,
                isFullscreen = isFullscreen,
                vodAccent = vodAccent,
                accentColor = colors.accent,
                closeFocus = closeFocus,
                hasRotateToggle = onToggleFullscreen != null,
                onRotate = { handleRotateAction() },
                onSwitchToExoPlayer = { directUrl ->
                    val hlsChannel = request.item.toPlaybackChannel(
                        episode = request.episode.copy(url = directUrl, streamType = "hls"),
                        overrideReferer = request.episode.url
                    )
                    onSwitchToExoPlayer(hlsChannel)
                },
                onReload = {
                    isPageLoading = true
                    webViewHolder[0]?.reload()
                    interactionTick++
                },
                onClose = {
                    if (isFullscreen) handleExitFullscreen() else onClose()
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTv && onToggleFullscreen != null) {
                    Surface(
                        onClick = { handleRotateAction() },
                        color = Color(0x88020617),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = "Xoay",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Xoay",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Surface(
                    onClick = {
                        showControls = true
                        interactionTick++
                    },
                    color = Color(0x7A020617),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Hiện điều khiển", tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isTv) "▲ Hiện thanh điều khiển" else "Điều khiển",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmbedPlayerTopBar(
    title: String,
    episodeLabel: String,
    detectedM3u8Url: String?,
    isTv: Boolean,
    isFullscreen: Boolean,
    vodAccent: Color,
    accentColor: Color,
    closeFocus: FocusRequester,
    hasRotateToggle: Boolean,
    onRotate: () -> Unit,
    onSwitchToExoPlayer: (String) -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD9020617), Color(0x73020617), Color.Transparent)
                )
            )
            .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmbedActionPill(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = if (isFullscreen && hasRotateToggle) "Thu nhỏ" else "Đóng",
                accent = vodAccent,
                modifier = if (isTv) Modifier.focusRequester(closeFocus) else Modifier,
                onClick = onClose
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$episodeLabel • WebView",
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (detectedM3u8Url != null) {
                EmbedActionPill(
                    icon = Icons.Rounded.PlayArrow,
                    label = "ExoPlayer",
                    accent = accentColor,
                    highlighted = true,
                    onClick = { onSwitchToExoPlayer(detectedM3u8Url) }
                )
            }

            if (!isTv && hasRotateToggle) {
                EmbedActionPill(
                    icon = Icons.Rounded.ScreenRotation,
                    label = "Xoay",
                    accent = vodAccent,
                    onClick = onRotate
                )
            }

            EmbedActionPill(
                icon = Icons.Rounded.Refresh,
                label = "Tải lại",
                accent = vodAccent,
                onClick = onReload
            )
        }
    }
}

@Composable
private fun EmbedActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        color = when {
            highlighted -> accent
            focused -> accent.copy(alpha = 0.35f)
            else -> Color(0xB81E293B)
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused || highlighted) accent else Color.White.copy(alpha = 0.25f)
        ),
        modifier = modifier.onFocusChanged { focused = it.isFocused }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun toggleEmbedVideoPlayback(webView: WebView) {
    val js = """
        (function() {
            var v = document.querySelector('video');
            if (!v) {
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                    try { v = frames[i].contentDocument.querySelector('video'); if (v) break; } catch (e) {}
                }
            }
            if (v) {
                if (v.paused) { v.play(); } else { v.pause(); }
                return '1';
            }
            return '0';
        })();
    """.trimIndent()
    webView.evaluateJavascript(js) { res ->
        if (res != "\"1\"") {
            dispatchCenterTap(webView)
        }
    }
}

private fun seekEmbedVideo(webView: WebView, deltaSeconds: Int) {
    val js = """
        (function() {
            var v = document.querySelector('video');
            if (!v) {
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                    try { v = frames[i].contentDocument.querySelector('video'); if (v) break; } catch (e) {}
                }
            }
            if (v) {
                v.currentTime = Math.max(0, (v.currentTime || 0) + ($deltaSeconds));
            }
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

private fun dispatchCenterTap(webView: WebView) {
    val x = (webView.width / 2f).coerceAtLeast(1f)
    val y = (webView.height / 2f).coerceAtLeast(1f)
    val now = SystemClock.uptimeMillis()
    val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
    val up = MotionEvent.obtain(now, now + 45L, MotionEvent.ACTION_UP, x, y, 0)
    webView.dispatchTouchEvent(down)
    webView.dispatchTouchEvent(up)
    down.recycle()
    up.recycle()
}

private fun extractRootDomain(rawUrl: String): String {
    val host = runCatching { Uri.parse(rawUrl).host?.lowercase(Locale.US).orEmpty() }
        .getOrDefault("")
    if (host.isBlank()) return ""
    val parts = host.split('.').filter { it.isNotBlank() }
    return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
}
