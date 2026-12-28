package com.quangln.tv.ui.mobile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.R
import com.quangln.tv.core.data.ProfileMode
import com.quangln.tv.core.data.UserProfile
import com.quangln.tv.core.data.UserSettings
import com.quangln.tv.core.network.CloudIdentifierKind
import com.quangln.tv.core.network.CloudIdentifierUtils
import com.quangln.tv.core.network.CloudSyncStateConfig
import com.quangln.tv.core.network.CloudSyncUiState
import com.quangln.tv.core.network.PendingGoogleAuthState
import com.quangln.tv.core.network.SecureDnsMode
import com.quangln.tv.ui.shared.ProfileAvatarView
import com.quangln.tv.ui.shared.QuanglnViewModel
import com.quangln.tv.ui.theme.LocalQuanglnColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun MobileSecureDnsCard(
    currentMode: SecureDnsMode,
    onSelectMode: (SecureDnsMode) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "DNS Bảo mật (DoH 100% miễn phí)",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = currentMode.description,
                color = colors.textSecondary,
                fontSize = 11.5.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecureDnsMode.entries.forEach { mode ->
                    val selected = mode == currentMode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        color = if (selected) colors.accent else colors.surface800,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (selected) colors.accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MobileCloudSyncCard(
    viewModel: QuanglnViewModel,
    settings: UserSettings
) {
    val colors = LocalQuanglnColors.current
    val config = settings.cloudSyncConfig
    val ui by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()
    var showQrScanner by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var pendingUnlockTarget by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(config.serverUrl) {
        if (!config.isLoggedIn) {
            viewModel.refreshCloudProviders(config.serverUrl)
        }
    }

    if (showQrScanner) {
        MobileQrScannerOverlay(
            accent = colors.accent,
            onQrScanned = { scanned ->
                showQrScanner = false
                viewModel.approveTvPairingInput(scanned)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    ui.pendingGoogleAuth?.let { pending ->
        MobileGoogleE2eeSetupDialog(
            pending = pending,
            syncing = ui.syncing,
            errorMessage = ui.errorMessage,
            onConfirmPin = { viewModel.completePendingGoogleWithPin(it) },
            onConfirmQuick = { viewModel.completePendingGoogleQuickSync() },
            onDismiss = { viewModel.dismissPendingGoogleAuth() }
        )
    }

    if (showChangePinDialog) {
        MobileChangeGooglePinDialog(
            syncing = ui.syncing,
            onConfirm = { pin ->
                showChangePinDialog = false
                viewModel.changeCloudGooglePin(pin)
            },
            onDismiss = { showChangePinDialog = false }
        )
    }

    pendingUnlockTarget?.let { targetId ->
        MobileParentPinUnlockDialog(
            onConfirm = { pin ->
                if (viewModel.setDeviceLockedProfile(targetId, enteredPin = pin)) {
                    pendingUnlockTarget = null
                }
            },
            onDismiss = { pendingUnlockTarget = null }
        )
    }

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = if (config.isLoggedIn) 0.55f else 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MobileCloudCardHeader(isLoggedIn = config.isLoggedIn)

            if (config.isLoggedIn) {
                MobileCloudConnectedPanel(
                    config = config,
                    settings = settings,
                    ui = ui,
                    onToggleAutoSync = { viewModel.setCloudAutoSync(it) },
                    onSyncNow = { viewModel.cloudSyncNow() },
                    onLogout = { viewModel.cloudLogout() },
                    onOpenChangePin = { showChangePinDialog = true },
                    onOpenProfileManager = { viewModel.reopenProfilePicker() },
                    onSelectLockedProfile = { targetId ->
                        val curLocked = settings.lockedProfileId.takeIf { it.isNotBlank() }
                            ?.let { lid -> settings.profiles.firstOrNull { it.id == lid } }
                        if (curLocked?.resolvedMode == ProfileMode.KIDS && targetId != curLocked.id) {
                            pendingUnlockTarget = targetId
                        } else {
                            viewModel.setDeviceLockedProfile(targetId)
                        }
                    },
                    onScanTvQr = { showQrScanner = true },
                    onApproveTvCode = { viewModel.approveTvPairingInput(it) }
                )
            } else {
                MobileCloudAuthForm(
                    viewModel = viewModel,
                    config = config,
                    ui = ui
                )
            }

            ui.statusMessage?.let { msg ->
                Text(msg, color = Color(0xFF4ADE80), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
            ui.errorMessage?.let { err ->
                Text(err, color = Color(0xFFF87171), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MobileCloudCardHeader(isLoggedIn: Boolean) {
    val colors = LocalQuanglnColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = if (isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
            contentDescription = null,
            tint = if (isLoggedIn) Color(0xFF22C55E) else colors.accent,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Đồng bộ Đám mây E2EE (Miễn phí)",
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Google • Email • SĐT (+84) • Mã hóa đầu-cuối AES-256-GCM",
                color = colors.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun MobileCloudAuthForm(
    viewModel: QuanglnViewModel,
    config: CloudSyncStateConfig,
    ui: CloudSyncUiState
) {
    val colors = LocalQuanglnColors.current
    val context = LocalContext.current
    var identifierInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var isRegisterMode by remember { mutableStateOf(false) }

    val (idKind, normalizedId) = remember(identifierInput) {
        CloudIdentifierUtils.normalizeIdentifier(identifierInput)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary
    )

    // Option 2: Google 1-tap button
    Surface(
        onClick = {
            val url = viewModel.buildGoogleAuthLaunchUrl(config.serverUrl)
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                viewModel.showToast("Không mở được trình duyệt để đăng nhập Google")
            }
        },
        enabled = !ui.syncing,
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_google_g),
                contentDescription = "Google",
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Tiếp tục với Google",
                color = Color(0xFF0F172A),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(6.dp))
            Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = if (ui.googleAvailable) "1 chạm" else "Cần cấu hình",
                    color = Color(0xFF0369A1),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }

    // Divider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.borderSubtle)
        Text("hoặc dùng Email / SĐT", color = colors.textSecondary, fontSize = 11.sp)
        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.borderSubtle)
    }

    // Mode toggle pills
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { isRegisterMode = false },
            color = if (!isRegisterMode) colors.accent else colors.surface800,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "Đăng nhập",
                color = if (!isRegisterMode) colors.onAccent else colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Surface(
            onClick = { isRegisterMode = true },
            color = if (isRegisterMode) colors.accent else colors.surface800,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "Tạo tài khoản",
                color = if (isRegisterMode) colors.onAccent else colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }

    // Unified Email / Phone input
    OutlinedTextField(
        value = identifierInput,
        onValueChange = { identifierInput = it },
        label = { Text("Email hoặc Số điện thoại") },
        placeholder = { Text("VD: 0912345678 hoặc ten@gmail.com", fontSize = 12.sp) },
        trailingIcon = {
            if (idKind != CloudIdentifierKind.UNKNOWN) {
                Surface(
                    color = if (idKind == CloudIdentifierKind.PHONE) colors.accent.copy(alpha = 0.2f) else Color(0xFF312E81),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = if (idKind == CloudIdentifierKind.PHONE) "VN +84" else "Email",
                        color = if (idKind == CloudIdentifierKind.PHONE) colors.accent else Color(0xFFC7D2FE),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth()
    )

    if (idKind == CloudIdentifierKind.PHONE && normalizedId.isNotBlank()) {
        Text(
            text = "✓ Định danh chuẩn: ${CloudIdentifierUtils.formatDisplayIdentifier(normalizedId)} (miễn phí 0đ SMS)",
            color = Color(0xFF4ADE80),
            fontSize = 11.sp
        )
    }

    OutlinedTextField(
        value = passInput,
        onValueChange = { passInput = it },
        label = { Text("Mật khẩu (tạo khóa mã hóa E2EE)") },
        singleLine = true,
        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showPass = !showPass }) {
                Icon(
                    imageVector = if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (showPass) "Ẩn mật khẩu" else "Hiện mật khẩu",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = {
            if (isRegisterMode) {
                viewModel.cloudRegister(identifierInput, passInput, config.serverUrl)
            } else {
                viewModel.cloudLogin(identifierInput, passInput, config.serverUrl)
            }
        },
        enabled = !ui.syncing && idKind != CloudIdentifierKind.UNKNOWN && passInput.length >= 6,
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (ui.syncing) {
            CircularProgressIndicator(color = colors.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = if (isRegisterMode) "Đăng ký & Đồng bộ miễn phí" else "Đăng nhập & Đồng bộ",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.5.sp
        )
    }
}

@Composable
private fun MobileCloudConnectedPanel(
    config: CloudSyncStateConfig,
    settings: UserSettings,
    ui: CloudSyncUiState,
    onToggleAutoSync: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit,
    onOpenChangePin: () -> Unit,
    onOpenProfileManager: () -> Unit,
    onSelectLockedProfile: (String) -> Unit,
    onScanTvQr: () -> Unit,
    onApproveTvCode: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    var tvCodeInput by remember { mutableStateOf("") }
    val lastSyncStr = remember(config.lastSyncedAtMs) {
        if (config.lastSyncedAtMs > 0L) {
            SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(config.lastSyncedAtMs))
        } else {
            "Chưa đồng bộ"
        }
    }
    val providerLabel = remember(config.authProvider, config.email) {
        CloudIdentifierUtils.providerBadgeLabel(config.authProvider, config.email)
    }
    val displayId = remember(config.email) {
        CloudIdentifierUtils.formatDisplayIdentifier(config.email)
    }
    val e2eeLabel = remember(config.e2eeMode) {
        CloudIdentifierUtils.e2eeModeLabel(config.e2eeMode)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary
    )

    // Account Status Box
    Surface(
        color = Color(0xFF052E16),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = if (providerLabel == "Google") Color.White else colors.accent,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    if (providerLabel == "Google") {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_google_g),
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = providerLabel,
                                color = Color(0xFF020617),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Text(
                            text = providerLabel,
                            color = Color(0xFF020617),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = displayId,
                    color = Color(0xFFDCFCE7),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "AES-256-GCM ($e2eeLabel) • v${config.revision} • $lastSyncStr",
                color = Color(0xFF86EFAC),
                fontSize = 11.sp
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Tự động đồng bộ nền", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = config.autoSync,
            onCheckedChange = onToggleAutoSync,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onSyncNow,
            enabled = !ui.syncing,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            modifier = Modifier.weight(1f)
        ) {
            if (ui.syncing) {
                CircularProgressIndicator(color = colors.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            } else {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(5.dp))
            Text("Đồng bộ ngay", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onLogout,
            border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.6f))
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Đăng xuất", color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (config.authProvider.equals("google", ignoreCase = true)) {
        Surface(
            color = colors.surface800,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (config.e2eeMode == "pin") "Mã PIN đồng bộ 6 số đang bật" else "Đang dùng đồng bộ nhanh 1 chạm",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
                TextButton(onClick = onOpenChangePin) {
                    Text(
                        text = if (config.e2eeMode == "pin") "Đổi PIN" else "Bật PIN E2EE",
                        color = colors.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    MobileFamilyMembersSummaryBox(
        profiles = settings.profiles,
        lockedProfileId = settings.lockedProfileId,
        onOpenProfileManager = onOpenProfileManager,
        onSelectLockedProfile = onSelectLockedProfile
    )

    // TV QR Pairing sub-card
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Đăng nhập nhanh cho Android TV",
                color = colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = onScanTvQr,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color(0xFF020617)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Quét QR trên màn hình TV", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tvCodeInput,
                    onValueChange = { tvCodeInput = it.uppercase(Locale.US).filter(Char::isLetterOrDigit).take(6) },
                    label = { Text("Hoặc nhập mã TV 6 ký tự", fontSize = 11.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onApproveTvCode(tvCodeInput)
                        tvCodeInput = ""
                    },
                    enabled = tvCodeInput.length == 6 && !ui.syncing
                ) {
                    Text("Xác nhận", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MobileFamilyMembersSummaryBox(
    profiles: List<UserProfile>,
    lockedProfileId: String,
    onOpenProfileManager: () -> Unit,
    onSelectLockedProfile: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    Surface(
        color = colors.surface800,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Thành viên gia đình (${profiles.size} hồ sơ)",
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenProfileManager) {
                    Text("Quản lý / Thêm", color = colors.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                profiles.forEach { p ->
                    val isLockedHere = lockedProfileId == p.id
                    Surface(
                        color = colors.surface900,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isLockedHere) colors.accent else colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProfileAvatarView(
                                avatarId = p.avatarId,
                                size = 28.dp,
                                isKids = p.resolvedMode == ProfileMode.KIDS
                            )
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = p.name,
                                        color = colors.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (p.pin.isNotBlank() || isLockedHere) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (isLockedHere) colors.accent else colors.textSecondary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = p.resolvedMode.label,
                                    color = colors.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Khóa thiết bị này vào 1 hồ sơ cố định:",
                color = colors.textSecondary,
                fontSize = 11.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val noLock = lockedProfileId.isBlank()
                Surface(
                    onClick = { onSelectLockedProfile("") },
                    color = if (noLock) colors.accent else colors.surface900,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, if (noLock) colors.accent else colors.borderSubtle)
                ) {
                    Text(
                        text = "Không khóa",
                        color = if (noLock) colors.onAccent else colors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                profiles.forEach { p ->
                    val active = lockedProfileId == p.id
                    Surface(
                        onClick = { onSelectLockedProfile(p.id) },
                        color = if (active) colors.accent else colors.surface900,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (active) colors.accent else colors.borderSubtle)
                    ) {
                        Text(
                            text = p.name,
                            color = if (active) colors.onAccent else colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileGoogleE2eeSetupDialog(
    pending: PendingGoogleAuthState,
    syncing: Boolean,
    errorMessage: String?,
    onConfirmPin: (String) -> Unit,
    onConfirmQuick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var usePin by remember(pending.requiresExistingPin) { mutableStateOf(true) }
    var pinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (pending.requiresExistingPin) "Nhập Mã PIN đồng bộ 6 số" else "Chọn mức bảo mật Đồng bộ E2EE",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = listOf(pending.displayName, pending.email).filter { it.isNotBlank() }.joinToString(" • "),
                    color = colors.accent,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!pending.requiresExistingPin) {
                    Surface(
                        onClick = { usePin = true },
                        color = if (usePin) colors.accent.copy(alpha = 0.14f) else colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (usePin) colors.accent else colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Mã PIN đồng bộ 6 số (Khuyên dùng)", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("Mã hóa đầu-cuối tuyệt đối. Trên TV vẫn chỉ cần quét QR.", color = colors.textSecondary, fontSize = 11.sp)
                        }
                    }
                    Surface(
                        onClick = { usePin = false },
                        color = if (!usePin) colors.accent.copy(alpha = 0.14f) else colors.surface800,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (!usePin) colors.accent else colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Đồng bộ nhanh 1 chạm (Không dùng PIN)", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("Khóa gắn theo phiên Google, máy mới đăng nhập là đồng bộ ngay.", color = colors.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
                if (usePin || pending.requiresExistingPin) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                        label = { Text("Mã PIN 6 chữ số") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                errorMessage?.let {
                    Text(it, color = Color(0xFFF87171), fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (usePin || pending.requiresExistingPin) onConfirmPin(pinInput) else onConfirmQuick()
                },
                enabled = !syncing && (!(usePin || pending.requiresExistingPin) || pinInput.length == 6),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Hoàn tất", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun MobileChangeGooglePinDialog(
    syncing: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var pinInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = { Text("Đặt / Đổi Mã PIN E2EE 6 số", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Dữ liệu đám mây sẽ được mã hóa lại bằng mã PIN mới. Các thiết bị TV đã ghép QR vẫn hoạt động bình thường.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                    label = { Text("Mã PIN 6 chữ số mới") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pinInput) },
                enabled = !syncing && pinInput.length == 6,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) { Text("Lưu PIN mới") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = colors.textSecondary) }
        }
    )
}

@Composable
private fun MobileParentPinUnlockDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalQuanglnColors.current
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface900,
        title = { Text("Xác nhận PIN Phụ huynh", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Thiết bị đang khóa vào hồ sơ Trẻ em. Nhập mã PIN phụ huynh để mở khóa hoặc chuyển hồ sơ.", color = colors.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                    label = { Text("PIN phụ huynh (4 số)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin) },
                enabled = pin.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) { Text("Xác nhận") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = colors.textSecondary) }
        }
    )
}
