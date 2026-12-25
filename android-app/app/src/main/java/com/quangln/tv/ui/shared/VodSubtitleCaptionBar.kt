package com.quangln.tv.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.quangln.tv.core.vod.NormalizedRect

@Composable
fun VodSubtitleCaptionBar(
    cueText: String,
    fontSizeSp: Float,
    isSpeakingDub: Boolean,
    speakerLabel: String,
    accent: Color,
    modifier: Modifier = Modifier,
    hardsubBlurMask: Boolean = false,
    activeHardsubBox: NormalizedRect? = null
) {
    val clean = cueText.trim()
    if (clean.isEmpty() && !isSpeakingDub) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isSpeakingDub) {
            Surface(
                color = Color(0xCC020617),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (speakerLabel.isNotBlank()) "Thuyết minh • $speakerLabel" else "Đang thuyết minh",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (clean.isNotEmpty()) {
            val maskActive = hardsubBlurMask && activeHardsubBox != null
            Surface(
                color = if (maskActive) Color(0xEC020617) else Color(0xB8020617),
                shape = RoundedCornerShape(if (maskActive) 8.dp else 10.dp),
                border = if (maskActive) BorderStroke(0.5.dp, Color(0x44FFFFFF)) else null,
                modifier = Modifier.widthIn(max = if (maskActive) 820.dp else 720.dp)
            ) {
                Text(
                    text = clean,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = fontSizeSp.coerceIn(13f, 26f).sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = (fontSizeSp.coerceIn(13f, 26f) * 1.32f).sp,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(
                            color = Color.Black,
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 3.5f
                        )
                    ),
                    modifier = Modifier.padding(
                        horizontal = if (maskActive) 20.dp else 14.dp,
                        vertical = if (maskActive) 9.dp else 6.dp
                    )
                )
            }
        }
    }
}
