package com.quangln.tv.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.player.LiveTvVietsubUiState
import com.quangln.tv.core.player.LiveVietsubActiveTier
import kotlinx.coroutines.delay

@Composable
fun LiveTvVietsubCaptionOverlay(
    uiState: LiveTvVietsubUiState,
    fontSizeSp: Float,
    showStatusPill: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (!uiState.enabled) return
    val vi = uiState.vietnameseLine.trim()
    val orig = uiState.originalLine.trim()
    val partialVi = uiState.partialVietnameseLine.trim()
    val partialOrig = uiState.partialOriginalLine.trim()
    val err = uiState.lastError?.trim().orEmpty()
    val isWarnState = uiState.activeTier == LiveVietsubActiveTier.WAITING_CONFIG || err.isNotEmpty()
    var transientWarnVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.activeTier, err, uiState.statusBadge) {
        if (isWarnState) {
            transientWarnVisible = true
            delay(4_000L)
            transientWarnVisible = false
        } else {
            transientWarnVisible = false
        }
    }

    val hasBadge = showStatusPill || transientWarnVisible
    if (vi.isEmpty() && orig.isEmpty() && partialVi.isEmpty() && partialOrig.isEmpty() && !hasBadge && !uiState.isSpeakingDub) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (uiState.isSpeakingDub) {
            Surface(
                color = Color(0xCC020617),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (uiState.activeSpeakerLabel.isNotBlank()) "Thuyết minh • ${uiState.activeSpeakerLabel}" else "Đang thuyết minh Live",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (hasBadge) {
            val isWarn = uiState.activeTier == LiveVietsubActiveTier.WAITING_CONFIG || err.isNotEmpty()
            val dotColor = when {
                isWarn -> Color(0xFFF59E0B)
                uiState.isProcessingAudio -> accent
                uiState.speechLevel > 0.12f -> Color(0xFF22C55E)
                else -> accent.copy(alpha = 0.65f)
            }
            val badgeText = when {
                err.isNotEmpty() -> "⚠ ${err.take(54)}"
                else -> uiState.statusBadge
            }
            if (badgeText.isNotBlank()) {
                Surface(
                    color = Color(0xA6020617),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, (if (isWarn) Color(0xFFF59E0B) else accent).copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = badgeText,
                            color = if (isWarn) Color(0xFFFDE68A) else Color(0xFFE2E8F0),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (vi.isNotEmpty() || orig.isNotEmpty() || partialVi.isNotEmpty() || partialOrig.isNotEmpty()) {
            Surface(
                color = Color(0xC2020617),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.widthIn(max = 720.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (orig.isNotEmpty() && vi.isNotEmpty()) {
                        Text(
                            text = orig,
                            color = Color(0xFFCBD5E1),
                            fontSize = (fontSizeSp - 3f).coerceIn(10f, 18f).sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (vi.isNotEmpty()) {
                        Text(
                            text = vi,
                            style = TextStyle(
                                color = Color.White,
                                fontSize = fontSizeSp.coerceIn(13f, 24f).sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = (fontSizeSp.coerceIn(13f, 24f) * 1.28f).sp,
                                textAlign = TextAlign.Center,
                                shadow = Shadow(
                                    color = Color.Black,
                                    offset = Offset(1.2f, 1.2f),
                                    blurRadius = 3f
                                )
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (partialVi.isNotEmpty()) {
                        if (partialOrig.isNotEmpty() && !partialOrig.equals(partialVi, ignoreCase = true)) {
                            Text(
                                text = partialOrig,
                                color = Color(0xFFCBD5E1),
                                fontSize = (fontSizeSp - 3f).coerceIn(10f, 18f).sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$partialVi…",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = fontSizeSp.coerceIn(13f, 24f).sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = (fontSizeSp.coerceIn(13f, 24f) * 1.28f).sp,
                                textAlign = TextAlign.Center,
                                shadow = Shadow(
                                    color = Color.Black,
                                    offset = Offset(1.2f, 1.2f),
                                    blurRadius = 3f
                                )
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
