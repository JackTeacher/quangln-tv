package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.data.KidsLockReason
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

private val vkbRows = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
    listOf("A", "S", "D", "F", "G", "H", "J", "K", "L", "Đ"),
    listOf("Z", "X", "C", "V", "B", "N", "M", "Ă", "Â", "Ê"),
    listOf("Ô", "Ơ", "Ư", "Á", "À", "Ả", "Ã", "Ạ", "É", "Ó")
)

private val vkbUrlRows = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "/"),
    listOf("z", "x", "c", "v", "b", "n", "m", ".", "-", "_"),
    listOf(":", "?", "=", "&", "%", "#", "+", "@", "~", ";")
)

@Composable
fun TvVirtualKeyboardModal(
    initialText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Bàn phím ảo — Nhập tên hồ sơ",
    placeholder: String = "Chạm phím bên dưới để nhập tên...",
    maxLength: Int = 22,
    urlMode: Boolean = false
) {
    val colors = LocalQuanglnColors.current
    val safeMaxLen = maxLength.coerceAtLeast(1)
    var text by remember(initialText, safeMaxLen) { mutableStateOf(initialText.take(safeMaxLen)) }
    var isUppercase by remember { mutableStateOf(false) }
    val firstKeyFocus = remember { FocusRequester() }
    val activeRows = if (urlMode) vkbUrlRows else vkbRows

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstKeyFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950.copy(alpha = 0.90f))
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Back, Key.Escape -> {
                        onDismiss()
                        true
                    }
                    Key.Backspace -> {
                        text = text.dropLast(1)
                        true
                    }
                    else -> false
                }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        M3Surface(
            color = colors.surface900,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, colors.accent),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(min = 560.dp, max = 780.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Text(
                            text = title,
                            color = colors.accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                    Text(
                        text = "${text.length}/$safeMaxLen",
                        color = colors.textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }

                M3Surface(
                    color = colors.background950,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = text.ifEmpty { placeholder },
                        color = if (text.isEmpty()) colors.textSecondary else colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (urlMode) 15.sp else 18.sp,
                        fontFamily = if (urlMode) FontFamily.Monospace else FontFamily.Default,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                if (urlMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("https://", "http://", ".com", ".net", "/api.php/provide/vod/").forEach { snippet ->
                            TvFocusButton(
                                label = snippet,
                                onClick = {
                                    if (snippet.startsWith("http") && !text.startsWith("http")) {
                                        text = (snippet + text).take(safeMaxLen)
                                    } else {
                                        text = (text + snippet).take(safeMaxLen)
                                    }
                                },
                                modifier = Modifier.weight(if (snippet.length > 10) 1.6f else 1f)
                            )
                        }
                    }
                }

                activeRows.forEachIndexed { rowIdx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEachIndexed { colIdx, ch ->
                            val disp = if (isUppercase) ch.uppercase() else ch.lowercase()
                            val mod = if (rowIdx == 1 && colIdx == 0) {
                                Modifier.weight(1f).focusRequester(firstKeyFocus)
                            } else {
                                Modifier.weight(1f)
                            }
                            TvFocusButton(
                                label = disp,
                                onClick = {
                                    if (text.length < safeMaxLen) text += disp
                                },
                                modifier = mod
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusButton(
                        label = if (isUppercase) "HOA" else "thường",
                        selected = isUppercase,
                        onClick = { isUppercase = !isUppercase },
                        modifier = Modifier.weight(1.1f)
                    )
                    if (!urlMode) {
                        TvFocusButton(
                            label = "Cách",
                            onClick = {
                                if (text.length < safeMaxLen && !text.endsWith(" ")) text += " "
                            },
                            modifier = Modifier.weight(1.5f)
                        )
                    }
                    TvFocusButton(
                        label = "Xóa 1",
                        onClick = { text = text.dropLast(1) },
                        modifier = Modifier.weight(1f)
                    )
                    TvFocusButton(
                        label = "Xóa hết",
                        onClick = { text = "" },
                        modifier = Modifier.weight(1f)
                    )
                    TvFocusButton(
                        label = "Hủy",
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.9f)
                    )
                    TvFocusButton(
                        label = "Xong",
                        selected = true,
                        onClick = { onConfirm(text.trim()) },
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        }
    }
}

@Composable
fun TvKidsLockOverlay(
    profile: UserProfile,
    reason: KidsLockReason,
    onSubmitParentPin: (String) -> Boolean,
    onSwitchProfileWithPin: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var showPinPrompt by remember { mutableStateOf(false) }
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(showPinPrompt) {
        if (!showPinPrompt) {
            delay(80)
            runCatching { primaryFocus.requestFocus() }
        }
    }

    val isBedtime = reason == KidsLockReason.BEDTIME
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF1E1B4B), Color(0xFF060913))
                )
            )
            .padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0x336366F1)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isBedtime) Icons.Rounded.Bedtime else Icons.Rounded.TimerOff,
                    contentDescription = null,
                    tint = Color(0xFFA5B4FC),
                    modifier = Modifier.size(38.dp)
                )
            }
            Text(
                text = if (isBedtime) {
                    "Đã tới giờ đi ngủ (${profile.bedtimeStartHHmm} – 06:00)!"
                } else {
                    "Đã hết thời lượng xem hôm nay!"
                },
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isBedtime) {
                    "Hồ sơ ${profile.name} tự động tạm khóa vào ban đêm để bé nghỉ ngơi đúng giờ."
                } else {
                    "Hồ sơ ${profile.name} đã xem đủ ${profile.watchedMinutesToday}/${profile.dailyQuotaMinutes + profile.bedtimeBonusMinutes} phút hôm nay."
                },
                color = Color(0xFFC7D2FE),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                M3Surface(
                    color = colors.surface900.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (profile.dailyQuotaMinutes > 0) {
                            "Hạn mức: ${profile.dailyQuotaMinutes}p/ngày"
                        } else {
                            "Hạn mức: Không giới hạn"
                        },
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                M3Surface(
                    color = colors.surface900.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF818CF8))
                ) {
                    Text(
                        text = if (profile.bedtimeEnabled) {
                            "Giờ đi ngủ: ${profile.bedtimeStartHHmm} – 06:00"
                        } else {
                            "Giờ đi ngủ: Đang tắt"
                        },
                        color = Color(0xFFA5B4FC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvFocusButton(
                    label = "Phụ huynh mở thêm 15p (PIN)",
                    selected = true,
                    onClick = { showPinPrompt = true },
                    modifier = Modifier
                        .weight(1.2f)
                        .focusRequester(primaryFocus)
                )
                TvFocusButton(
                    label = "Đổi hồ sơ khác (PIN)",
                    onClick = onSwitchProfileWithPin,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (showPinPrompt) {
            TvPinModal(
                channelName = profile.name,
                titleOverride = "Phụ huynh mở thêm +15 phút",
                subtitleOverride = "Nhập mã PIN gia đình hoặc PIN phụ huynh để tiếp tục",
                onSubmitPin = { entered ->
                    val ok = onSubmitParentPin(entered)
                    if (ok) showPinPrompt = false
                    ok
                },
                onDismiss = { showPinPrompt = false }
            )
        }
    }
}
