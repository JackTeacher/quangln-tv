package com.quangln.tv.ui.mobile

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.data.Channel
import com.quangln.tv.core.data.EpgProgram
import com.quangln.tv.core.data.FestiveTheme
import com.quangln.tv.core.data.FootballMatch
import com.quangln.tv.core.data.WeatherInfo
import com.quangln.tv.ui.shared.ChannelLogoBadge
import com.quangln.tv.ui.shared.LivePulseDot
import com.quangln.tv.ui.shared.LunarDateInfo
import com.quangln.tv.ui.shared.iconForGroup
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

internal fun parseChannelBrandColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

internal fun categoryAccentColor(group: String, fallback: Color): Color {
    val g = group.lowercase()
    return when {
        g.contains("18+") || g.contains("16+") -> Color(0xFFF43F5E)
        g.contains("quốc gia") || g.contains("vtv") -> Color(0xFFEF4444)
        g.contains("địa phương") -> Color(0xFF8B5CF6)
        g.contains("thể thao") || g.contains("bóng đá") -> Color(0xFF10B981)
        g.contains("tin") || g.contains("thời sự") -> Color(0xFF38BDF8)
        g.contains("quốc tế") -> Color(0xFFF59E0B)
        g.contains("thiếu nhi") || g.contains("trẻ em") -> Color(0xFFEC4899)
        g.contains("phim") || g.contains("giải trí") -> Color(0xFF6366F1)
        else -> fallback
    }
}

internal fun formatVietnamShortDate(): String {
    val cal = Calendar.getInstance()
    val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "T2"
        Calendar.TUESDAY -> "T3"
        Calendar.WEDNESDAY -> "T4"
        Calendar.THURSDAY -> "T5"
        Calendar.FRIDAY -> "T6"
        Calendar.SATURDAY -> "T7"
        else -> "CN"
    }
    val d = cal.get(Calendar.DAY_OF_MONTH)
    val m = cal.get(Calendar.MONTH) + 1
    return "$dayOfWeek, ${d.toString().padStart(2, '0')}/${m.toString().padStart(2, '0')}"
}

private enum class WeatherScene {
    RAIN,
    NIGHT,
    MORNING,
    AFTERNOON
}

private fun resolveWeatherScene(description: String, hour: Int): WeatherScene {
    val desc = description.lowercase()
    return when {
        desc.contains("mưa") || desc.contains("dông") || desc.contains("bão") ||
            desc.contains("rain") || desc.contains("storm") -> WeatherScene.RAIN
        hour < 5 || hour >= 18 -> WeatherScene.NIGHT
        hour in 5..11 -> WeatherScene.MORNING
        else -> WeatherScene.AFTERNOON
    }
}

@Composable
internal fun HomeAnimatedWeatherRibbon(
    liveWeather: WeatherInfo,
    lunar: LunarDateInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val scene = remember(liveWeather.description, hour) {
        resolveWeatherScene(liveWeather.description, hour)
    }
    val solarText = remember { formatVietnamShortDate() }

    val transition = rememberInfiniteTransition(label = "weather_sky")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (scene == WeatherScene.RAIN) 1400 else 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weather_phase"
    )

    val activeFestive = colors.festiveTheme
    val gradientColors = if (activeFestive != FestiveTheme.NONE && activeFestive != FestiveTheme.AUTO) {
        when (activeFestive) {
            FestiveTheme.TET_2027 -> if (colors.isDark) {
                listOf(Color(0xFF340B10), Color(0xFF471217), Color(0xFF3A1610))
            } else {
                listOf(Color(0xFFFFF1F2), Color(0xFFFEF3C7), Color(0xFFFFE4E6))
            }
            FestiveTheme.CHRISTMAS -> if (colors.isDark) {
                listOf(Color(0xFF0A281F), Color(0xFF103429), Color(0xFF102A33))
            } else {
                listOf(Color(0xFFECFDF5), Color(0xFFF0F9FF), Color(0xFFD1FAE5))
            }
            else -> if (colors.isDark) {
                listOf(Color(0xFF0E1738), Color(0xFF17224C), Color(0xFF0F2640))
            } else {
                listOf(Color(0xFFFFFBEB), Color(0xFFEFF6FF), Color(0xFFFEF9C3))
            }
        }
    } else if (colors.isDark) {
        when (scene) {
            WeatherScene.RAIN -> listOf(Color(0xFF0E1B30), Color(0xFF162742), Color(0xFF1E2B48))
            WeatherScene.NIGHT -> listOf(Color(0xFF0D1633), Color(0xFF152248), Color(0xFF1E1B42))
            WeatherScene.MORNING -> listOf(Color(0xFF1E2238), Color(0xFF28273E), Color(0xFF312636))
            WeatherScene.AFTERNOON -> listOf(Color(0xFF0F213B), Color(0xFF183052), Color(0xFF192B4D))
        }
    } else {
        when (scene) {
            WeatherScene.RAIN -> listOf(Color(0xFFE0ECFF), Color(0xFFDBEAFE), Color(0xFFE2E8F0))
            WeatherScene.NIGHT -> listOf(Color(0xFFE0E7FF), Color(0xFFEDE9FE), Color(0xFFE2E8F0))
            WeatherScene.MORNING -> listOf(Color(0xFFFFF7ED), Color(0xFFFEF3C7), Color(0xFFE0F2FE))
            WeatherScene.AFTERNOON -> listOf(Color(0xFFE0F2FE), Color(0xFFDBEAFE), Color(0xFFF1F5F9))
        }
    }

    val borderTint = when {
        activeFestive == FestiveTheme.TET_2027 -> Color(0xFFFBBF24).copy(alpha = if (colors.isDark) 0.42f else 0.48f)
        activeFestive == FestiveTheme.CHRISTMAS -> Color(0xFF34D399).copy(alpha = if (colors.isDark) 0.40f else 0.45f)
        activeFestive == FestiveTheme.NEW_YEAR_2027 -> Color(0xFFFACC15).copy(alpha = if (colors.isDark) 0.40f else 0.48f)
        scene == WeatherScene.RAIN -> Color(0xFF38BDF8).copy(alpha = if (colors.isDark) 0.34f else 0.45f)
        scene == WeatherScene.NIGHT -> Color(0xFF818CF8).copy(alpha = if (colors.isDark) 0.32f else 0.40f)
        scene == WeatherScene.MORNING -> Color(0xFFF59E0B).copy(alpha = if (colors.isDark) 0.34f else 0.45f)
        else -> Color(0xFF38BDF8).copy(alpha = if (colors.isDark) 0.30f else 0.40f)
    }

    val weatherIcon = when (scene) {
        WeatherScene.RAIN -> Icons.Rounded.WaterDrop
        WeatherScene.NIGHT -> Icons.Rounded.NightsStay
        WeatherScene.MORNING -> Icons.Rounded.WbSunny
        WeatherScene.AFTERNOON -> Icons.Rounded.Cloud
    }

    val weatherIconTint = when (scene) {
        WeatherScene.RAIN -> if (colors.isDark) Color(0xFF7DD3FC) else Color(0xFF0284C7)
        WeatherScene.NIGHT -> if (colors.isDark) Color(0xFFFDE68A) else Color(0xFF4F46E5)
        WeatherScene.MORNING -> if (colors.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        WeatherScene.AFTERNOON -> if (colors.isDark) Color(0xFFBAE6FD) else Color(0xFF0369A1)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderTint),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(gradientColors))
        ) {
            WeatherSceneCanvas(
                scene = scene,
                phase = phase,
                isDark = colors.isDark,
                modifier = Modifier.matchParentSize()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = weatherIconTint.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = weatherIcon,
                            contentDescription = null,
                            tint = weatherIconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "${liveWeather.tempDisplay} • ${liveWeather.cityName}",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val humidity = liveWeather.humidityPercent?.let { " • Ẩm $it%" }.orEmpty()
                    Text(
                        text = "${liveWeather.description}$humidity",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (colors.isDark) Color(0xFF0A1022).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (colors.isDark) Color.White.copy(alpha = 0.12f) else colors.borderSubtle.copy(alpha = 0.8f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = solarText,
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "${lunar.day}/${lunar.month} Âm lịch",
                            color = if (colors.isDark) Color(0xFFFDE68A) else colors.warning,
                            fontSize = 10.sp,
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
private fun WeatherSceneCanvas(
    scene: WeatherScene,
    phase: Float,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        when (scene) {
            WeatherScene.NIGHT -> {
                val starBase = if (isDark) Color.White else Color(0xFF6366F1)
                val starCoords = listOf(
                    0.18f to 0.24f, 0.34f to 0.68f, 0.48f to 0.20f,
                    0.62f to 0.72f, 0.71f to 0.28f, 0.54f to 0.50f,
                    0.26f to 0.42f, 0.43f to 0.80f
                )
                starCoords.forEachIndexed { idx, (fx, fy) ->
                    val pulse = 0.25f + 0.55f * ((sin((phase * 2f * PI + idx * 1.1).toDouble()).toFloat() + 1f) * 0.5f)
                    drawCircle(
                        color = starBase.copy(alpha = pulse * if (isDark) 0.55f else 0.28f),
                        radius = if (idx % 3 == 0) 2.2f else 1.4f,
                        center = Offset(w * fx, h * fy)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF818CF8).copy(alpha = if (isDark) 0.22f else 0.14f), Color.Transparent),
                        center = Offset(w * 0.08f, h * 0.45f),
                        radius = h * 1.1f
                    ),
                    radius = h * 1.1f,
                    center = Offset(w * 0.08f, h * 0.45f)
                )
            }
            WeatherScene.MORNING -> {
                val pulse = 0.9f + 0.16f * sin((phase * 2f * PI).toDouble()).toFloat()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFBBF24).copy(alpha = if (isDark) 0.24f else 0.22f), Color.Transparent),
                        center = Offset(w * 0.09f, h * 0.48f),
                        radius = h * 1.25f * pulse
                    ),
                    radius = h * 1.25f * pulse,
                    center = Offset(w * 0.09f, h * 0.48f)
                )
            }
            WeatherScene.AFTERNOON -> {
                val drift = (phase - 0.5f) * w * 0.16f
                val cloudColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)
                drawCircle(cloudColor, radius = h * 0.55f, center = Offset(w * 0.46f + drift, h * 0.22f))
                drawCircle(cloudColor, radius = h * 0.42f, center = Offset(w * 0.54f + drift, h * 0.30f))
                drawCircle(cloudColor, radius = h * 0.38f, center = Offset(w * 0.28f - drift * 0.6f, h * 0.85f))
            }
            WeatherScene.RAIN -> {
                val dropColor = if (isDark) Color(0xFF7DD3FC).copy(alpha = 0.22f) else Color(0xFF0284C7).copy(alpha = 0.18f)
                for (i in 0 until 9) {
                    val x = (w * ((i * 0.115f + 0.04f) % 1f))
                    val yOffset = ((phase + i * 0.17f) % 1f) * (h + 22f) - 14f
                    drawLine(
                        color = dropColor,
                        start = Offset(x, yOffset),
                        end = Offset(x - 6f, yOffset + 14f),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeLiveEqualizer(
    color: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val b1 by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.95f, targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        modifier = modifier.size(width = 16.dp, height = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(frac.coerceIn(0.22f, 1f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

@Composable
internal fun HomeSplitBroadcastHero(
    channel: Channel,
    nowProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    latencyMs: Int?,
    isPlayingNow: Boolean,
    isFavorite: Boolean,
    seniorMode: Boolean,
    onWatch: () -> Unit,
    onNextChannel: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val brandColor = remember(channel.color, colors.accent) {
        parseChannelBrandColor(channel.color, colors.accent)
    }
    val nowMs = System.currentTimeMillis()
    val progress = remember(nowProgram?.startTimeMs, nowProgram?.endTimeMs, nowMs / 30_000L) {
        if (nowProgram != null && nowProgram.endTimeMs > nowProgram.startTimeMs) {
            ((nowMs - nowProgram.startTimeMs).toFloat() / (nowProgram.endTimeMs - nowProgram.startTimeMs).toFloat())
                .coerceIn(0.08f, 0.96f)
        } else {
            0.42f
        }
    }
    val remainingMinutes = remember(nowProgram?.endTimeMs, nowMs / 30_000L) {
        nowProgram?.let { (((it.endTimeMs - nowMs).coerceAtLeast(0L)) / 60_000L).toInt() }
    }

    Surface(
        onClick = onWatch,
        shape = RoundedCornerShape(20.dp),
        color = colors.surface900,
        border = BorderStroke(1.dp, brandColor.copy(alpha = if (colors.isDark) 0.36f else 0.40f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            brandColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
                            colors.surface900,
                            colors.accentSecondary.copy(alpha = if (colors.isDark) 0.08f else 0.05f)
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: MINI 16:10 LIVE PREVIEW TILE
                Box(
                    modifier = Modifier
                        .weight(0.50f)
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    brandColor.copy(alpha = if (colors.isDark) 0.85f else 0.92f),
                                    Color(0xFF0A0F1F)
                                )
                            )
                        )
                ) {
                    ChannelLogoBadge(
                        channel = channel,
                        width = 88.dp,
                        height = 46.dp,
                        showFrame = false,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    Surface(
                        color = colors.danger.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LivePulseDot(isLive = isPlayingNow || nowProgram != null)
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        HomeLiveEqualizer(color = Color.White.copy(alpha = 0.92f))
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.24f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.accent)
                        )
                    }
                }

                // RIGHT: METADATA & EPG
                Column(
                    modifier = Modifier.weight(0.50f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!seniorMode) {
                        val metaParts = buildList {
                            add(channel.quality)
                            if (latencyMs != null && latencyMs > 0) add("${latencyMs}ms")
                            if (remainingMinutes != null && remainingMinutes > 0) add("Còn ${remainingMinutes}p")
                        }
                        Text(
                            text = metaParts.joinToString(" • "),
                            color = colors.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = channel.name,
                        color = colors.textPrimary,
                        fontSize = if (seniorMode) 20.sp else 17.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = nowProgram?.title?.takeIf { it.isNotBlank() } ?: channel.group,
                        color = colors.textSecondary,
                        fontSize = if (seniorMode) 13.sp else 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    HorizontalDivider(
                        color = colors.borderSubtle.copy(alpha = 0.6f),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) {
                                append("Tiếp: ")
                            }
                            withStyle(SpanStyle(color = colors.textSecondary, fontWeight = FontWeight.Medium)) {
                                append(nextProgram?.title?.takeIf { it.isNotBlank() } ?: "Xem lịch phát sóng")
                            }
                        },
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // BOTTOM ACTIONS ROW
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onWatch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Xem ngay",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Surface(
                    onClick = onNextChannel,
                    color = colors.surface800,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.height(42.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Đổi kênh",
                            color = colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    onClick = onToggleFavorite,
                    color = if (isFavorite) colors.danger.copy(alpha = 0.16f) else colors.surface800,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, if (isFavorite) colors.danger.copy(alpha = 0.45f) else colors.borderSubtle),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Yêu thích",
                            tint = if (isFavorite) colors.danger else colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeFeatureBentoRow(
    footballMatches: List<FootballMatch>,
    onOpenFootball: () -> Unit,
    onOpenVod: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val liveMatches = remember(footballMatches) { footballMatches.filter { it.isLive } }
    val topLive = liveMatches.firstOrNull()
    val nextMatch = remember(footballMatches) { footballMatches.firstOrNull { it.isScheduled } }
    val footballSubtitle = when {
        topLive != null -> "${topLive.homeShort} ${topLive.homeScore}-${topLive.awayScore} ${topLive.awayShort} • ${topLive.clockLabel}"
        nextMatch != null -> "${nextMatch.homeShort} vs ${nextMatch.awayShort} • ${nextMatch.kickoffVnLabel}"
        else -> "Ngoại hạng Anh • C1"
    }
    val emeraldTint = Color(0xFF10B981)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // LEFT: FOOTBALL BENTO CARD
        Surface(
            onClick = onOpenFootball,
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, emeraldTint.copy(alpha = if (colors.isDark) 0.34f else 0.40f)),
            modifier = Modifier
                .weight(1f)
                .height(124.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color(0xFF0E3328), colors.surface900)
                            } else {
                                listOf(Color(0xFFECFDF5), Color.White)
                            }
                        )
                    )
                    .padding(13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = emeraldTint.copy(alpha = if (colors.isDark) 0.22f else 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SportsSoccer,
                                contentDescription = null,
                                tint = if (colors.isDark) Color(0xFF34D399) else Color(0xFF059669),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Surface(
                        color = if (liveMatches.isNotEmpty()) colors.danger else emeraldTint.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (liveMatches.isNotEmpty()) {
                                LivePulseDot(isLive = true)
                            }
                            Text(
                                text = if (liveMatches.isNotEmpty()) "${liveMatches.size} LIVE" else "LIVE 24/7",
                                color = if (liveMatches.isNotEmpty()) Color.White else if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Bóng đá",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = footballSubtitle,
                        color = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // RIGHT: VOD CINEMA BENTO CARD
        Surface(
            onClick = onOpenVod,
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, colors.accentSecondary.copy(alpha = if (colors.isDark) 0.36f else 0.38f)),
            modifier = Modifier
                .weight(1f)
                .height(124.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(colors.accentSecondary.copy(alpha = 0.24f), colors.surface900)
                            } else {
                                listOf(colors.accentSecondary.copy(alpha = 0.12f), Color.White)
                            }
                        )
                    )
                    .padding(13.dp)
            ) {
                HomeVodPosterFan(modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp))

                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Kho Phim VOD",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "4K • Vietsub tự động",
                        color = colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeVodPosterFan(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(width = 88.dp, height = 46.dp),
        contentAlignment = Alignment.Center
    ) {
        HomeMiniPosterTile(
            label = "4K",
            topColor = Color(0xFFF97316),
            bottomColor = Color(0xFF9A3412),
            modifier = Modifier
                .offset(x = (-22).dp, y = 3.dp)
                .graphicsLayer { rotationZ = -12f }
        )
        HomeMiniPosterTile(
            label = "SUB",
            topColor = Color(0xFF10B981),
            bottomColor = Color(0xFF065F46),
            modifier = Modifier
                .offset(x = 22.dp, y = 3.dp)
                .graphicsLayer { rotationZ = 12f }
        )
        HomeMiniPosterTile(
            label = "VIP",
            topColor = Color(0xFF6366F1),
            bottomColor = Color(0xFF312E81),
            modifier = Modifier.size(width = 34.dp, height = 44.dp)
        )
    }
}

@Composable
private fun HomeMiniPosterTile(
    label: String,
    topColor: Color,
    bottomColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        shadowElevation = 3.dp,
        modifier = modifier.size(width = 30.dp, height = 40.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topColor, bottomColor))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun HomeSectionHeader(
    icon: ImageVector,
    title: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun HomeQuickZapGrid(
    channels: List<Channel>,
    activeChannelId: String?,
    isWideScreen: Boolean,
    onWatchChannel: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val quickCols = if (isWideScreen) 8 else 4
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        channels.chunked(quickCols).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { ch ->
                    val playing = ch.id == activeChannelId
                    val brandColor = remember(ch.color, colors.accent) {
                        parseChannelBrandColor(ch.color, colors.accent)
                    }
                    Surface(
                        onClick = { onWatchChannel(ch) },
                        color = if (playing) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(
                            if (playing) 1.5.dp else 1.dp,
                            if (playing) colors.accent else colors.borderSubtle
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(brandColor.copy(alpha = if (playing) 1f else 0.78f))
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.logoTileBg)
                                ) {
                                    ChannelLogoBadge(
                                        channel = ch,
                                        modifier = Modifier.align(Alignment.Center),
                                        width = 56.dp,
                                        height = 30.dp,
                                        cornerRadius = 6.dp,
                                        showFrame = false
                                    )
                                    if (playing) {
                                        LivePulseDot(
                                            isLive = true,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = ch.displayShort,
                                    color = if (playing) colors.accent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                repeat(quickCols - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun HomeColorfulCategoryStrip(
    groupCounts: List<Pair<String, Int>>,
    onOpenCategory: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        items(groupCounts, key = { it.first }) { (group, count) ->
            val tint = remember(group, colors.accent) { categoryAccentColor(group, colors.accent) }
            Surface(
                onClick = { onOpenCategory(group) },
                color = colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Surface(
                        color = tint.copy(alpha = if (colors.isDark) 0.18f else 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = iconForGroup(group),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = group,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "$count kênh",
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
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
internal fun HomeRecentChannelRail(
    channels: List<Channel>,
    activeChannelId: String?,
    epgTimeline: Map<String, List<EpgProgram>>,
    onWatchChannel: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    val nowMs = System.currentTimeMillis()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(channels, key = { "rec_${it.id}" }) { ch ->
            val playing = ch.id == activeChannelId
            val brandColor = remember(ch.color, colors.accent) { parseChannelBrandColor(ch.color, colors.accent) }
            val nowProg = remember(epgTimeline[ch.id], nowMs / 60_000L) {
                epgTimeline[ch.id]?.firstOrNull { it.isNow(nowMs) }
            }
            val progress = remember(nowProg?.startTimeMs, nowProg?.endTimeMs, nowMs / 60_000L) {
                if (nowProg != null && nowProg.endTimeMs > nowProg.startTimeMs) {
                    ((nowMs - nowProg.startTimeMs).toFloat() / (nowProg.endTimeMs - nowProg.startTimeMs).toFloat())
                        .coerceIn(0.10f, 0.96f)
                } else {
                    0.38f
                }
            }
            Surface(
                onClick = { onWatchChannel(ch) },
                color = if (playing) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    if (playing) 1.5.dp else 1.dp,
                    if (playing) colors.accent else colors.borderSubtle
                )
            ) {
                Column(modifier = Modifier.width(194.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 58.dp, height = 38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.logoTileBg),
                            contentAlignment = Alignment.Center
                        ) {
                            ChannelLogoBadge(
                                channel = ch,
                                width = 50.dp,
                                height = 30.dp,
                                showFrame = false
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.name,
                                color = if (playing) colors.accent else colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = nowProg?.title?.takeIf { it.isNotBlank() } ?: "${ch.group} • ${ch.quality}",
                                color = colors.textSecondary,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.surface800)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .background(if (playing) colors.accent else brandColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeChannelCardRail(
    channels: List<Channel>,
    activeChannelId: String?,
    showFavoriteBadge: Boolean,
    onClickChannel: (Channel) -> Unit
) {
    val colors = LocalQuanglnColors.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(channels, key = { "${if (showFavoriteBadge) "fav" else "intl"}_${it.id}" }) { ch ->
            val playing = ch.id == activeChannelId
            Surface(
                onClick = { onClickChannel(ch) },
                color = if (playing) colors.accent.copy(alpha = 0.14f) else colors.surface900,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    if (playing) 1.5.dp else 1.dp,
                    if (playing) colors.accent else colors.borderSubtle
                )
            ) {
                Box(modifier = Modifier.width(128.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Surface(
                            color = colors.logoTileBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(width = 96.dp, height = 52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ChannelLogoBadge(
                                    channel = ch,
                                    width = 82.dp,
                                    height = 40.dp,
                                    showFrame = false
                                )
                            }
                        }
                        Text(
                            text = ch.name,
                            color = if (playing) colors.accent else colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ch.quality} • ${ch.streams.size} nguồn",
                            color = colors.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (showFavoriteBadge) {
                        Surface(
                            color = colors.danger.copy(alpha = 0.18f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = colors.danger,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeCompactUtilitiesRow(
    sleepRemainingSeconds: Int,
    dvrCount: Int,
    onOpenUtilities: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalQuanglnColors.current
    val sleepText = if (sleepRemainingSeconds > 0) "${(sleepRemainingSeconds + 59) / 60} phút" else "Đang tắt"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        HomeCompactUtilityTile(
            icon = Icons.Rounded.Bedtime,
            title = "Hẹn giờ ngủ",
            subtitle = sleepText,
            tint = colors.warning,
            modifier = Modifier.weight(1f),
            onClick = onOpenUtilities
        )
        HomeCompactUtilityTile(
            icon = Icons.Rounded.Speed,
            title = "Đo mạng",
            subtitle = "Speedtest",
            tint = colors.accent,
            modifier = Modifier.weight(1f),
            onClick = onOpenUtilities
        )
        HomeCompactUtilityTile(
            icon = Icons.Rounded.FiberManualRecord,
            title = "Kho DVR",
            subtitle = "$dvrCount tệp",
            tint = colors.danger,
            modifier = Modifier.weight(1f),
            onClick = onOpenUtilities
        )
    }
}

@Composable
private fun HomeCompactUtilityTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        onClick = onClick,
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                color = tint.copy(alpha = if (colors.isDark) 0.16f else 0.13f),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 10.5.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
