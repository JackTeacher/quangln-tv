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
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.ByteArrayInputStream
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.player.StripchatMouflonDecryptor
import com.quangln.tv.core.vod.VodEmbedRequest
import com.quangln.tv.core.vod.VodEpisode
import com.quangln.tv.core.vod.VodItem
import com.quangln.tv.core.vod.VodWebPageResolver
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay
import java.util.Locale

enum class VodWebMode {
    PLAYER,
    BROWSE_SPA
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VodEmbedPlayerOverlay(
    request: VodEmbedRequest,
    isTv: Boolean,
    isFullscreen: Boolean = true,
    modifier: Modifier = Modifier.fillMaxSize(),
    mode: VodWebMode = VodWebMode.PLAYER,
    applyBrowseStatusBarPadding: Boolean = false,
    onBrowseDetailUrlPicked: ((String) -> Unit)? = null,
    onBrowseSwitchSource: (() -> Unit)? = null,
    onBrowseOpenSourceManager: (() -> Unit)? = null,
    onBrowseOpenSecurity: (() -> Unit)? = null,
    verifyActionLabel: String? = null,
    onVerifyDone: ((currentUrl: String) -> Unit)? = null,
    onVerifyDoneWithHtml: ((currentUrl: String, pageHtml: String) -> Unit)? = null,
    onStremioManifestCaptured: ((String) -> Unit)? = null,
    onVideoAspectDetected: ((width: Int, height: Int) -> Unit)? = null,
    onToggleFullscreen: ((Boolean) -> Unit)? = null,
    onRotateOrientation: (() -> Unit)? = null,
    onSwitchToExoPlayer: (Channel) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    val vodAccent = colors.accent
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentOnVideoAspectDetected by rememberUpdatedState(onVideoAspectDetected)
    val currentOnBrowseDetailUrlPicked by rememberUpdatedState(onBrowseDetailUrlPicked)
    val currentOnStremioManifestCaptured by rememberUpdatedState(onStremioManifestCaptured)
    val currentMode by rememberUpdatedState(mode)
    val isBrowseSpa = mode == VodWebMode.BROWSE_SPA
    val lifecycleOwner = LocalLifecycleOwner.current

    var showControls by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var detectedM3u8Url by remember(request.episode.url) { mutableStateOf<String?>(null) }
    var detectedStreamType by remember(request.episode.url) { mutableStateOf("hls") }
    var detectedStreamHeaders by remember(request.episode.url) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var actionHint by remember { mutableStateOf<String?>(null) }
    var pageErrorBanner by remember(request.episode.url) { mutableStateOf<String?>(null) }
    val retriedWithoutReferer = remember(request.episode.url) { booleanArrayOf(false) }
    var canGoBackWeb by remember { mutableStateOf(false) }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    val webViewUaHolder = remember { arrayOf(VodWebPageResolver.MOBILE_CHROME_UA) }
    val loadedUrlHolder = remember { arrayOfNulls<String>(1) }
    val initialRootDomainHolder = remember { arrayOf("") }
    val customViewHolder = remember { arrayOfNulls<View>(1) }
    val customCallbackHolder = remember { arrayOfNulls<WebChromeClient.CustomViewCallback>(1) }
    val containerHolder = remember { arrayOfNulls<FrameLayout>(1) }

    val rootFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    val probeVideoAspect: (WebView?) -> Unit = { wv ->
        if (wv != null && currentOnVideoAspectDetected != null) {
            wv.evaluateJavascript(JS_PROBE_VIDEO_ASPECT) { raw ->
                val decoded = runCatching {
                    if (raw.isNullOrBlank() || raw == "null") ""
                    else (org.json.JSONTokener(raw).nextValue() as? String).orEmpty()
                }.getOrDefault("").trim()
                val parts = decoded.split('x')
                if (parts.size == 2) {
                    val w = parts[0].toIntOrNull() ?: 0
                    val h = parts[1].toIntOrNull() ?: 0
                    if (w > 0 && h > 0) {
                        mainHandler.post { currentOnVideoAspectDetected?.invoke(w, h) }
                    }
                }
            }
        }
    }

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

    if (!isTv && (isFullscreen || onToggleFullscreen == null || isBrowseSpa)) {
        BackHandler(enabled = !isBrowseSpa || canGoBackWeb) {
            if (isBrowseSpa) {
                val wv = webViewHolder[0]
                if (wv?.canGoBack() == true) {
                    wv.goBack()
                    canGoBackWeb = wv.canGoBack()
                }
            } else if (isFullscreen && onToggleFullscreen != null) {
                handleExitFullscreen()
            } else {
                onClose()
            }
        }
    }

    LaunchedEffect(showControls, interactionTick, isTv, isBrowseSpa) {
        if (showControls && !isBrowseSpa) {
            delay(5000)
            showControls = false
        }
    }

    LaunchedEffect(showControls, isTv, isBrowseSpa) {
        if (isTv && !isBrowseSpa) {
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewHolder[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    runCatching {
                        wv.onResume()
                        wv.resumeTimers()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching {
                        wv.onPause()
                        wv.pauseTimers()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

    Column(modifier = modifier.background(Color.Black)) {
        if (isBrowseSpa) {
            BrowseSpaTopBar(
                title = request.item.title,
                canGoBack = canGoBackWeb,
                detectedM3u8Url = detectedM3u8Url,
                vodAccent = vodAccent,
                applyStatusBarPadding = applyBrowseStatusBarPadding,
                onSwitchSource = onBrowseSwitchSource,
                onOpenSourceManager = onBrowseOpenSourceManager,
                onOpenSecurity = onBrowseOpenSecurity,
                verifyActionLabel = verifyActionLabel,
                onVerifyDone = {
                    runCatching { CookieManager.getInstance().flush() }
                    val wv = webViewHolder[0]
                    val currentUrl = wv?.url.orEmpty()
                    val htmlCb = onVerifyDoneWithHtml
                    if (htmlCb != null && wv != null) {
                        wv.evaluateJavascript(JS_CAPTURE_DOM_AND_INPUTS) { raw ->
                            val decoded = runCatching {
                                if (raw.isNullOrBlank() || raw == "null") ""
                                else (org.json.JSONTokener(raw).nextValue() as? String).orEmpty()
                            }.getOrDefault("")
                            mainHandler.post { htmlCb(currentUrl, decoded) }
                        }
                    } else {
                        onVerifyDone?.invoke(currentUrl)
                    }
                },
                onBack = {
                    val wv = webViewHolder[0]
                    if (wv?.canGoBack() == true) {
                        wv.goBack()
                        canGoBackWeb = wv.canGoBack()
                    }
                },
                onSwitchToExoPlayer = { directUrl ->
                    val normalizedUrl = StripchatMouflonDecryptor.normalizeSniffedUrl(directUrl)
                    val currentPageUrl = webViewHolder[0]?.url.orEmpty().ifBlank { loadedUrlHolder[0].orEmpty() }.ifBlank { request.episode.url }
                    val wvUa = webViewHolder[0]?.settings?.userAgentString.orEmpty().ifBlank { VodWebPageResolver.MOBILE_CHROME_UA }
                    val effectiveHdrs = detectedStreamHeaders.ifEmpty {
                        mergeSniffedHeaders(
                            baseHeaders = emptyMap(),
                            reqHeaders = emptyMap(),
                            currentPageUrl = currentPageUrl,
                            webViewUserAgent = wvUa,
                            reqUrl = normalizedUrl
                        )
                    }
                    val explicitRef = effectiveHdrs.entries
                        .firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                        ?.value
                        ?: extractOriginUrl(currentPageUrl).ifBlank { currentPageUrl }
                    val directChannel = request.item.toPlaybackChannel(
                        episode = request.episode.copy(
                            url = normalizedUrl,
                            streamType = detectedStreamType,
                            headers = effectiveHdrs,
                            skipDefaultReferer = true
                        ),
                        overrideReferer = explicitRef
                    )
                    runCatching { CookieManager.getInstance().flush() }
                    onSwitchToExoPlayer(directChannel)
                },
                onReload = {
                    isPageLoading = true
                    webViewHolder[0]?.reload()
                }
            )
        }
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds()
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
                val initialHeaders = buildEmbedRequestHeaders(request.item, request.episode)
                val customUserAgent = initialHeaders.entries
                    .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                    ?.value
                    .orEmpty()
                val webView = WebView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    CookieManager.getInstance().setAcceptCookie(true)
                    isFocusable = isBrowseSpa || !isTv
                    isFocusableInTouchMode = isBrowseSpa || !isTv
                    overScrollMode = View.OVER_SCROLL_NEVER
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        allowFileAccess = false
                        allowContentAccess = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = customUserAgent.ifBlank { VodWebPageResolver.MOBILE_CHROME_UA }
                        webViewUaHolder[0] = userAgentString
                    }
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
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
                            probeVideoAspect(this@apply)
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
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            val safeUrl = url.orEmpty()
                            if (safeUrl.startsWith("http", ignoreCase = true) &&
                                !isBlockedAdHost(safeUrl, allowedRootDomain = initialRootDomainHolder[0])
                            ) {
                                loadedUrlHolder[0] = safeUrl
                                val newRoot = extractRootDomain(safeUrl)
                                if (newRoot.isNotBlank()) initialRootDomainHolder[0] = newRoot
                            }
                            pageErrorBanner = null
                            isPageLoading = true
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            req: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            if (req?.isForMainFrame != true) return
                            val statusCode = errorResponse?.statusCode ?: return
                            if (statusCode < 400) return
                            val reqUrl = req.url?.toString().orEmpty()
                            val hasReferer = initialHeaders.keys.any { it.equals("Referer", ignoreCase = true) }
                            if (statusCode == 403 && hasReferer && !retriedWithoutReferer[0] && reqUrl.startsWith("http", true)) {
                                retriedWithoutReferer[0] = true
                                pageErrorBanner = null
                                mainHandler.post {
                                    view?.loadUrl(reqUrl, emptyMap())
                                }
                                return
                            }
                            isPageLoading = false
                            val reason = errorResponse.reasonPhrase?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            pageErrorBanner = "Trang phát trả lỗi HTTP $statusCode$reason"
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            req: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (req?.isForMainFrame != true) return
                            isPageLoading = false
                            val desc = error?.description?.toString().orEmpty().ifBlank { "Không thể tải trang phát" }
                            pageErrorBanner = "Lỗi tải WebView: $desc"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isPageLoading = false
                            canGoBackWeb = view?.canGoBack() == true
                            view?.evaluateJavascript(JS_BLOCK_POPUPS, null)
                            if (currentMode == VodWebMode.BROWSE_SPA) {
                                view?.evaluateJavascript(JS_SPA_CLEANER, null)
                                mainHandler.postDelayed({
                                    if (webViewHolder[0] === view && currentMode == VodWebMode.BROWSE_SPA) {
                                        view?.evaluateJavascript(JS_SPA_CLEANER, null)
                                    }
                                }, 450L)
                            } else {
                                val currentUrl = url.orEmpty().ifBlank { loadedUrlHolder[0].orEmpty() }
                                val isStripchatRoom = request.item.id.startsWith("sc_") ||
                                    isSameTargetSiteFamily(currentUrl, "stripchat.com")
                                if (isStripchatRoom) {
                                    view?.evaluateJavascript(JS_STRIPCHAT_PLAYER_HELPER, null)
                                    mainHandler.postDelayed({
                                        if (webViewHolder[0] === view) {
                                            view?.evaluateJavascript(JS_STRIPCHAT_PLAYER_HELPER, null)
                                        }
                                    }, 1_600L)
                                } else if (isAntiAdblockEmbedPage(currentUrl)) {
                                    view?.evaluateJavascript(JS_SOFT_AUTOPLAY, null)
                                } else {
                                    view?.evaluateJavascript(JS_PLAYER_BOOSTER, null)
                                    val shouldIsolate = request.episode.label.contains("JS Player", ignoreCase = true) ||
                                        request.episode.url == request.item.referer ||
                                        request.item.id.startsWith("spa_")
                                    if (shouldIsolate) {
                                        view?.evaluateJavascript(JS_ISOLATE_PLAYER, null)
                                    }
                                }
                                // Probe direct <video src="..."> / MDCore / JWPlayer sources for ExoPlayer handoff.
                                val ua = view?.settings?.userAgentString.orEmpty().ifBlank { VodWebPageResolver.MOBILE_CHROME_UA }
                                scheduleDirectVideoSrcProbe(view, currentUrl, ua, 1_200L)
                                scheduleDirectVideoSrcProbe(view, currentUrl, ua, 2_800L)
                                scheduleDirectVideoSrcProbe(view, currentUrl, ua, 5_500L)
                                scheduleDirectVideoSrcProbe(view, currentUrl, ua, 9_000L)
                                mainHandler.postDelayed({
                                    if (webViewHolder[0] === view) probeVideoAspect(view)
                                }, 1_200L)
                                mainHandler.postDelayed({
                                    if (webViewHolder[0] === view) probeVideoAspect(view)
                                }, 3_000L)
                            }
                        }

                        private fun scheduleDirectVideoSrcProbe(
                            wv: WebView?,
                            pageUrl: String,
                            wvUa: String,
                            delayMs: Long
                        ) {
                            if (wv == null) return
                            mainHandler.postDelayed({
                                if (webViewHolder[0] !== wv || detectedM3u8Url != null) return@postDelayed
                                wv.evaluateJavascript(JS_PROBE_VIDEO_SRC) { raw ->
                                    val decoded = runCatching {
                                        if (raw.isNullOrBlank() || raw == "null") ""
                                        else (org.json.JSONTokener(raw).nextValue() as? String).orEmpty()
                                    }.getOrDefault("").trim()
                                    val normalized = if (decoded.startsWith("//")) "https:$decoded" else decoded
                                    val sniffed = detectSniffedStreamType(normalized, fromVideoDom = true) ?: return@evaluateJavascript
                                    if (detectedM3u8Url == null || (detectedStreamType != "hls" && sniffed == "hls")) {
                                        val livePageUrl = wv.url.orEmpty().ifBlank { pageUrl }
                                        val hdrs = mergeSniffedHeaders(
                                            baseHeaders = emptyMap(),
                                            reqHeaders = emptyMap(),
                                            currentPageUrl = livePageUrl,
                                            webViewUserAgent = wvUa,
                                            reqUrl = normalized
                                        )
                                        detectedM3u8Url = normalized
                                        detectedStreamType = sniffed
                                        detectedStreamHeaders = hdrs
                                        showControls = true
                                        interactionTick++
                                    }
                                }
                            }, delayMs)
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, req: WebResourceRequest?): Boolean {
                            val target = req?.url ?: return false
                            val scheme = target.scheme?.lowercase(Locale.US).orEmpty()
                            if (scheme == "stremio") {
                                val raw = target.toString()
                                val manifestCb = currentOnStremioManifestCaptured
                                if (manifestCb != null && raw.contains("manifest.json", ignoreCase = true)) {
                                    val httpsUrl = "https://" + raw.substringAfter("://")
                                    mainHandler.post { manifestCb(httpsUrl) }
                                }
                                return true
                            }
                            if (scheme != "http" && scheme != "https") return true
                            val targetStr = target.toString()
                            val allowedRoot = initialRootDomainHolder[0]
                            if (isBlockedAdHost(targetStr, allowedRootDomain = allowedRoot)) return true
                            if (req.isForMainFrame) {
                                val targetRoot = extractRootDomain(targetStr)
                                val sameFamily = isSameTargetSiteFamily(targetStr, allowedRoot)
                                if (allowedRoot.isNotBlank() &&
                                    targetRoot.isNotBlank() &&
                                    targetRoot != allowedRoot &&
                                    !sameFamily
                                ) {
                                    // Allow legitimate mirror redirects in PLAYER mode (e.g. MixDrop/AbStream domain hops).
                                    val allowMirrorHop = currentMode == VodWebMode.PLAYER &&
                                        (req.isRedirect || isLikelyEmbedPlayerUrl(targetStr))
                                    if (allowMirrorHop) {
                                        initialRootDomainHolder[0] = targetRoot
                                        loadedUrlHolder[0] = targetStr
                                        return false
                                    }
                                    return true
                                }
                                if (sameFamily && targetRoot.isNotBlank() && targetRoot != allowedRoot) {
                                    initialRootDomainHolder[0] = targetRoot
                                    loadedUrlHolder[0] = targetStr
                                }
                                if (currentMode == VodWebMode.BROWSE_SPA && onVerifyDone == null && onVerifyDoneWithHtml == null) {
                                    val picker = currentOnBrowseDetailUrlPicked
                                    if (picker != null && VodWebPageResolver.isLikelyDetailUrl(targetStr, allowedRoot)) {
                                        mainHandler.post { picker(targetStr) }
                                        return true
                                    }
                                }
                            }
                            return false
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            req: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = req?.url?.toString().orEmpty()
                            val allowGoogleBait = currentMode == VodWebMode.PLAYER
                            if (reqUrl.startsWith("http", ignoreCase = true) &&
                                isBlockedAdRequest(
                                    reqUrl,
                                    allowGoogleBait = allowGoogleBait,
                                    allowedRootDomain = initialRootDomainHolder[0]
                                )
                            ) {
                                val pathLower = reqUrl.substringBefore('?').lowercase(Locale.US)
                                return if (pathLower.endsWith(".js")) {
                                    WebResourceResponse(
                                        "application/javascript",
                                        "utf-8",
                                        ByteArrayInputStream("/*ok*/".toByteArray(Charsets.UTF_8))
                                    )
                                } else {
                                    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                            }
                            val pathLowerForJs = reqUrl.substringBefore('?').lowercase(Locale.US)
                            if (pathLowerForJs.endsWith(".js") && reqUrl.contains("doppio", ignoreCase = true)) {
                                StripchatMouflonDecryptor.rememberDoppioJsUrl(reqUrl)
                            }
                            val reqHeaders = req?.requestHeaders.orEmpty()
                            val sniffedType = detectSniffedStreamType(reqUrl, requestHeaders = reqHeaders)
                            val shouldUpdateSniff = sniffedType != null && shouldReplaceSniffedStream(
                                currentUrl = detectedM3u8Url,
                                currentType = detectedStreamType,
                                candidateUrl = reqUrl,
                                candidateType = sniffedType
                            )
                            if (shouldUpdateSniff) {
                                val pageUrl = loadedUrlHolder[0].orEmpty().ifBlank { request.episode.url }
                                val wvUa = webViewUaHolder[0].ifBlank { VodWebPageResolver.MOBILE_CHROME_UA }
                                val mergedHdrs = mergeSniffedHeaders(
                                    baseHeaders = initialHeaders,
                                    reqHeaders = reqHeaders,
                                    currentPageUrl = pageUrl,
                                    webViewUserAgent = wvUa,
                                    reqUrl = reqUrl
                                )
                                mainHandler.post {
                                    if (shouldReplaceSniffedStream(
                                            currentUrl = detectedM3u8Url,
                                            currentType = detectedStreamType,
                                            candidateUrl = reqUrl,
                                            candidateType = sniffedType!!
                                        )
                                    ) {
                                        detectedM3u8Url = reqUrl
                                        detectedStreamType = sniffedType
                                        detectedStreamHeaders = mergedHdrs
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
                    loadUrl(request.episode.url, initialHeaders)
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
                    detectedStreamType = "hls"
                    detectedStreamHeaders = emptyMap()
                    val headers = buildEmbedRequestHeaders(request.item, request.episode)
                    val customUserAgent = headers.entries
                        .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                        ?.value
                        .orEmpty()
                    val wv = webViewHolder[0]
                    if (wv != null) {
                        if (customUserAgent.isNotBlank()) {
                            wv.settings.userAgentString = customUserAgent
                            webViewUaHolder[0] = customUserAgent
                        }
                        wv.loadUrl(targetUrl, headers)
                    }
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

        pageErrorBanner?.let { msg ->
            EmbedPageErrorOverlay(
                message = msg,
                accent = vodAccent,
                onReload = {
                    pageErrorBanner = null
                    isPageLoading = true
                    webViewHolder[0]?.reload()
                },
                modifier = Modifier.align(Alignment.Center)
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

        if (!isBrowseSpa && showControls) {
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
                    val normalizedUrl = StripchatMouflonDecryptor.normalizeSniffedUrl(directUrl)
                    val currentPageUrl = webViewHolder[0]?.url.orEmpty().ifBlank { loadedUrlHolder[0].orEmpty() }.ifBlank { request.episode.url }
                    val wvUa = webViewHolder[0]?.settings?.userAgentString.orEmpty().ifBlank { VodWebPageResolver.MOBILE_CHROME_UA }
                    val effectiveHdrs = detectedStreamHeaders.ifEmpty {
                        mergeSniffedHeaders(
                            baseHeaders = emptyMap(),
                            reqHeaders = emptyMap(),
                            currentPageUrl = currentPageUrl,
                            webViewUserAgent = wvUa,
                            reqUrl = normalizedUrl
                        )
                    }
                    val explicitRef = effectiveHdrs.entries
                        .firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                        ?.value
                        ?: extractOriginUrl(currentPageUrl).ifBlank { currentPageUrl }
                    val directChannel = request.item.toPlaybackChannel(
                        episode = request.episode.copy(
                            url = normalizedUrl,
                            streamType = detectedStreamType,
                            headers = effectiveHdrs,
                            skipDefaultReferer = true
                        ),
                        overrideReferer = explicitRef
                    )
                    runCatching { CookieManager.getInstance().flush() }
                    onSwitchToExoPlayer(directChannel)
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
        } else if (!isBrowseSpa) {
            Surface(
                onClick = {
                    showControls = true
                    interactionTick++
                },
                color = Color(0x52020617),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Hiện điều khiển",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
    }
}

private fun buildEmbedRequestHeaders(item: VodItem, episode: VodEpisode): Map<String, String> {
    val headers = LinkedHashMap<String, String>()
    episode.headers.forEach { (k, v) ->
        if (k.isNotBlank() && v.isNotBlank()) headers[k.trim()] = v.trim()
    }
    if (!episode.skipDefaultReferer && item.referer.isNotBlank() && headers.keys.none { it.equals("Referer", ignoreCase = true) }) {
        headers["Referer"] = item.referer
    }
    return headers
}

private val GOOGLE_BAIT_DOMAINS = listOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "google-analytics.com", "googletagmanager.com", "cloudflareinsights.com"
)

private val BLOCKED_AD_DOMAINS = listOf(
    "popads.net", "popcash.net", "exoclick.com", "exosrv.com", "juicyads.com",
    "trafficjunky.net", "adsterra", "propellerads", "hilltopads",
    "clickadu", "tsyndicate", "realsrv", "chaturbate", "stripchat",
    "acscdn", "adskeeper", "mgid.com", "adxcontent.com", "magsrv.com",
    "pemsrv.com", "histats.com", "dtscout.com", "adsco.re", "jads.co",
    "displayvertising.com", "short-link.app", "waust.at", "coosync.com",
    "onclickalgo.com"
)

private fun isAntiAdblockEmbedPage(rawUrl: String): Boolean {
    val lower = rawUrl.lowercase(Locale.US)
    return "streamc." in lower ||
        "nguonc" in lower ||
        "embedc." in lower ||
        "phimapi." in lower ||
        "ophim" in lower ||
        "mixdrop" in lower ||
        "mixdroop" in lower ||
        "mxdrop" in lower ||
        "m1xdrop" in lower ||
        "mdzsmut" in lower ||
        "vidara." in lower ||
        "ogbnequ." in lower ||
        "abstream." in lower
}

internal fun isSameTargetSiteFamily(rawUrl: String, allowedRootDomain: String): Boolean {
    val allowed = allowedRootDomain.trim().lowercase(Locale.US)
    if (allowed.isBlank()) return false
    val reqHost = runCatching { java.net.URI(rawUrl).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    if (reqHost.isBlank()) return false
    val reqRoot = extractRootDomain(rawUrl)
    if (reqRoot == allowed) return true
    val isStripchatFamily = allowed == "stripchat.com" ||
        allowed == "stripchat.global" ||
        allowed == "stripchatgirls.com"
    if (isStripchatFamily) {
        return reqHost == "stripchat.com" || reqHost.endsWith(".stripchat.com") ||
            reqHost == "stripchat.global" || reqHost.endsWith(".stripchat.global") ||
            reqHost == "stripchatgirls.com" || reqHost.endsWith(".stripchatgirls.com") ||
            reqHost == "strpst.com" || reqHost.endsWith(".strpst.com") ||
            reqHost.contains(".doppiocdn.") || reqHost.startsWith("doppiocdn.")
    }
    if (allowed == "chaturbate.com") {
        return reqHost == "chaturbate.com" || reqHost.endsWith(".chaturbate.com") ||
            reqHost == "highwebmedia.com" || reqHost.endsWith(".highwebmedia.com")
    }
    return false
}

internal fun isBlockedAdHost(rawUrl: String, allowedRootDomain: String = ""): Boolean {
    if (isSameTargetSiteFamily(rawUrl, allowedRootDomain)) return false
    val host = runCatching { java.net.URI(rawUrl).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    if (host.isBlank()) return false
    return BLOCKED_AD_DOMAINS.any { it in host } || GOOGLE_BAIT_DOMAINS.any { it in host }
}

internal fun isBlockedAdRequest(
    rawUrl: String,
    allowGoogleBait: Boolean = false,
    allowedRootDomain: String = ""
): Boolean {
    if (isSameTargetSiteFamily(rawUrl, allowedRootDomain)) return false
    val lower = rawUrl.lowercase(Locale.US)
    val host = runCatching { java.net.URI(rawUrl).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    if (host.isNotBlank()) {
        if (BLOCKED_AD_DOMAINS.any { it in host }) return true
        if (!allowGoogleBait && GOOGLE_BAIT_DOMAINS.any { it in host }) return true
    }
    if ("/redirect?" in lower && "apk" in lower) return true
    return "/banner-popup" in lower ||
        "/banner-popunder" in lower ||
        "/shared/banner.js" in lower ||
        "/img/banners/" in lower ||
        "/images/banners/" in lower ||
        "/uploads/banners/" in lower ||
        "popunder.js" in lower ||
        ("catfish" in lower && (".js" in lower || ".gif" in lower)) ||
        "c168n." in lower ||
        "c168_pop" in lower ||
        "mb66" in lower ||
        "okfun88" in lower
}

internal fun detectSniffedStreamType(
    rawUrl: String,
    fromVideoDom: Boolean = false,
    requestHeaders: Map<String, String> = emptyMap()
): String? {
    if (!rawUrl.startsWith("http", ignoreCase = true)) return null
    val lower = rawUrl.lowercase(Locale.US)
    val pathOnly = lower.substringBefore('?').substringBefore('#')
    if ("/ads/" in lower || "/cpa/" in lower || "advert" in lower || "vast" in lower || "preroll" in lower || "doubleclick" in lower) return null
    if (pathOnly.endsWith(".ts") ||
        pathOnly.endsWith(".m4s") ||
        pathOnly.endsWith(".mp3") ||
        pathOnly.endsWith(".aac") ||
        pathOnly.endsWith(".jpg") ||
        pathOnly.endsWith(".jpeg") ||
        pathOnly.endsWith(".png") ||
        pathOnly.endsWith(".webp") ||
        pathOnly.endsWith(".gif") ||
        pathOnly.endsWith(".vtt") ||
        pathOnly.endsWith(".srt") ||
        pathOnly.endsWith(".js") ||
        pathOnly.endsWith(".css") ||
        pathOnly.endsWith(".svg") ||
        pathOnly.endsWith(".woff2")
    ) {
        return null
    }
    val isJunkVideo = "thumb" in lower ||
        "preview" in lower ||
        "ad_" in lower ||
        pathOnly.endsWith("/media.mp4") ||
        pathOnly == "media.mp4" ||
        "_init_" in pathOnly ||
        "_init." in pathOnly ||
        ".doppiocdn." in lower
    val explicitMatch = when {
        ".m3u8" in lower ||
            ("/manifest-s1/" in lower && pathOnly.endsWith(".vl")) ||
            pathOnly.endsWith(".vl") ||
            ("/hls2/" in pathOnly && pathOnly.endsWith(".txt")) ||
            pathOnly.endsWith("/master.txt") -> "hls"
        "googlevideo.com/videoplayback" in lower ||
            "mxcontent.net/v" in lower ||
            "mxdcontent.net/v" in lower ||
            "tapecontent.net/get_video" in lower -> "mp4"
        pathOnly.endsWith(".mp4") || pathOnly.endsWith(".mkv") || pathOnly.endsWith(".webm") -> {
            if (isJunkVideo) null else "mp4"
        }
        else -> null
    }
    if (explicitMatch != null) return explicitMatch
    if (fromVideoDom && !isJunkVideo) {
        return if (".m3u8" in lower) "hls" else "mp4"
    }
    if (requestHeaders.isNotEmpty() && !isJunkVideo) {
        val fetchDest = requestHeaders.entries
            .firstOrNull { it.key.equals("Sec-Fetch-Dest", ignoreCase = true) }
            ?.value?.lowercase(Locale.US).orEmpty()
        val rangeHdr = requestHeaders.entries
            .firstOrNull { it.key.equals("Range", ignoreCase = true) }
            ?.value?.lowercase(Locale.US).orEmpty()
        if (fetchDest == "video" || rangeHdr.startsWith("bytes=")) {
            return if (".m3u8" in lower) "hls" else "mp4"
        }
    }
    return null
}

internal fun shouldReplaceSniffedStream(
    currentUrl: String?,
    currentType: String,
    candidateUrl: String,
    candidateType: String
): Boolean {
    if (currentUrl == null) return true
    if (currentType != "hls" && candidateType == "hls") return true
    if (currentType == "hls" && candidateType == "hls") {
        val curLower = currentUrl.lowercase(Locale.US)
        val candLower = candidateUrl.lowercase(Locale.US)
        if (".doppiocdn." in curLower && ".doppiocdn." in candLower) {
            fun score(u: String): Int {
                var s = 0
                if ("blurred" !in u) s += 10
                if ("/master/" in u) s += 4
                if ("psch=" in u && "pkey=" in u) s += 3
                return s
            }
            return score(candLower) > score(curLower)
        }
        val curIsMaster = "master" in curLower
        val candIsMaster = "master" in candLower
        if (candIsMaster && !curIsMaster) return true
    }
    return false
}

private fun isLikelyEmbedPlayerUrl(rawUrl: String): Boolean {
    val path = runCatching { Uri.parse(rawUrl).path?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
    if (path.isBlank()) return false
    return "/e/" in path ||
        "/embed" in path ||
        "/v/" in path ||
        "/f/" in path ||
        "/d/" in path ||
        "/player" in path ||
        path.endsWith(".html")
}

private fun extractOriginUrl(rawUrl: String): String {
    return runCatching {
        val u = Uri.parse(rawUrl)
        val scheme = u.scheme?.takeIf { it.isNotBlank() } ?: return ""
        val host = u.host?.takeIf { it.isNotBlank() } ?: return ""
        val port = if (u.port > 0) ":${u.port}" else ""
        "$scheme://$host$port"
    }.getOrDefault("")
}

private fun collectCookiesForStream(reqUrl: String, currentPageUrl: String): String {
    val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
    val parts = LinkedHashMap<String, String>()
    fun addCookiesFrom(url: String) {
        if (!url.startsWith("http", ignoreCase = true)) return
        val raw = runCatching { cm.getCookie(url).orEmpty() }.getOrDefault("")
        raw.split(';').forEach { pair ->
            val trimmed = pair.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val k = trimmed.substring(0, eq).trim()
                if (k.isNotBlank()) parts[k] = trimmed.substring(eq + 1).trim()
            }
        }
    }
    if (extractRootDomain(reqUrl) == extractRootDomain(currentPageUrl)) {
        addCookiesFrom(currentPageUrl)
    }
    addCookiesFrom(reqUrl)
    return parts.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

private fun mergeSniffedHeaders(
    baseHeaders: Map<String, String>,
    reqHeaders: Map<String, String>,
    currentPageUrl: String,
    webViewUserAgent: String,
    reqUrl: String
): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    fun putNormalized(key: String, value: String) {
        if (value.isBlank()) return
        val existing = out.keys.firstOrNull { it.equals(key, ignoreCase = true) }
        if (existing != null) out.remove(existing)
        out[key] = value.trim()
    }

    val pageOrigin = extractOriginUrl(currentPageUrl)
    val pageRoot = extractRootDomain(currentPageUrl)
    val reqRoot = extractRootDomain(reqUrl)
    val baseRef = baseHeaders.entries.firstOrNull { it.key.equals("Referer", ignoreCase = true) }?.value.orEmpty()
    val reqRef = reqHeaders.entries.firstOrNull { it.key.equals("Referer", ignoreCase = true) }?.value.orEmpty()
    val reqOrigin = reqHeaders.entries.firstOrNull { it.key.equals("Origin", ignoreCase = true) }?.value.orEmpty()
    val reqUa = reqHeaders.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value.orEmpty()

    // NEVER inherit parent-site Referer (e.g. listing site) onto a 3rd-party embed CDN stream!
    val safeRef = when {
        reqRef.startsWith("http", true) && (baseRef.isBlank() || extractRootDomain(reqRef) != extractRootDomain(baseRef) || extractRootDomain(reqRef) == pageRoot) -> reqRef
        pageOrigin.isNotBlank() -> "$pageOrigin/"
        currentPageUrl.startsWith("http", true) -> currentPageUrl
        else -> ""
    }
    if (safeRef.isNotBlank()) putNormalized("Referer", safeRef)

    val safeOrigin = when {
        reqOrigin.startsWith("http", true) -> reqOrigin
        pageOrigin.isNotBlank() && reqRoot.isNotBlank() && reqRoot != pageRoot -> pageOrigin
        else -> ""
    }
    if (safeOrigin.isNotBlank()) putNormalized("Origin", safeOrigin)

    putNormalized("User-Agent", reqUa.ifBlank { webViewUserAgent })

    val reqCookie = reqHeaders.entries.firstOrNull { it.key.equals("Cookie", ignoreCase = true) }?.value.orEmpty()
    val sessionCookie = reqCookie.ifBlank { collectCookiesForStream(reqUrl, currentPageUrl) }
    if (sessionCookie.isNotBlank()) putNormalized("Cookie", sessionCookie)

    return out
}

private const val JS_BLOCK_POPUPS =
    "(function(){try{window.open=function(){return {closed:false,close:function(){},focus:function(){},blur:function(){},postMessage:function(){}};};window.alert=function(){};window.confirm=function(){return false;};}catch(e){}})();"

private const val JS_PROBE_VIDEO_SRC =
    "(function(){try{" +
        "function norm(u){if(!u)return '';u=(''+u).trim();if(!u||u.indexOf('blob:')===0||u.indexOf('data:')===0)return '';if(u.indexOf('//')===0)return 'https:'+u;return u.indexOf('http')===0?u:'';}" +
        "if(window.MDCore){var m=norm(window.MDCore.wurl||window.MDCore.furl||'');if(m)return m;}" +
        "try{if(typeof window.jwplayer==='function'){var pi=window.jwplayer().getPlaylistItem();if(pi){var jf=norm(pi.file||(pi.sources&&pi.sources[0]&&pi.sources[0].file)||'');if(jf)return jf;}}}catch(e){}" +
        "try{if(window.videojs&&typeof window.videojs.getAllPlayers==='function'){var ps=window.videojs.getAllPlayers();if(ps&&ps[0]&&typeof ps[0].currentSrc==='function'){var vf=norm(ps[0].currentSrc());if(vf)return vf;}}}catch(e){}" +
        "var v=document.querySelector('video');" +
        "if(!v){var fs=document.querySelectorAll('iframe');for(var i=0;i<fs.length;i++){try{v=fs[i].contentDocument.querySelector('video');if(v)break;}catch(e){}}}" +
        "if(!v)return '';" +
        "var s=norm(v.currentSrc||v.getAttribute('src')||'');" +
        "if(!s){var srcEl=v.querySelector('source');if(srcEl)s=norm(srcEl.getAttribute('src')||'');}" +
        "return s;" +
        "}catch(e){return '';}})();"

private const val JS_PROBE_VIDEO_ASPECT =
    "(function(){try{var v=document.querySelector('video');if(!v){var fs=document.querySelectorAll('iframe');for(var i=0;i<fs.length;i++){try{v=fs[i].contentDocument.querySelector('video');if(v)break;}catch(e){}}}if(v&&v.videoWidth>0&&v.videoHeight>0){return v.videoWidth+'x'+v.videoHeight;}return '';}catch(e){return '';}})();"

private const val JS_STRIPCHAT_PLAYER_HELPER =
    "(function(){try{" +
        "try{var ls=window.localStorage;if(ls){ls.setItem('videoQuality','best');ls.setItem('hlsQuality','source');}}catch(e){}" +
        "var ageBtns=document.querySelectorAll('[data-testid=\"enter-button\"],.visitors-agreement button,.age-gate__confirm,button');" +
        "for(var i=0;i<ageBtns.length;i++){var b=ageBtns[i];var t=(b.innerText||'').trim();" +
        "if(b.getAttribute('data-testid')==='enter-button'||(t.length>0&&t.length<45&&/(tôi đủ 18|i am over 18|i'm over 18|enter stripchat|vào trang|đồng ý)/i.test(t))){" +
        "if(b.offsetParent!==null){try{b.click();break;}catch(e){}}}}" +
        "var v=document.querySelector('video');if(v){v.muted=false;if(v.paused){try{v.play();}catch(e){}}}" +
        "var hlsInst=window.__hls||window.hls||null;" +
        "if(hlsInst&&hlsInst.levels&&hlsInst.levels.length>0){var topIdx=hlsInst.levels.length-1;try{hlsInst.currentLevel=topIdx;hlsInst.loadLevel=topIdx;}catch(e){}}" +
        "}catch(e){}})();"

private const val JS_SOFT_AUTOPLAY =
    "(function(){try{" +
        "if(window.__qln_soft_play===1){return;}window.__qln_soft_play=1;" +
        "var tries=0;var iv=setInterval(function(){" +
        "tries++;var v=document.querySelector('video');" +
        "if(v){if(v.readyState>=2&&!v.paused){clearInterval(iv);return;}if(v.paused){try{v.play();}catch(e){}}}" +
        "if(tries>14){clearInterval(iv);}},700);" +
        "}catch(e){}})();"

private const val JS_AD_AND_GATE_CLEANUP =
    "if(!document.getElementById('__qln_ad_css')){" +
        "var css='[class*=\"banner-ad\"],[class*=\"overlay-ad\"]," +
        "#banner-preload-popup,.banner-preload,#bannerCatfish,.tt-banner-catfish,.tt-banner-top,.tt-banner-underplayer," +
        "#banner-popunder,[class*=\"catfish\"],[id*=\"catfish\"],[class*=\"preload-popup\"]" +
        "{display:none !important;visibility:hidden !important;pointer-events:none !important;}';" +
        "var st=document.createElement('style');st.id='__qln_ad_css';st.type='text/css';st.appendChild(document.createTextNode(css));" +
        "(document.head||document.documentElement).appendChild(st);}" +
        "var adSel='#banner-preload-popup,.banner-preload,#bannerCatfish,.tt-banner-catfish,#banner-popunder,.tt-banner-top,.tt-banner-underplayer';" +
        "document.querySelectorAll(adSel).forEach(function(el){try{el.remove();}catch(e){el.style.display='none';}});" +
        "try{if(document.body){document.body.style.overflow='';document.body.classList.remove('vp-locked');}}catch(e){}" +
        "var ag=document.getElementById('age-gate');" +
        "if(ag){try{document.cookie='nn_age_ok=1; Max-Age=2592000; Path=/; SameSite=Lax'+(location.protocol==='https:'?'; Secure':'');}catch(e){}" +
        "var agBtn=ag.querySelector('.age-gate__confirm,button[type=\"submit\"],form button');" +
        "if(agBtn){try{agBtn.click();}catch(e){}}" +
        "try{document.body.classList.remove('age-gate-open');}catch(e){}" +
        "try{Array.prototype.forEach.call(document.body.children,function(el){el.inert=false;});}catch(e){}" +
        "try{if(document.body.contains(ag)){ag.remove();}}catch(e){}}" +
        "if(!ag){var gate=/(18\\+|18\\s*tu[oổ]i|đủ\\s*18|du\\s*18|vào\\s*trang|vao\\s*trang|đồng\\s*ý|dong\\s*y|tôi\\s*đã\\s*đủ|toi\\s*da\\s*du|xác\\s*nhận|chap\\s*nhan|chấp\\s*nhận|enter\\s*site)/i;" +
        "var nodes=document.querySelectorAll('button,a,div[role=\"button\"],span[role=\"button\"]');" +
        "for(var i=0;i<nodes.length;i++){var el=nodes[i];if(el.hasAttribute('data-movie-link'))continue;" +
        "if(!el.closest('[role=\"dialog\"],[id*=\"gate\"],[class*=\"gate\"],[id*=\"age\"],[class*=\"age\"],[class*=\"modal\"],[id*=\"modal\"]'))continue;" +
        "var t=(el.innerText||'').trim();if(t.length>0&&t.length<55&&gate.test(t)){try{el.click();break;}catch(e){}}}}"

private const val JS_SPA_CLEANER =
    "(function(){try{$JS_AD_AND_GATE_CLEANUP}catch(e){}})();"

private const val JS_PLAYER_BOOSTER =
    "(function(){try{" +
        JS_AD_AND_GATE_CLEANUP +
        "if(window.__qln_wv_boost===1){return;}window.__qln_wv_boost=1;" +
        "var sel=['.jw-icon-display','.vjs-big-play-button','.video2-btn','button[aria-label*=\"lay\"]','[class*=\"play-button\"]','[class*=\"play-btn\"]','.fp-play'];" +
        "var tries=0;var timer=setInterval(function(){" +
        "tries++;var v=document.querySelector('video');" +
        "if(v){if(v.readyState>=2&&!v.paused){clearInterval(timer);return;}v.muted=false;if(v.paused){try{v.play();}catch(e){}}}" +
        "for(var j=0;j<sel.length;j++){var el=document.querySelector(sel[j]);if(el&&el.offsetParent!==null){try{el.click();}catch(e){}break;}}" +
        "if(tries>20){clearInterval(timer);}" +
        "},650);" +
        "}catch(e){}})();"

private const val JS_ISOLATE_PLAYER =
    "(function(){try{" +
        "if(window.__qln_iso_run===1){return;}window.__qln_iso_run=1;" +
        "var bad=/facebook|disqus|recaptcha|doubleclick|googlesyndication|adservice|banner|c168|mb66|okfun/i;" +
        "var hideSel='header,nav,footer,aside,.sidebar,#comments,.comments-area,.widget,.related-posts,.post-meta,.video-info,.video-meta,.server-list,.tt-banner-top,.tt-banner-catfish,.tt-banner-underplayer';" +
        "var tries=0;" +
        "function pickTarget(){" +
        "var v=document.querySelector('video');" +
        "if(v){var vr=v.getBoundingClientRect();if(vr.width>=120&&vr.height>=70)return v;}" +
        "var frames=document.querySelectorAll('iframe');" +
        "for(var i=0;i<frames.length;i++){var f=frames[i];var s=(f.src||f.getAttribute('data-src')||'').toLowerCase();" +
        "if(!s||bad.test(s))continue;var r=f.getBoundingClientRect();if(r.width>=140&&r.height>=80)return f;}" +
        "return null;}" +
        "function applyIso(t){" +
        "document.querySelectorAll(hideSel).forEach(function(el){if(!el.contains(t)){el.style.display='none';}});" +
        "try{document.documentElement.style.background='#000';document.documentElement.style.overflow='hidden';" +
        "if(document.body){document.body.style.background='#000';document.body.style.overflow='hidden';document.body.style.margin='0';document.body.style.padding='0';}}catch(e){}" +
        "t.style.position='fixed';t.style.top='0';t.style.left='0';t.style.right='0';t.style.bottom='0';t.style.inset='0';" +
        "t.style.width='100vw';t.style.height='100vh';t.style.maxWidth='100vw';t.style.maxHeight='100vh';" +
        "t.style.zIndex='999999';t.style.border='0';t.style.margin='0';t.style.padding='0';t.style.background='#000';" +
        "try{window.scrollTo(0,0);}catch(e){}}" +
        "var first=pickTarget();if(first){applyIso(first);return;}" +
        "var iv=setInterval(function(){tries++;var t=pickTarget();if(t){applyIso(t);clearInterval(iv);return;}if(tries>=16){clearInterval(iv);}},500);" +
        "}catch(e){}})();"

@Composable
private fun BrowseSpaTopBar(
    title: String,
    canGoBack: Boolean,
    detectedM3u8Url: String?,
    vodAccent: Color,
    applyStatusBarPadding: Boolean = false,
    onSwitchSource: (() -> Unit)? = null,
    onOpenSourceManager: (() -> Unit)? = null,
    onOpenSecurity: (() -> Unit)? = null,
    verifyActionLabel: String? = null,
    onVerifyDone: (() -> Unit)? = null,
    onBack: () -> Unit,
    onSwitchToExoPlayer: (String) -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A101D))
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (canGoBack) {
            Surface(
                onClick = onBack,
                color = colors.surface800,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Lùi",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Surface(
            onClick = { onSwitchSource?.invoke() },
            enabled = onSwitchSource != null,
            color = colors.surface800,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, vodAccent.copy(alpha = 0.55f)),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onSwitchSource != null) {
                    Text(
                        text = "Đổi",
                        color = vodAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = vodAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (!verifyActionLabel.isNullOrBlank() && onVerifyDone != null) {
            Surface(
                onClick = onVerifyDone,
                color = Color(0xFF10B981),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = verifyActionLabel,
                    color = Color(0xFF022C22),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        if (detectedM3u8Url != null) {
            EmbedActionPill(
                icon = Icons.Rounded.PlayArrow,
                label = "Exo",
                accent = vodAccent,
                highlighted = true,
                onClick = { onSwitchToExoPlayer(detectedM3u8Url) }
            )
        }
        Surface(
            onClick = onReload,
            color = colors.surface800,
            shape = CircleShape,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Tải lại", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        if (onOpenSecurity != null) {
            Surface(
                onClick = onOpenSecurity,
                color = colors.surface800,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Khóa 18+", tint = vodAccent, modifier = Modifier.size(15.dp))
                }
            }
        }
        if (onOpenSourceManager != null) {
            Surface(
                onClick = onOpenSourceManager,
                color = colors.surface800,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Quản lý nguồn", tint = Color.White, modifier = Modifier.size(16.dp))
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
    val compactMobile = !isTv && !isFullscreen
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD9020617), Color(0x73020617), Color.Transparent)
                )
            )
            .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
            .padding(horizontal = if (compactMobile) 8.dp else 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 6.dp else 8.dp)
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
                    fontSize = if (compactMobile) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$episodeLabel • WebView",
                    color = Color(0xFFCBD5E1),
                    fontSize = if (compactMobile) 10.sp else 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (detectedM3u8Url != null) {
                EmbedActionPill(
                    icon = Icons.Rounded.PlayArrow,
                    label = if (compactMobile) "Exo" else "ExoPlayer",
                    accent = accentColor,
                    highlighted = true,
                    onClick = { onSwitchToExoPlayer(detectedM3u8Url) }
                )
            }

            if (!isTv && hasRotateToggle) {
                if (compactMobile) {
                    EmbedCompactIconButton(
                        icon = Icons.Rounded.ScreenRotation,
                        contentDescription = "Xoay",
                        onClick = onRotate
                    )
                } else {
                    EmbedActionPill(
                        icon = Icons.Rounded.ScreenRotation,
                        label = "Xoay",
                        accent = vodAccent,
                        onClick = onRotate
                    )
                }
            }

            if (compactMobile) {
                EmbedCompactIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Tải lại",
                    onClick = onReload
                )
            } else {
                EmbedActionPill(
                    icon = Icons.Rounded.Refresh,
                    label = "Tải lại",
                    accent = vodAccent,
                    onClick = onReload
                )
            }
        }
    }
}

@Composable
private fun EmbedCompactIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color(0xB81E293B),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(16.dp))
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

@Composable
private fun EmbedPageErrorOverlay(
    message: String,
    accent: Color,
    onReload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xE60B1120),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
        modifier = modifier.padding(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            EmbedActionPill(
                icon = Icons.Rounded.Refresh,
                label = "Tải lại",
                accent = accent,
                highlighted = true,
                onClick = onReload
            )
        }
    }
}

private val JS_CAPTURE_DOM_AND_INPUTS = """
(function() {
  var extra = [];
  try {
    var fields = document.querySelectorAll('input,textarea');
    for (var i = 0; i < fields.length; i++) {
      var v = fields[i].value || '';
      if (v && (v.indexOf('manifest.json') !== -1 || v.indexOf('stremio://') !== -1)) {
        extra.push(v);
      }
    }
    var links = document.querySelectorAll('a[href*="manifest.json"],a[href^="stremio://"]');
    for (var j = 0; j < links.length; j++) {
      var h = links[j].href || links[j].getAttribute('href') || '';
      if (h) extra.push(h);
    }
  } catch (e) {}
  try {
    var ps = window.__PRELOADED_STATE__;
    if (ps && typeof ps === 'object') {
      var slim = {
        user: ps.user || null,
        favorites: ps.favorites || null,
        favoriteModels: ps.favoriteModels || null,
        myFavorites: ps.myFavorites || null,
        tagPage: ps.tagPage ? { models: (ps.tagPage.models || []).slice(0, 60) } : null,
        tags: ps.tags || null,
        tagGroups: ps.tagGroups || null
      };
      var sj = JSON.stringify(slim);
      if (sj && sj.length <= 200000) {
        extra.push('<!--QLN_SC_STATE:' + sj + '-->');
      }
    }
  } catch (e) {}
  var html = document.documentElement ? document.documentElement.outerHTML : '';
  return extra.length > 0 ? (extra.join('\n') + '\n' + html) : html;
})();
""".trimIndent()

private fun extractRootDomain(rawUrl: String): String {
    val host = runCatching { java.net.URI(rawUrl).host?.lowercase(Locale.US).orEmpty() }
        .getOrDefault("")
    if (host.isBlank()) return ""
    val parts = host.split('.').filter { it.isNotBlank() }
    return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
}
