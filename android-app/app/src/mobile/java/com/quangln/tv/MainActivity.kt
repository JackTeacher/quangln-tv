package com.quangln.tv

import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.quangln.tv.core.data.ThemeMode
import com.quangln.tv.core.data.UpscaleMode
import com.quangln.tv.core.vod.VodViewModel
import com.quangln.tv.ui.mobile.MobileRootScreen
import com.quangln.tv.ui.shared.BrandSplashOverlay
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import com.quangln.tv.ui.theme.QuanglnTvTheme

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
    private var isInPipState by mutableStateOf(false)
    private var canAutoEnterPip by mutableStateOf(false)
    private var isImmersiveState by mutableStateOf(false)
    private var lastIsDarkBars by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        }
        applySystemBarAppearance(isDark = true, immersive = false)
        viewModel.handleGoogleAuthCallbackUri(intent?.data)
        val previousCrash = QuanglnApp.readLastCrash(this)

        setContent {
            var crashText by remember { mutableStateOf(previousCrash) }
            var safeModeBypassFestive by remember { mutableStateOf(false) }
            val trace = crashText

            if (trace != null) {
                QuanglnTvTheme {
                    val colors = LocalQuanglnColors.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background950)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = colors.surface900,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.widthIn(max = 560.dp)
                        ) {
                            Column(modifier = Modifier.padding(22.dp)) {
                                Text(
                                    text = "Nhật ký lỗi lần mở trước",
                                    color = colors.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = trace,
                                        color = colors.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (FestiveThemeResolver.isVisualEffectCrashTrace(trace)) {
                                                safeModeBypassFestive = true
                                                viewModel.setFestiveTheme(FestiveTheme.NONE)
                                            }
                                            QuanglnApp.clearLastCrash(this@MainActivity)
                                            crashText = null
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Xóa lỗi & Vào lại", maxLines = 1, softWrap = false, fontSize = 12.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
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
                                        },
                                        modifier = Modifier.weight(0.75f)
                                    ) {
                                        Text("Sao chép", color = colors.accent, maxLines = 1, softWrap = false, fontSize = 12.5.sp)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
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
                                        text = "Chế độ an toàn (Tắt lễ hội & GPU)",
                                        color = colors.warning,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val showLaunchSplash by viewModel.showLaunchSplash.collectAsStateWithLifecycle()

                val systemDark = isSystemInDarkTheme()
                val isDark = when (settings.themeMode) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> systemDark
                }

                LaunchedEffect(Unit) {
                    updatePipParamsIfSupported()
                }

                LaunchedEffect(isDark, isImmersiveState) {
                    lastIsDarkBars = isDark
                    val barStyle = if (isDark || isImmersiveState) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    runCatching { enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle) }
                    applySystemBarAppearance(isDark = isDark, immersive = isImmersiveState)
                }

                val resolvedFestive = remember(settings.festiveTheme, safeModeBypassFestive) {
                    if (safeModeBypassFestive) FestiveTheme.NONE else FestiveThemeResolver.resolveToday(settings.festiveTheme)
                }
                QuanglnTvTheme(
                    accentTheme = settings.accentTheme,
                    themeMode = settings.themeMode,
                    festiveTheme = resolvedFestive
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MobileRootScreen(
                            viewModel = viewModel,
                            isInPipMode = isInPipState,
                            onEnterPip = { enterPipNow() },
                            onToggleImmersive = { immersive ->
                                isImmersiveState = immersive
                                setImmersiveSystemBars(immersive, isDark)
                            },
                            onPipEligibilityChanged = { eligible ->
                                if (canAutoEnterPip != eligible) {
                                    canAutoEnterPip = eligible
                                    updatePipParamsIfSupported()
                                }
                            },
                            getVodViewModel = { vodViewModel }
                        )

                        if (showLaunchSplash && !isInPipState) {
                            BrandSplashOverlay(onFinished = { viewModel.markLaunchSplashFinished() })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleGoogleAuthCallbackUri(intent.data)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && canAutoEnterPip) {
            enterPipNow()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState = isInPictureInPictureMode
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updatePipParamsIfSupported()
        applySystemBarAppearance(isDark = lastIsDarkBars, immersive = isImmersiveState)
    }

    private fun enterPipNow() {
        runCatching { enterPictureInPictureMode(buildPipParams(autoEnter = true)) }
    }

    private fun updatePipParamsIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { setPictureInPictureParams(buildPipParams(autoEnter = canAutoEnterPip)) }
        }
    }

    private fun buildPipParams(autoEnter: Boolean = canAutoEnterPip): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        val decorWidth = window.decorView.width
        if (decorWidth > 0) {
            builder.setSourceRectHint(Rect(0, 0, decorWidth, (decorWidth * 9) / 16))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun applySystemBarAppearance(isDark: Boolean, immersive: Boolean) {
        runCatching {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            val useDarkIcons = !isDark && !immersive
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
        }
    }

    private fun setImmersiveSystemBars(immersive: Boolean, isDark: Boolean) {
        runCatching {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            val useDarkIcons = !isDark && !immersive
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
            if (immersive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
