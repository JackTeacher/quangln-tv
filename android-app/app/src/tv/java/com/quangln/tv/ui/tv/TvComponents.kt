package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.core.data.ChannelHealth
import com.quangln.tv.core.data.EpgProgram
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvMenuActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    if (selected) 1.5.dp else 1.dp,
                    if (selected) colors.accent else colors.borderSubtle
                ),
                shape = RoundedCornerShape(11.dp)
            ),
            focusedBorder = Border(
                BorderStroke(3.dp, colors.accent),
                shape = RoundedCornerShape(11.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface800.copy(alpha = 0.86f),
            focusedContainerColor = colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(11.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) colors.accent else colors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (selected) colors.accent else colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvFocusButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val colors = LocalQuanglnColors.current
    TvSurface(
        onClick = onClick,
        modifier = modifier,
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle),
                shape = RoundedCornerShape(9.dp)
            ),
            focusedBorder = Border(
                BorderStroke(3.dp, colors.accent),
                shape = RoundedCornerShape(9.dp)
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) colors.accent else colors.surface800,
            focusedContainerColor = if (selected) colors.accent else colors.surface800
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(9.dp))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onAccent else colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun parseChannelBrandColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun rememberBrandFocusGlow(brandColor: Color) = ClickableSurfaceDefaults.glow(
    focusedGlow = Glow(
        elevationColor = brandColor.copy(alpha = 0.45f),
        elevation = 14.dp
    )
)

@Composable
fun TvChannelHealthDot(
    health: ChannelHealth?,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val tint = when (health) {
        ChannelHealth.ALIVE -> colors.success
        ChannelHealth.DEAD -> colors.danger
        ChannelHealth.UNKNOWN, null -> return
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(tint)
    )
}

private val tvHmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

data class TvEpgSnapshot(
    val nowTitle: String,
    val nowSlot: String,
    val progress: Float,
    val remainingMinutes: Long?,
    val nextStart: String,
    val nextTitle: String
)

fun resolveTvEpgSnapshot(
    programs: List<EpgProgram>?,
    fallbackGroup: String,
    nowMs: Long
): TvEpgSnapshot {
    val current = programs?.firstOrNull { it.isNow(nowMs) }
    val next = programs?.firstOrNull { it.isUpcoming(nowMs) }
    val progress = if (current == null) {
        0.45f
    } else {
        val span = (current.endTimeMs - current.startTimeMs).coerceAtLeast(1L)
        ((nowMs - current.startTimeMs).toFloat() / span.toFloat()).coerceIn(0.05f, 1f)
    }
    val remaining = current?.let { ((it.endTimeMs - nowMs) / 60_000L).coerceAtLeast(1L) }
    val nextStart = next?.let {
        Instant.ofEpochMilli(it.startTimeMs)
            .atZone(ZoneId.systemDefault())
            .format(tvHmFormatter)
    }.orEmpty()
    return TvEpgSnapshot(
        nowTitle = current?.title ?: "Phát sóng trực tiếp • $fallbackGroup",
        nowSlot = current?.slotLabel.orEmpty(),
        progress = progress,
        remainingMinutes = remaining,
        nextStart = nextStart,
        nextTitle = next?.title ?: "Chương trình khung giờ kế tiếp"
    )
}
