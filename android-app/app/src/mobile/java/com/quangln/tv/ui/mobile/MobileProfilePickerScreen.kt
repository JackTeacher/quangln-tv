package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.R
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.shared.availableProfileAvatars
import com.quangln.tv.ui.theme.LocalQuanglnColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileProfilePickerScreen(viewModel: QuanglnViewModel) {
    val colors = LocalQuanglnColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    var isEditMode by remember { mutableStateOf(false) }
    var pinPromptProfile by remember { mutableStateOf<UserProfile?>(null) }
    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    val profileCols = if (LocalConfiguration.current.screenWidthDp >= 600) 4 else 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background950)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: Official QUANGLN TV logo + "Chỉnh sửa thông tin"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.quangln_brand_logo),
                        contentDescription = "QUANGLN TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Text(
                        text = "QUANGLN TV",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Text(
                    text = if (isEditMode) "Hoàn tất" else "Chỉnh sửa thông tin",
                    color = if (isEditMode) colors.accent else colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { isEditMode = !isEditMode }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isEditMode) "Chọn hồ sơ để chỉnh sửa" else "Chọn người dùng để bắt đầu",
                            color = colors.textPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                val profileRows = settings.profiles.chunked(profileCols)
                items(profileRows.size) { rowIdx ->
                    val rowProfiles = profileRows[rowIdx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowProfiles.forEach { profile ->
                            ProfileCircleCard(
                                profile = profile,
                                isActive = profile.id == settings.activeProfileId,
                                isEditMode = isEditMode,
                                accent = colors.accent,
                                textPrimary = colors.textPrimary,
                                textSecondary = colors.textSecondary,
                                inactiveBorder = colors.borderSubtle,
                                onClick = {
                                    if (isEditMode) {
                                        editingProfile = profile
                                        isCreatingNew = false
                                    } else if (viewModel.requiresPinToSwitchTo(profile)) {
                                        pinPromptProfile = profile
                                    } else {
                                        viewModel.selectProfile(profile)
                                    }
                                }
                            )
                        }
                    }
                }

                if ((isEditMode || settings.profiles.size < 8)) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    editingProfile = null
                                    isCreatingNew = true
                                }
                                .padding(8.dp)
                        ) {
                            Surface(
                                color = colors.surface900,
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, colors.borderSubtle),
                                modifier = Modifier.size(92.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Thêm hồ sơ",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Thêm hồ sơ",
                                color = colors.textSecondary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (!toastMsg.isNullOrBlank()) {
            Surface(
                color = colors.surface900,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.accent),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = toastMsg.orEmpty(),
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }

    // PIN Prompt for Locked / Exit-Kids Profile
    pinPromptProfile?.let { target ->
        var pinInput by remember(target.id) { mutableStateOf("") }
        val exitingKids = activeProfile.resolvedMode == ProfileMode.KIDS &&
            target.id != activeProfile.id &&
            target.pin.isBlank()
        AlertDialog(
            onDismissRequest = { pinPromptProfile = null },
            containerColor = colors.surface900,
            title = {
                Text(
                    text = if (exitingKids) "Thoát chế độ Trẻ em" else "Mở khóa hồ sơ ${target.name}",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (exitingKids) {
                            "Nhập mã PIN phụ huynh để chuyển sang ${target.name}"
                        } else {
                            "Nhập mã PIN riêng 4 chữ số của hồ sơ ${target.name}"
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        label = { Text("Mã PIN") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.selectProfile(target, pinInput)) {
                            pinPromptProfile = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text("Vào xem", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptProfile = null }) {
                    Text("Hủy", color = colors.textSecondary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // Profile Create / Edit Bottom Sheet
    if (isCreatingNew || editingProfile != null) {
        val initial = editingProfile
        var nameInput by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.name ?: "") }
        var avatarInput by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.avatarId ?: "shiba") }
        var selectedMode by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.resolvedMode ?: ProfileMode.STANDARD) }
        var pinInput by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.pin ?: "") }
        var startupMode by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.startupMode ?: "home") }
        var dailyQuotaMinutes by remember(initial?.id, isCreatingNew) { mutableIntStateOf(initial?.dailyQuotaMinutes ?: 60) }
        var bedtimeEnabled by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.bedtimeEnabled ?: false) }
        var bedtimeStartHHmm by remember(initial?.id, isCreatingNew) { mutableStateOf(initial?.bedtimeStartHHmm ?: "21:30") }

        ModalBottomSheet(
            onDismissRequest = {
                editingProfile = null
                isCreatingNew = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface900
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial != null) "Chỉnh sửa hồ sơ" else "Thêm hồ sơ người dùng",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )

                Text("Chọn ảnh đại diện", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(availableProfileAvatars, key = { it.first }) { (id, label) ->
                        val sel = id == avatarInput
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { avatarInput = id }
                                .padding(4.dp)
                        ) {
                            ProfileAvatarView(
                                avatarId = id,
                                size = 56.dp,
                                borderColor = if (sel) colors.accent else Color.Transparent,
                                borderWidth = if (sel) 2.5.dp else 0.dp
                            )
                            Text(
                                text = label,
                                color = if (sel) colors.accent else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Tên người dùng") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.accent,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("Mã PIN riêng 4 số (để trống nếu không khóa)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.accent,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Kiểu hồ sơ", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfileMode.entries.forEach { pm ->
                        val sel = selectedMode == pm
                        Surface(
                            onClick = {
                                selectedMode = pm
                                if (pm == ProfileMode.KIDS && dailyQuotaMinutes == 0) {
                                    dailyQuotaMinutes = 60
                                    bedtimeEnabled = true
                                }
                            },
                            color = if (sel) colors.accent else colors.surface800,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = pm.label,
                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                Text(selectedMode.description, color = colors.textSecondary, fontSize = 11.5.sp)

                Surface(
                    onClick = {
                        startupMode = if (startupMode == "home") "last_channel" else "home"
                    },
                    color = colors.surface800,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Khi mở hồ sơ này", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = if (startupMode == "last_channel") "Phát thẳng kênh đang xem gần nhất" else "Mở Trang chủ",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = if (startupMode == "last_channel") "Kênh gần nhất" else "Trang chủ",
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                if (selectedMode == ProfileMode.KIDS) {
                    Surface(color = colors.surface800, shape = RoundedCornerShape(12.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("1) Giới hạn phút xem/ngày", color = colors.success, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(30 to "30p", 60 to "60p", 90 to "90p", 120 to "120p", 0 to "∞").forEach { (mins, lbl) ->
                                    val sel = dailyQuotaMinutes == mins
                                    Surface(
                                        onClick = { dailyQuotaMinutes = mins },
                                        color = if (sel) colors.success else colors.surface900,
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                            Text(
                                                text = lbl,
                                                color = if (sel) Color.White else colors.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("2) Khóa theo giờ đi ngủ (→ 06:00)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                    Text("Tạm khóa xem TV vào ban đêm", color = colors.textSecondary, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = bedtimeEnabled,
                                    onCheckedChange = { bedtimeEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
                                )
                            }

                            if (bedtimeEnabled) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("20:30", "21:00", "21:30", "22:00").forEach { hhmm ->
                                        val sel = bedtimeStartHHmm == hhmm
                                        Surface(
                                            onClick = { bedtimeStartHHmm = hhmm },
                                            color = if (sel) colors.accent else colors.surface900,
                                            shape = RoundedCornerShape(9.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                                Text(
                                                    text = hhmm,
                                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (initial != null && settings.profiles.size > 1) {
                        OutlinedButton(
                            onClick = {
                                viewModel.deleteProfile(initial.id)
                                editingProfile = null
                                isCreatingNew = false
                            },
                            border = BorderStroke(1.dp, colors.danger)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = colors.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Xóa", color = colors.danger, maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.upsertProfile(
                                id = initial?.id,
                                name = nameInput,
                                avatarId = avatarInput,
                                isKids = selectedMode == ProfileMode.KIDS,
                                pin = pinInput,
                                mode = selectedMode,
                                startupMode = startupMode,
                                dailyQuotaMinutes = dailyQuotaMinutes,
                                bedtimeEnabled = bedtimeEnabled,
                                bedtimeStartHHmm = bedtimeStartHHmm
                            )
                            editingProfile = null
                            isCreatingNew = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Lưu hồ sơ", fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun ProfileCircleCard(
    profile: UserProfile,
    isActive: Boolean,
    isEditMode: Boolean,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    inactiveBorder: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        ProfileAvatarView(
            avatarId = profile.avatarId,
            size = 104.dp,
            isKids = profile.resolvedMode == ProfileMode.KIDS,
            isEditing = isEditMode,
            borderColor = if (isActive) accent else inactiveBorder,
            borderWidth = if (isActive) 2.5.dp else 1.dp
        )

        Text(
            text = profile.name,
            color = textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        val modeColor = when (profile.resolvedMode) {
            ProfileMode.STANDARD -> accent
            ProfileMode.SENIOR -> Color(0xFFF59E0B)
            ProfileMode.KIDS -> Color(0xFF10B981)
            ProfileMode.GUEST -> Color(0xFF94A3B8)
        }
        Surface(
            color = modeColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = profile.resolvedMode.label,
                color = modeColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        if (profile.resolvedMode == ProfileMode.KIDS && profile.dailyQuotaMinutes > 0) {
            Text(
                text = "${profile.watchedMinutesToday}/${profile.dailyQuotaMinutes}p",
                color = textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false
            )
        }

        if (profile.pin.isNotBlank()) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Có mã PIN",
                tint = textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
