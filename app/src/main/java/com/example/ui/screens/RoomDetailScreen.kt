package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.AiPresetDto
import com.example.data.remote.FriendDto
import com.example.data.remote.RoomDetailResponse
import com.example.ui.components.LatencyBadge
import com.example.ui.components.MinecraftWorldInfoCard
import com.example.ui.components.StatusPill
import com.example.vpn.VpnTunnelStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDetailScreen(
    detail: RoomDetailResponse,
    currentUserId: String,
    vpnStatus: VpnTunnelStatus,
    friends: List<FriendDto>,
    aiPresets: List<AiPresetDto>,
    onBack: () -> Unit,
    onConnectVpn: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onHostMinecraft: (worldName: String, edition: String, port: Int) -> Unit,
    onStopMinecraft: (edition: String) -> Unit,
    onInviteFriend: (friendId: String) -> Unit,
    onKickMember: (userId: String) -> Unit,
    onUpdateRoomSettings: (name: String, desc: String, isPublic: Boolean, preset: String) -> Unit,
    onLeaveRoom: () -> Unit,
    onDeleteRoom: () -> Unit,
    onOpenRoomChat: () -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var showHostDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val room = detail.room
    val isOwner = room.ownerId == currentUserId
    val isThisRoomVpnActive = vpnStatus.isConnected && vpnStatus.activeRoomId == room.id

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(room.name, style = MaterialTheme.typography.titleLarge)
                        Text("Code: ${room.code} • ${room.subnetCidr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to rooms")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenRoomChat) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open room chat")
                    }
                    IconButton(onClick = { showInviteDialog = true }) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Invite friends")
                    }
                    if (isOwner) {
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Room settings")
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Virtual LAN card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Kabootar Virtual LAN", style = MaterialTheme.typography.titleMedium)
                            StatusPill(label = if (isThisRoomVpnActive) "WireGuard Up" else "Disconnected", isActive = isThisRoomVpnActive)
                        }
                        if (isThisRoomVpnActive) {
                            Text(
                                "Virtual IP: ${vpnStatus.virtualIp} • Mode: ${if (vpnStatus.usingRelay) "UDP Relay" else "Direct P2P"} • RX ${vpnStatus.rxBytes / 1024}KB / TX ${vpnStatus.txBytes / 1024}KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { if (isThisRoomVpnActive) onDisconnectVpn() else onConnectVpn() },
                                modifier = Modifier.weight(1f).testTag("room_vpn_toggle_button"),
                            ) {
                                Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isThisRoomVpnActive) "Disconnect VPN" else "Connect Virtual LAN")
                            }
                            OutlinedButton(onClick = onLeaveRoom, modifier = Modifier.testTag("leave_room_button")) {
                                Text("Leave")
                            }
                        }
                    }
                }
            }

            // Minecraft Integration Panel
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Minecraft Worlds", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick = { showHostDialog = true }, modifier = Modifier.testTag("host_minecraft_button")) {
                        Icon(Icons.Filled.Games, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Host World")
                    }
                }
            }

            if (detail.minecraftSessions.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No active Minecraft worlds in this room yet.", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Connect Virtual LAN, open Minecraft Java or Bedrock, start a LAN world, or tap Host World to announce your port. Java and Bedrock editions cannot cross-join natively without a Geyser server.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(detail.minecraftSessions, key = { it.id }) { session ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MinecraftWorldInfoCard(
                            session = session,
                            onCopyAddress = { addr -> onStatusMessage("Copied $addr to clipboard") },
                        )
                        if (session.hostUserId == currentUserId) {
                            TextButton(onClick = { onStopMinecraft(session.edition) }) {
                                Text("Stop Hosting ${session.worldName}", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Connected Peers
            item {
                Text("Room Peers (${detail.members.size}/${room.maxPlayers})", style = MaterialTheme.typography.titleMedium)
            }

            items(detail.members, key = { it.userId }) { member ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${member.username} (${member.role})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Virtual IP: ${member.virtualIp ?: "Assigned"} • ${if (member.vpnConnected) "Tunnel Active" else "VPN Standby"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (member.vpnConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LatencyBadge(member.latencyMs)
                            if (isOwner && member.userId != currentUserId) {
                                IconButton(onClick = { onKickMember(member.userId) }) {
                                    Icon(Icons.Filled.PersonRemove, contentDescription = "Kick member", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHostDialog) {
        var worldName by remember { mutableStateOf("Kabootar Survival") }
        var edition by remember { mutableStateOf("java") }
        var port by remember { mutableStateOf("25565") }
        AlertDialog(
            onDismissRequest = { showHostDialog = false },
            title = { Text("Host Minecraft World") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = worldName, onValueChange = { worldName = it }, label = { Text("World Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = edition == "java", onClick = { edition = "java"; port = "25565" }, label = { Text("Java Edition") })
                        FilterChip(selected = edition == "bedrock", onClick = { edition = "bedrock"; port = "19132" }, label = { Text("Bedrock Edition") })
                    }
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter(Char::isDigit) },
                        label = { Text("LAN / Server Port") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showHostDialog = false
                    onHostMinecraft(worldName.trim(), edition, port.toIntOrNull() ?: if (edition == "java") 25565 else 19132)
                }, enabled = worldName.isNotBlank()) { Text("Announce World") }
            },
            dismissButton = { TextButton(onClick = { showHostDialog = false }) { Text("Cancel") } },
        )
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Invite Friends") },
            text = {
                if (friends.isEmpty()) {
                    Text("No friends added yet. Add friends in the Friends tab first.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        friends.forEach { f ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(f.username)
                                TextButton(onClick = { onInviteFriend(f.userId); showInviteDialog = false }) { Text("Invite") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInviteDialog = false }) { Text("Close") } },
        )
    }

    if (showSettingsDialog) {
        var nameDraft by remember { mutableStateOf(room.name) }
        var descDraft by remember { mutableStateOf(room.description) }
        var isPubDraft by remember { mutableStateOf(room.isPublic) }
        var presetDraft by remember { mutableStateOf(room.aiPresetKey) }
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Room Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = nameDraft, onValueChange = { nameDraft = it }, label = { Text("Room Name") })
                    OutlinedTextField(value = descDraft, onValueChange = { descDraft = it }, label = { Text("Description") })
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Public Room")
                        Switch(checked = isPubDraft, onCheckedChange = { isPubDraft = it })
                    }
                    if (aiPresets.isNotEmpty()) {
                        Text("@mili Room AI Personality", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(aiPresets) { p ->
                                FilterChip(selected = presetDraft == p.key, onClick = { presetDraft = p.key }, label = { Text(p.label) })
                            }
                        }
                    }
                    TextButton(onClick = { showSettingsDialog = false; onDeleteRoom() }) {
                        Text("Delete Room Permanently", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showSettingsDialog = false
                    onUpdateRoomSettings(nameDraft, descDraft, isPubDraft, presetDraft)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Cancel") } },
        )
    }
}
