package com.quangln.tv

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FestiveThemeResolver
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.shared.BrandSplashOverlay
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.QuanglnTvTheme
import com.quangln.tv.ui.tv.TvRootScreen

class MainActivity : ComponentActivity() {

    private val viewModel: QuanglnViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                QuanglnViewModel(application) as T
        }
    }

    private val vodViewModel: VodViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                VodViewModel() as T
        }
    }
    private var externalKeyTrigger by mutableStateOf<Pair<Int, Long>?>(null)
    private var windowFocusRestoreToken by mutableIntStateOf(0)
    private var pendingVoiceCallback: ((String) -> Unit)? = null

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val cb = pendingVoiceCallback
        pendingVoiceCallback = null
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                if (cb != null) cb(spoken) else viewModel.tuneByVoiceQuery(spoken)
            }
        }
    }

    private fun launchVoiceSearch(
        prompt: String = "Nói tên kênh (ví dụ: Mở VTV1, VTV3, HTV7)",
        onResult: ((String) -> Unit)? = null
    ) {
        pendingVoiceCallback = onResult
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
        runCatching {
            voiceSearchLauncher.launch(intent)
        }.onFailure {
            pendingVoiceCallback = null
            viewModel.showToast("Thiết bị không hỗ trợ tìm kiếm giọng nói")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        }
        hideSystemBars()
        val previousCrash = QuanglnApp.readLastCrash(this)

        setContent {
            var crashText by remember { mutableStateOf(previousCrash) }
            var safeModeBypassFestive by remember { mutableStateOf(false) }
            val trace = crashText

            LaunchedEffect(Unit) {
                hideSystemBars()
            }

            if (trace != null) {
                QuanglnTvTheme {
                    val colors = LocalQuanglnColors.current
                    val primaryBtnFocus = remember { FocusRequester() }
                    LaunchedEffect(trace) {
                        runCatching { primaryBtnFocus.requestFocus() }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background950)
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = colors.surface900,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.widthIn(max = 780.dp)
                        ) {
                            Column(modifier = Modifier.padding(28.dp)) {
                                Text(
                                    text = "Nhật ký lỗi lần mở trước (QUANGLN TV)",
                                    color = colors.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(12.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 280.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = trace,
                                        color = colors.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = {
                                            if (FestiveThemeResolver.isVisualEffectCrashTrace(trace)) {
                                                safeModeBypassFestive = true
                                                viewModel.setFestiveTheme(FestiveTheme.NONE)
                                            }
                                            QuanglnApp.clearLastCrash(this@MainActivity)
                                            crashText = null
                                        },
                                        modifier = Modifier.focusRequester(primaryBtnFocus)
                                    ) {
                                        Text("Xóa lỗi & Vào lại ứng dụng")
                                    }
                                    OutlinedButton(onClick = {
                                        runCatching {
                                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("crash_log", trace))
                                        }
                                        if (FestiveThemeResolver.isVisualEffectCrashTrace(trace)) {
                                            safeModeBypassFestive = true
                                            viewModel.setFestiveTheme(FestiveTheme.NONE)
                                        }
                                        QuanglnApp.clearLastCrash(this@MainActivity)
                                        crashText = null
                                    }) {
                                        Text("Sao chép nhật ký & Vào lại", color = colors.accent)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        safeModeBypassFestive = true
                                        viewModel.setFestiveTheme(FestiveTheme.NONE)
                                        viewModel.setUpscaleMode(UpscaleMode.OFF)
                                        QuanglnApp.clearLastCrash(this@MainActivity)
                                        crashText = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Vào chế độ an toàn (Tắt hiệu ứng lễ hội & GPU)",
                                        color = colors.warning
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val showLaunchSplash by viewModel.showLaunchSplash.collectAsStateWithLifecycle()

                val resolvedFestive = remember(settings.festiveTheme, safeModeBypassFestive) {
                    if (safeModeBypassFestive) FestiveTheme.NONE else FestiveThemeResolver.resolveToday(settings.festiveTheme)
                }
                QuanglnTvTheme(
                    accentTheme = settings.accentTheme,
                    themeMode = settings.themeMode,
                    festiveTheme = resolvedFestive
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TvRootScreen(
                            viewModel = viewModel,
                            externalKeyTrigger = externalKeyTrigger,
                            windowFocusToken = windowFocusRestoreToken,
                            onLaunchVoiceSearch = { launchVoiceSearch() },
                            onLaunchVoiceInput = { prompt, cb -> launchVoiceSearch(prompt, cb) },
                            getVodViewModel = { vodViewModel },
                            onRequestExitApp = { finish() }
                        )

                        if (showLaunchSplash) {
                            BrandSplashOverlay(onFinished = { viewModel.markLaunchSplashFinished() })
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
            windowFocusRestoreToken++
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_SEARCH,
            KeyEvent.KEYCODE_ASSIST -> {
                launchVoiceSearch()
                return true
            }
            KeyEvent.KEYCODE_CHANNEL_UP,
            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_INFO,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_GUIDE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                externalKeyTrigger = keyCode to System.nanoTime()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun hideSystemBars() {
        runCatching {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
