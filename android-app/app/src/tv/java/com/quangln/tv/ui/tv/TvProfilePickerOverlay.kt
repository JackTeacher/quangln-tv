package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface as TvSurface
import com.quangln.tv.R
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.availableProfileAvatars
import com.quangln.tv.ui.theme.LocalQuanglnColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvProfilePickerOverlay(
    viewModel: QuanglnViewModel,
    onProfileChosen: () -> Unit,
    onLaunchVoiceInput: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onRegisterBackInterceptor: ((() -> Boolean)?) -> Unit = {}
) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()

    var isEditMode by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<UserProfile?>(null) }
    var editTarget by remember { mutableStateOf<UserProfile?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var focusedProfile by remember(activeProfile.id, settings.profiles) { mutableStateOf(activeProfile) }

    var showVirtualKeyboard by remember { mutableStateOf(false) }
    var showSetPinModal by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onRegisterBackInterceptor {
            when {
                showSetPinModal -> {
                    showSetPinModal = false
                    true
                }
                showVirtualKeyboard -> {
                    showVirtualKeyboard = false
                    true
                }
                pinTarget != null -> {
                    pinTarget = null
                    true
                }
                isCreatingNew || editTarget != null -> {
                    editTarget = null
                    isCreatingNew = false
                    true
                }
                isEditMode -> {
                    isEditMode = false
                    true
                }
                else -> false
            }
        }
        onDispose { onRegisterBackInterceptor(null) }
    }

    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(pinTarget, editTarget, isCreatingNew) {
        if (pinTarget == null && editTarget == null && !isCreatingNew) {
            delay(80)
            runCatching { firstFocus.requestFocus() }
        }
    }

    val ambientAccent = tvModeAccentColor(focusedProfile.resolvedMode, colors.accent)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(
                        ambientAccent.copy(alpha = 0.24f),
                        colors.background950.copy(alpha = 0.96f),
                        colors.background950
                    )
                )
            )
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with QUANGLN TV logo + Quản lý hồ sơ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.quangln_brand_logo),
                        contentDescription = "QUANGLN TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text(
                            text = "QUANGLN TV",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "Hồ sơ gia đình thông minh",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                TvFocusButton(
                    label = if (isEditMode) "Hoàn tất sửa" else "Quản lý hồ sơ",
                    selected = isEditMode,
                    onClick = { isEditMode = !isEditMode }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isEditMode) "Chọn hồ sơ để chỉnh sửa" else "Ai đang xem TV?",
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Dùng phím ◀ ▶ để xem tóm tắt • OK để mở hoặc chỉnh sửa hồ sơ",
                    color = colors.textSecondary,
                    fontSize = 12.5.sp
                )
                Spacer(Modifier.height(22.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    itemsIndexed(settings.profiles, key = { _, p -> p.id }) { idx, profile ->
                        val mod = Modifier
                            .then(if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier)
                            .onFocusChanged { if (it.isFocused) focusedProfile = profile }
                        val isActive = profile.id == settings.activeProfileId
                        val modeAccent = tvModeAccentColor(profile.resolvedMode, colors.accent)
                        TvSurface(
                            onClick = {
                                if (isEditMode) {
                                    editTarget = profile
                                    isCreatingNew = false
                                } else if (viewModel.requiresPinToSwitchTo(profile)) {
                                    pinTarget = profile
                                } else {
                                    viewModel.selectProfile(profile)
                                    onProfileChosen()
                                }
                            },
                            modifier = mod,
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
                            glow = rememberBrandFocusGlow(modeAccent),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    BorderStroke(
                                        if (isActive) 2.dp else 1.dp,
                                        if (isActive) modeAccent else colors.borderSubtle
                                    ),
                                    shape = RoundedCornerShape(18.dp)
                                ),
                                focusedBorder = Border(
                                    BorderStroke(3.dp, modeAccent),
                                    shape = RoundedCornerShape(18.dp)
                                )
                            ),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = colors.surface900.copy(alpha = 0.85f),
                                focusedContainerColor = colors.surface800
                            ),
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp))
                        ) {
                            Box(modifier = Modifier.width(130.dp).padding(12.dp)) {
                                if (isActive) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(colors.success)
                                    )
                                }
                                if (profile.pin.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Có mã PIN",
                                        tint = colors.warning,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(15.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProfileAvatarView(
                                        avatarId = profile.avatarId,
                                        size = 82.dp,
                                        isKids = profile.resolvedMode == ProfileMode.KIDS,
                                        isEditing = isEditMode,
                                        borderColor = if (isActive) modeAccent else colors.borderSubtle,
                                        borderWidth = 2.dp
                                    )
                                    Text(
                                        text = profile.name,
                                        color = colors.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TvProfileModeBadge(mode = profile.resolvedMode)
                                }
                            }
                        }
                    }

                    if (isEditMode || settings.profiles.size < 8) {
                        item {
                            TvSurface(
                                onClick = {
                                    editTarget = null
                                    isCreatingNew = true
                                },
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(BorderStroke(1.dp, colors.borderSubtle), shape = RoundedCornerShape(18.dp)),
                                    focusedBorder = Border(BorderStroke(3.dp, colors.accent), shape = RoundedCornerShape(18.dp))
                                ),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = colors.surface900.copy(alpha = 0.85f),
                                    focusedContainerColor = colors.surface800
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier.width(126.dp).padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(82.dp)
                                            .clip(CircleShape)
                                            .background(colors.surface800),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Thêm hồ sơ", tint = colors.textPrimary, modifier = Modifier.size(34.dp))
                                    }
                                    Text("Thêm hồ sơ", color = colors.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    Text("Tối đa 8", color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Ambient Profile Summary Bar
            M3Surface(
                color = colors.surface900.copy(alpha = 0.90f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                val fMode = focusedProfile.resolvedMode
                val rightSummary = when {
                    fMode == ProfileMode.KIDS -> buildString {
                        if (focusedProfile.dailyQuotaMinutes > 0) {
                            append("${focusedProfile.watchedMinutesToday}/${focusedProfile.dailyQuotaMinutes}p/ngày")
                        } else {
                            append("Không giới hạn phút")
                        }
                        if (focusedProfile.bedtimeEnabled) {
                            append(" • Ngủ ${focusedProfile.bedtimeStartHHmm}")
                        }
                    }
                    focusedProfile.pin.isNotBlank() -> "Khóa PIN riêng • ${focusedProfile.favoriteIds.size} kênh thích"
                    focusedProfile.startupMode == "last_channel" -> "Mở thẳng kênh gần nhất"
                    else -> "${focusedProfile.favoriteIds.size} kênh yêu thích"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = focusedProfile.name,
                            color = ambientAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                        Text("•", color = colors.textSecondary)
                        Text(
                            text = fMode.description,
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = rightSummary,
                        color = colors.warning,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // PIN Verification Modal when switching/opening locked or Kids profile
        pinTarget?.let { target ->
            val exitingKids = activeProfile.resolvedMode == ProfileMode.KIDS && target.id != activeProfile.id && target.pin.isBlank()
            TvPinModal(
                channelName = target.name,
                titleOverride = if (exitingKids) "Thoát chế độ Trẻ em" else "Mở khóa: ${target.name}",
                subtitleOverride = if (exitingKids) {
                    "Nhập mã PIN phụ huynh để chuyển sang ${target.name}"
                } else {
                    "Nhập mã PIN riêng 4 số của hồ sơ ${target.name}"
                },
                onSubmitPin = { entered ->
                    val ok = viewModel.selectProfile(target, entered)
                    if (ok) {
                        pinTarget = null
                        onProfileChosen()
                    }
                    ok
                },
                onDismiss = { pinTarget = null }
            )
        }

        // 2-Column Live Preview TV Profile Editor
        if (isCreatingNew || editTarget != null) {
            val initial = editTarget
            val namePresets = remember {
                listOf("Người Dùng", "Quang LN", "Ông nội", "Bà nội", "Gia đình", "Bố", "Mẹ", "Bé Bống", "Trẻ em", "Khách")
            }
            var presetIdx by remember(initial?.id, isCreatingNew) {
                mutableIntStateOf(namePresets.indexOf(initial?.name).let { if (it >= 0) it else 0 })
            }
            var nameInput by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.name ?: namePresets[0])
            }
            var avatarIdx by remember(initial?.id, isCreatingNew) {
                mutableIntStateOf(
                    availableProfileAvatars.indexOfFirst { it.first == (initial?.avatarId ?: "shiba") }
                        .let { if (it >= 0) it else 1 }
                )
            }
            var selectedMode by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.resolvedMode ?: ProfileMode.STANDARD)
            }
            var pinInput by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.pin.orEmpty())
            }
            var startupMode by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.startupMode ?: "home")
            }
            var dailyQuotaMinutes by remember(initial?.id, isCreatingNew) {
                mutableIntStateOf(initial?.dailyQuotaMinutes ?: 60)
            }
            var bedtimeEnabled by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.bedtimeEnabled ?: false)
            }
            var bedtimeStartHHmm by remember(initial?.id, isCreatingNew) {
                mutableStateOf(initial?.bedtimeStartHHmm ?: "21:30")
            }

            val modalFirst = remember { FocusRequester() }
            LaunchedEffect(showVirtualKeyboard, showSetPinModal) {
                if (!showVirtualKeyboard && !showSetPinModal) {
                    delay(80)
                    runCatching { modalFirst.requestFocus() }
                }
            }

            val draftAccent = tvModeAccentColor(selectedMode, colors.accent)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background950.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                M3Surface(
                    color = colors.surface900,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, draftAccent),
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .fillMaxHeight(0.90f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (initial != null) "Chỉnh sửa hồ sơ: ${initial.name}" else "Tạo hồ sơ TV mới",
                                color = draftAccent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            TvFocusButton(
                                label = "Quay lại",
                                onClick = {
                                    editTarget = null
                                    isCreatingNew = false
                                }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // LEFT 36%: Live Preview Card
                            M3Surface(
                                color = colors.background950.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                modifier = Modifier
                                    .weight(0.36f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "XEM TRƯỚC TRỰC TIẾP",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    M3Surface(
                                        color = colors.surface800,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(2.5.dp, draftAccent),
                                        modifier = Modifier.width(172.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ProfileAvatarView(
                                                avatarId = availableProfileAvatars[avatarIdx].first,
                                                size = 84.dp,
                                                isKids = selectedMode == ProfileMode.KIDS,
                                                borderColor = draftAccent,
                                                borderWidth = 2.dp
                                            )
                                            Text(
                                                text = nameInput.ifBlank { "Thành viên" },
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 16.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            TvProfileModeBadge(mode = selectedMode)
                                            Text(
                                                text = if (pinInput.length == 4) "PIN riêng: $pinInput" else "Không đặt PIN",
                                                color = if (pinInput.length == 4) colors.warning else colors.textSecondary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = selectedMode.description,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // RIGHT 64%: Scrollable D-Pad Controls
                            Column(
                                modifier = Modifier
                                    .weight(0.64f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // 1. Name: Preset / Voice / Virtual Keyboard
                                Text("1. Tên hồ sơ (Mẫu / Giọng nói / Bàn phím ảo)", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    TvFocusButton(
                                        label = "$nameInput (Đổi mẫu)",
                                        onClick = {
                                            presetIdx = (presetIdx + 1) % namePresets.size
                                            nameInput = namePresets[presetIdx]
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(modalFirst)
                                    )
                                    TvFocusButton(
                                        label = "Giọng nói",
                                        onClick = {
                                            onLaunchVoiceInput("Nói tên hồ sơ thành viên") { spoken ->
                                                nameInput = spoken.take(22)
                                            }
                                        }
                                    )
                                    TvFocusButton(
                                        label = "Bàn phím ảo",
                                        selected = true,
                                        onClick = { showVirtualKeyboard = true }
                                    )
                                }

                                // 2. Horizontal Avatar Picker Strip
                                Text("2. Chọn Avatar trực quan", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    itemsIndexed(availableProfileAvatars, key = { _, pair -> pair.first }) { idx, (avId, _) ->
                                        val isSel = idx == avatarIdx
                                        TvSurface(
                                            onClick = { avatarIdx = idx },
                                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                                            border = ClickableSurfaceDefaults.border(
                                                border = Border(
                                                    BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) draftAccent else colors.borderSubtle),
                                                    shape = CircleShape
                                                ),
                                                focusedBorder = Border(BorderStroke(3.dp, colors.accent), shape = CircleShape)
                                            ),
                                            colors = ClickableSurfaceDefaults.colors(
                                                containerColor = colors.surface800,
                                                focusedContainerColor = colors.surface800
                                            ),
                                            shape = ClickableSurfaceDefaults.shape(CircleShape)
                                        ) {
                                            ProfileAvatarView(
                                                avatarId = avId,
                                                size = 48.dp,
                                                modifier = Modifier.padding(4.dp)
                                            )
                                        }
                                    }
                                }

                                // 3. 4-Way Profile Type
                                Text("3. Kiểu hồ sơ & Chế độ hiển thị", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    ProfileMode.entries.forEach { pm ->
                                        TvFocusButton(
                                            label = pm.label,
                                            selected = selectedMode == pm,
                                            onClick = {
                                                selectedMode = pm
                                                if (pm == ProfileMode.KIDS && dailyQuotaMinutes == 0) {
                                                    dailyQuotaMinutes = 60
                                                    bedtimeEnabled = true
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // 4. Independent Per-Profile PIN + Startup Mode
                                Text("4. Mã PIN riêng & Khởi động", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    TvFocusButton(
                                        label = if (pinInput.length == 4) "Đổi PIN ($pinInput)" else "Đặt PIN riêng",
                                        selected = pinInput.length == 4,
                                        onClick = { showSetPinModal = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (pinInput.length == 4) {
                                        TvFocusButton(
                                            label = "Gỡ PIN",
                                            onClick = { pinInput = "" }
                                        )
                                    }
                                    TvFocusButton(
                                        label = if (startupMode == "last_channel") "Mở: Kênh gần nhất" else "Mở: Trang chủ",
                                        onClick = {
                                            startupMode = if (startupMode == "home") "last_channel" else "home"
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // 5. Dual Kids Limits (Daily Quota + Bedtime Curfew)
                                if (selectedMode == ProfileMode.KIDS) {
                                    Text("5. Giới hạn Trẻ em (Phút/ngày + Giờ đi ngủ)", color = colors.success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        listOf(30 to "30p", 60 to "60p", 90 to "90p", 120 to "120p", 0 to "Không GH").forEach { (mins, lbl) ->
                                            TvFocusButton(
                                                label = lbl,
                                                selected = dailyQuotaMinutes == mins,
                                                onClick = { dailyQuotaMinutes = mins },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        TvFocusButton(
                                            label = if (bedtimeEnabled) "Giờ ngủ: BẬT" else "Giờ ngủ: TẮT",
                                            selected = bedtimeEnabled,
                                            onClick = { bedtimeEnabled = !bedtimeEnabled },
                                            modifier = Modifier.weight(1.2f)
                                        )
                                        listOf("20:30", "21:00", "21:30", "22:00").forEach { hhmm ->
                                            TvFocusButton(
                                                label = hhmm,
                                                selected = bedtimeEnabled && bedtimeStartHHmm == hhmm,
                                                onClick = {
                                                    bedtimeEnabled = true
                                                    bedtimeStartHHmm = hhmm
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    TvFocusButton(
                                        label = "Lưu hồ sơ",
                                        selected = true,
                                        onClick = {
                                            viewModel.upsertProfile(
                                                id = initial?.id,
                                                name = nameInput,
                                                avatarId = availableProfileAvatars[avatarIdx].first,
                                                isKids = selectedMode == ProfileMode.KIDS,
                                                pin = pinInput,
                                                mode = selectedMode,
                                                startupMode = startupMode,
                                                dailyQuotaMinutes = dailyQuotaMinutes,
                                                bedtimeEnabled = bedtimeEnabled,
                                                bedtimeStartHHmm = bedtimeStartHHmm
                                            )
                                            editTarget = null
                                            isCreatingNew = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (initial != null && settings.profiles.size > 1) {
                                        TvFocusButton(
                                            label = "Xóa",
                                            onClick = {
                                                viewModel.deleteProfile(initial.id)
                                                editTarget = null
                                                isCreatingNew = false
                                            },
                                            modifier = Modifier.weight(0.55f)
                                        )
                                    }
                                    TvFocusButton(
                                        label = "Hủy",
                                        onClick = {
                                            editTarget = null
                                            isCreatingNew = false
                                        },
                                        modifier = Modifier.weight(0.55f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (showVirtualKeyboard) {
                    TvVirtualKeyboardModal(
                        initialText = nameInput,
                        onConfirm = { typed ->
                            if (typed.isNotBlank()) nameInput = typed
                            showVirtualKeyboard = false
                        },
                        onDismiss = { showVirtualKeyboard = false }
                    )
                }

                if (showSetPinModal) {
                    TvPinModal(
                        channelName = nameInput,
                        titleOverride = "Đặt PIN riêng cho $nameInput",
                        subtitleOverride = "Nhập 4 chữ số bằng D-Pad rồi bấm OK",
                        onSubmitPin = { entered ->
                            if (entered.length == 4) {
                                pinInput = entered
                                showSetPinModal = false
                                true
                            } else {
                                false
                            }
                        },
                        onDismiss = { showSetPinModal = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvProfileModeBadge(mode: ProfileMode) {
    val colors = LocalQuanglnColors.current
    val tint = tvModeAccentColor(mode, colors.accent)
    M3Surface(
        color = tint.copy(alpha = 0.18f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = mode.label,
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

private fun tvModeAccentColor(mode: ProfileMode, defaultAccent: Color): Color = when (mode) {
    ProfileMode.STANDARD -> defaultAccent
    ProfileMode.SENIOR -> Color(0xFFF59E0B)
    ProfileMode.KIDS -> Color(0xFF10B981)
    ProfileMode.GUEST -> Color(0xFF94A3B8)
}
