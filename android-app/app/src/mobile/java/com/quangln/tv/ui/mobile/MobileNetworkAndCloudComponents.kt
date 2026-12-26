package com.quangln.tv.ui.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quangln.tv.core.network.CloudSyncStateConfig
import com.quangln.tv.core.network.SecureDnsMode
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
    config: CloudSyncStateConfig
) {
    val colors = LocalQuanglnColors.current
    val ui by viewModel.cloudSyncUiState.collectAsStateWithLifecycle()

    var emailInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    var tvCodeInput by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderSubtle,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary
    )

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

    Surface(
        color = colors.surface900,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = if (config.isLoggedIn) 0.55f else 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (config.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                    contentDescription = null,
                    tint = if (config.isLoggedIn) Color(0xFF22C55E) else colors.accent,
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
                        text = "Cloudflare Workers + D1 • Mã hóa đầu-cuối AES-256-GCM",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            if (config.isLoggedIn) {
                val lastSyncStr = remember(config.lastSyncedAtMs) {
                    if (config.lastSyncedAtMs > 0L) {
                        SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(config.lastSyncedAtMs))
                    } else {
                        "Chưa đồng bộ"
                    }
                }
                Surface(
                    color = Color(0xFF052E16),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = config.email,
                            color = Color(0xFFDCFCE7),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Phiên bản v${config.revision} • Lần cuối: $lastSyncStr",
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
                    Text("Tự đồng bộ khi mở app", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = config.autoSync,
                        onCheckedChange = { viewModel.setCloudAutoSync(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.cloudSyncNow() },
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
                        onClick = { viewModel.cloudLogout() },
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Đăng xuất", color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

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
                            onClick = { showQrScanner = true },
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
                                onValueChange = { tvCodeInput = it.uppercase(Locale.US).take(6) },
                                label = { Text("Hoặc nhập mã TV 6 ký tự", fontSize = 11.sp) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    viewModel.approveTvPairingInput(tvCodeInput)
                                    tvCodeInput = ""
                                },
                                enabled = tvCodeInput.length == 6 && !ui.syncing
                            ) {
                                Text("Xác nhận", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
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
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("Mật khẩu (tạo khóa mã hóa E2EE)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (isRegisterMode) {
                            viewModel.cloudRegister(emailInput, passInput, config.serverUrl)
                        } else {
                            viewModel.cloudLogin(emailInput, passInput, config.serverUrl)
                        }
                    },
                    enabled = !ui.syncing && emailInput.isNotBlank() && passInput.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (ui.syncing) {
                        CircularProgressIndicator(color = colors.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isRegisterMode) "Đăng ký & Đồng bộ miễn phí" else "Đăng nhập & Kéo dữ liệu",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                }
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
