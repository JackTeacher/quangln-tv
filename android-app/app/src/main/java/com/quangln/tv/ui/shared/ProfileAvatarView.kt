package com.quangln.tv.ui.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quangln.tv.R

val availableProfileAvatars: List<Pair<String, String>> = listOf(
    "brand" to "Logo App",
    "shiba" to "Cún Shiba",
    "girl" to "Bé gái",
    "grandpa" to "Ông nội",
    "boy" to "Bé trai",
    "woman" to "Phụ nữ",
    "cat" to "Mèo con",
    "robot" to "TV Bot"
)

@Composable
fun ProfileAvatarView(
    avatarId: String,
    size: Dp,
    modifier: Modifier = Modifier,
    isKids: Boolean = false,
    isEditing: Boolean = false,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp
) {
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(
                    if (borderWidth > 0.dp) {
                        Modifier.border(borderWidth, borderColor, CircleShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            if (avatarId == "brand") {
                Image(
                    painter = painterResource(R.drawable.quangln_brand_logo),
                    contentDescription = "Avatar QUANGLN TV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (avatarId) {
                        "shiba" -> drawShibaAvatar()
                        "girl" -> drawHumanAvatar(
                            bg = Color(0xFFE97883),
                            hair = Color(0xFF1F2937),
                            shirt = Color(0xFFF9A8D4),
                            longHair = true,
                            glasses = false,
                            hoodie = false
                        )
                        "grandpa" -> drawHumanAvatar(
                            bg = Color(0xFFA3D95B),
                            hair = Color(0xFFE5E7EB),
                            shirt = Color(0xFFCA9B3B),
                            longHair = false,
                            glasses = true,
                            hoodie = false
                        )
                        "boy" -> drawHumanAvatar(
                            bg = Color(0xFFA5E3F9),
                            hair = Color(0xFF111827),
                            shirt = Color(0xFF3B82F6),
                            longHair = false,
                            glasses = false,
                            hoodie = true
                        )
                        "woman" -> drawHumanAvatar(
                            bg = Color(0xFFA78BFA),
                            hair = Color(0xFF3B1E14),
                            shirt = Color(0xFFF472B6),
                            longHair = true,
                            glasses = true,
                            hoodie = false
                        )
                        "cat" -> drawCatAvatar()
                        else -> drawRobotAvatar()
                    }
                }
            }

            if (isEditing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Chỉnh sửa",
                        tint = Color.White,
                        modifier = Modifier.size((size.value * 0.30f).coerceIn(14f, 34f).dp)
                    )
                }
            }
        }

        if (isKids) {
            val badgeSize = (size.value * 0.27f).coerceIn(14f, 30f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E))
                    .border(1.5.dp, Color(0xFF020617), CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChildCare,
                    contentDescription = "Trẻ em",
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun DrawScope.drawShibaAvatar() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFFF59E42))

    // Ears
    val leftEar = Path().apply {
        moveTo(w * 0.22f, h * 0.36f)
        lineTo(w * 0.28f, h * 0.14f)
        lineTo(w * 0.40f, h * 0.28f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(w * 0.78f, h * 0.36f)
        lineTo(w * 0.72f, h * 0.14f)
        lineTo(w * 0.60f, h * 0.28f)
        close()
    }
    drawPath(leftEar, Color(0xFF78350F))
    drawPath(rightEar, Color(0xFF78350F))

    // White belly & cheeks
    drawOval(Color.White, topLeft = Offset(w * 0.08f, h * 0.40f), size = Size(w * 0.84f, h * 0.68f))

    // Forehead orange blaze
    drawCircle(Color(0xFFF59E42), radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.36f))
    drawOval(Color.White, topLeft = Offset(w * 0.32f, h * 0.39f), size = Size(w * 0.36f, h * 0.28f))

    // Happy squinted eyes
    drawArc(
        color = Color(0xFF1F2937),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.26f, h * 0.38f),
        size = Size(w * 0.14f, h * 0.10f),
        style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFF1F2937),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.60f, h * 0.38f),
        size = Size(w * 0.14f, h * 0.10f),
        style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
    )

    // Nose & tongue
    drawOval(Color(0xFF1F2937), topLeft = Offset(w * 0.45f, h * 0.46f), size = Size(w * 0.10f, h * 0.07f))
    drawOval(Color(0xFFF472B6), topLeft = Offset(w * 0.46f, h * 0.54f), size = Size(w * 0.08f, h * 0.09f))

    // Cute paws
    drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.32f, h * 0.78f))
    drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.68f, h * 0.78f))
    drawCircle(Color(0xFF9CA3AF), radius = w * 0.07f, center = Offset(w * 0.32f, h * 0.78f), style = Stroke(w * 0.018f))
    drawCircle(Color(0xFF9CA3AF), radius = w * 0.07f, center = Offset(w * 0.68f, h * 0.78f), style = Stroke(w * 0.018f))
}

private fun DrawScope.drawHumanAvatar(
    bg: Color,
    hair: Color,
    shirt: Color,
    longHair: Boolean,
    glasses: Boolean,
    hoodie: Boolean
) {
    val w = size.width
    val h = size.height
    val skin = Color(0xFFFFD8BE)
    drawRect(bg)

    // Back long hair silhouette
    if (longHair) {
        drawRoundRect(
            color = hair,
            topLeft = Offset(w * 0.24f, h * 0.20f),
            size = Size(w * 0.52f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.26f, w * 0.26f)
        )
    }

    // Shoulders & shirt
    drawRoundRect(
        color = shirt,
        topLeft = Offset(w * 0.19f, h * 0.68f),
        size = Size(w * 0.62f, h * 0.38f),
        cornerRadius = CornerRadius(w * 0.25f, w * 0.25f)
    )
    if (hoodie) {
        drawLine(Color.White.copy(alpha = 0.8f), Offset(w * 0.43f, h * 0.74f), Offset(w * 0.43f, h * 0.92f), strokeWidth = w * 0.022f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.8f), Offset(w * 0.57f, h * 0.74f), Offset(w * 0.57f, h * 0.92f), strokeWidth = w * 0.022f, cap = StrokeCap.Round)
    }

    // Neck
    drawRect(skin, topLeft = Offset(w * 0.43f, h * 0.58f), size = Size(w * 0.14f, h * 0.14f))

    // Face
    drawOval(skin, topLeft = Offset(w * 0.29f, h * 0.26f), size = Size(w * 0.42f, h * 0.38f))

    // Hair cap
    drawArc(
        color = hair,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(w * 0.28f, h * 0.21f),
        size = Size(w * 0.44f, h * 0.26f)
    )

    // Eyes
    drawCircle(Color(0xFF111827), radius = w * 0.025f, center = Offset(w * 0.41f, h * 0.44f))
    drawCircle(Color(0xFF111827), radius = w * 0.025f, center = Offset(w * 0.59f, h * 0.44f))

    // Glasses
    if (glasses) {
        drawCircle(Color(0xFF374151), radius = w * 0.068f, center = Offset(w * 0.41f, h * 0.44f), style = Stroke(w * 0.018f))
        drawCircle(Color(0xFF374151), radius = w * 0.068f, center = Offset(w * 0.59f, h * 0.44f), style = Stroke(w * 0.018f))
        drawLine(Color(0xFF374151), Offset(w * 0.478f, h * 0.44f), Offset(w * 0.522f, h * 0.44f), strokeWidth = w * 0.018f)
    }

    // Smile
    drawArc(
        color = Color(0xFF9F1239),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(w * 0.43f, h * 0.49f),
        size = Size(w * 0.14f, h * 0.08f),
        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawCatAvatar() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF6366F1))
    val earL = Path().apply {
        moveTo(w * 0.24f, h * 0.46f); lineTo(w * 0.28f, h * 0.20f); lineTo(w * 0.44f, h * 0.34f); close()
    }
    val earR = Path().apply {
        moveTo(w * 0.76f, h * 0.46f); lineTo(w * 0.72f, h * 0.20f); lineTo(w * 0.56f, h * 0.34f); close()
    }
    drawPath(earL, Color(0xFFF8FAFC))
    drawPath(earR, Color(0xFFF8FAFC))
    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.22f, h * 0.30f), size = Size(w * 0.56f, h * 0.48f))
    drawCircle(Color(0xFF0F172A), radius = w * 0.032f, center = Offset(w * 0.39f, h * 0.50f))
    drawCircle(Color(0xFF0F172A), radius = w * 0.032f, center = Offset(w * 0.61f, h * 0.50f))
    drawOval(Color(0xFFF472B6), topLeft = Offset(w * 0.46f, h * 0.57f), size = Size(w * 0.08f, h * 0.05f))
}

private fun DrawScope.drawRobotAvatar() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF0EA5E9))
    drawLine(Color.White, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.30f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF22D3EE), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.16f))
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(w * 0.22f, h * 0.30f),
        size = Size(w * 0.56f, h * 0.44f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    drawCircle(Color(0xFF22D3EE), radius = w * 0.045f, center = Offset(w * 0.39f, h * 0.49f))
    drawCircle(Color(0xFF22D3EE), radius = w * 0.045f, center = Offset(w * 0.61f, h * 0.49f))
    drawLine(Color(0xFF22D3EE), Offset(w * 0.40f, h * 0.62f), Offset(w * 0.60f, h * 0.62f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
}
