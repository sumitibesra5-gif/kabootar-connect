package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AppSettingsState
import com.example.ui.viewmodel.KabootarUiState
import com.example.vpn.VpnTunnelStatus

@Composable
fun ProfileScreen(
    uiState: KabootarUiState,
    settings: AppSettingsState,
    vpnStatus: VpnTunnelStatus,
    onPickAvatarUri: (Uri) -> Unit,
    onUpdateProfile: (bio: String, activity: String, visibility: String, showOnline: Boolean) -> Unit,
    onUpdateNetwork: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onUpdateNotifications: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onUpdateAppearance: (Boolean, String) -> Unit,
    onUpdateServerUrl: (String) -> Unit,
    onChangePassword: (String, String) -> Unit,
    onDeleteAccount: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val user = uiState.currentUser ?: return
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickAvatarUri(uri)
    }

    var activeDialog by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            .clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!user.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = "Profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Filled.Person, contentDescription = "Pick avatar", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.username, style = MaterialTheme.typography.titleLarge)
                        Text("ID: ${user.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Joined: ${user.createdAt.take(10)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (user.role == "admin") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("${settings.serverUrl}/admin"))
                        context.startActivity(intent)
                    },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text("Administrator Dashboard", style = MaterialTheme.typography.titleMedium)
                            Text("Manage @mili AI behaviour, OpenRouter API, users, and bans", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        item {
            SettingsTile(Icons.Filled.ManageAccounts, "Account & Profile Settings", "Bio, activity, password, and server endpoint") {
                activeDialog = "account"
            }
        }
        item {
            SettingsTile(Icons.Filled.Lan, "Network Settings & Diagnostics", "VPN auto-connect, relay preference, and latency") {
                activeDialog = "network"
            }
        }
        item {
            SettingsTile(Icons.Filled.Notifications, "Notification Preferences", "Friend requests, invites, chat, and VPN alerts") {
                activeDialog = "notifications"
            }
        }
        item {
            SettingsTile(Icons.Filled.Security, "Privacy & Security", "Profile visibility, online status, and account deletion") {
                activeDialog = "privacy"
            }
        }
        item {
            SettingsTile(Icons.Filled.Palette, "Appearance", "Dark/Light theme and electric-blue/purple accents") {
                activeDialog = "appearance"
            }
        }
        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("logout_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Log Out")
            }
        }
    }

    when (activeDialog) {
        "account" -> {
            var bio by remember { mutableStateOf(user.bio) }
            var activity by remember { mutableStateOf(user.currentActivity) }
            var serverUrl by remember { mutableStateOf(settings.serverUrl) }
            var curPass by remember { mutableStateOf("") }
            var newPass by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Account Settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") })
                        OutlinedTextField(value = activity, onValueChange = { activity = it }, label = { Text("Current Activity") })
                        OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Backend Server URL") })
                        HorizontalDivider()
                        OutlinedTextField(value = curPass, onValueChange = { curPass = it }, label = { Text("Current Password") })
                        OutlinedTextField(value = newPass, onValueChange = { newPass = it }, label = { Text("New Password (8+ chars)") })
                        if (curPass.isNotBlank() && newPass.length >= 8) {
                            TextButton(onClick = { onChangePassword(curPass, newPass); curPass = ""; newPass = "" }) {
                                Text("Update Password")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onUpdateProfile(bio, activity, user.privacyProfileVisibility, user.privacyOnlineStatus)
                        if (serverUrl != settings.serverUrl) onUpdateServerUrl(serverUrl)
                        activeDialog = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Close") } },
            )
        }

        "network" -> {
            var autoConn by remember { mutableStateOf(settings.vpnAutoConnect) }
            var autoReconn by remember { mutableStateOf(settings.vpnAutoReconnect) }
            var preferRelay by remember { mutableStateOf(settings.preferRelay) }
            var showLat by remember { mutableStateOf(settings.showLatency) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Network Settings & Diagnostics") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SwitchRow("VPN Auto-Connect on Join", autoConn) { autoConn = it }
                        SwitchRow("Auto-Reconnect on Drop", autoReconn) { autoReconn = it }
                        SwitchRow("Force UDP Relay Mode", preferRelay) { preferRelay = it }
                        SwitchRow("Display Latency Badges", showLat) { showLat = it }
                        HorizontalDivider()
                        Text("Diagnostics: ${if (vpnStatus.isConnected) "Connected (${vpnStatus.virtualIp})" else "Idle"}", style = MaterialTheme.typography.labelSmall)
                        Text("Server Latency: ${uiState.serverLatencyMs ?: "--"} ms", style = MaterialTheme.typography.labelSmall)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onUpdateNetwork(autoConn, autoReconn, preferRelay, showLat)
                        activeDialog = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
            )
        }

        "notifications" -> {
            var nFriends by remember { mutableStateOf(settings.notifyFriendRequests) }
            var nInvites by remember { mutableStateOf(settings.notifyRoomInvites) }
            var nChat by remember { mutableStateOf(settings.notifyChat) }
            var nVpn by remember { mutableStateOf(settings.notifyVpnStatus) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Notifications") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SwitchRow("Friend Requests", nFriends) { nFriends = it }
                        SwitchRow("Room Invitations", nInvites) { nInvites = it }
                        SwitchRow("Chat & @mili AI", nChat) { nChat = it }
                        SwitchRow("VPN Connection Status", nVpn) { nVpn = it }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onUpdateNotifications(nFriends, nInvites, nChat, nVpn)
                        activeDialog = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
            )
        }

        "privacy" -> {
            var visibility by remember { mutableStateOf(user.privacyProfileVisibility) }
            var showOnline by remember { mutableStateOf(user.privacyOnlineStatus) }
            var confirmDelete by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Privacy & Account Security") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Profile Visibility", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("public", "friends", "private").forEach { v ->
                                FilterChip(selected = visibility == v, onClick = { visibility = v }, label = { Text(v.replaceFirstChar(Char::uppercase)) })
                            }
                        }
                        SwitchRow("Show Online Status", showOnline) { showOnline = it }
                        HorizontalDivider()
                        if (!confirmDelete) {
                            TextButton(onClick = { confirmDelete = true }) {
                                Text("Delete Account", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Button(
                                onClick = { activeDialog = null; onDeleteAccount() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            ) { Text("Confirm Permanent Deletion") }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onUpdateProfile(user.bio, user.currentActivity, visibility, showOnline)
                        activeDialog = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
            )
        }

        "appearance" -> {
            var dark by remember { mutableStateOf(settings.darkTheme) }
            var accent by remember { mutableStateOf(settings.accentMode) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Appearance") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SwitchRow("Dark Theme (Charcoal)", dark) { dark = it }
                        Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = accent == "blue", onClick = { accent = "blue" }, label = { Text("Electric Blue") })
                            FilterChip(selected = accent == "purple", onClick = { accent = "purple" }, label = { Text("Subtle Purple") })
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        onUpdateAppearance(dark, accent)
                        activeDialog = null
                    }) { Text("Apply") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun SettingsTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
