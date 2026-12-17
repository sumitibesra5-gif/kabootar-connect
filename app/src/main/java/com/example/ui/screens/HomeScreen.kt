package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.RoomDto
import com.example.ui.components.LatencyBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.KabootarUiState
import com.example.vpn.VpnTunnelStatus

@Composable
fun HomeScreen(
    uiState: KabootarUiState,
    vpnStatus: VpnTunnelStatus,
    recentRoomIds: List<String>,
    showLatency: Boolean,
    onQuickConnect: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onOpenCreateRoom: () -> Unit,
    onJoinByCode: (String) -> Unit,
    onOpenRoom: (RoomDto) -> Unit,
) {
    var showJoinDialog by remember { mutableStateOf(false) }
    val allKnownRooms = (uiState.myRooms + uiState.publicRooms).distinctBy { it.id }
    val recentRooms = recentRoomIds.mapNotNull { id -> allKnownRooms.find { it.id == id } }.ifEmpty { uiState.myRooms.take(3) }
    val onlineFriends = uiState.friends.filter { it.isOnline }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Welcome back, ${uiState.currentUser?.username ?: "Player"}",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "ID: ${uiState.currentUser?.id?.take(8) ?: "---"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (showLatency) {
                            LatencyBadge(vpnStatus.latencyMs ?: uiState.serverLatencyMs)
                        }
                    }

                    StatusPill(
                        label = if (vpnStatus.isConnected) "Kabootar Virtual LAN • ${vpnStatus.virtualIp}" else "Virtual LAN Disconnected",
                        isActive = vpnStatus.isConnected,
                    )

                    if (vpnStatus.isConnected) {
                        Text(
                            text = "Room: ${vpnStatus.activeRoomName ?: ""} • ${if (vpnStatus.usingRelay) "Relay Mode" else "Direct P2P"} • RX ${vpnStatus.rxBytes / 1024}KB / TX ${vpnStatus.txBytes / 1024}KB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (!vpnStatus.errorMessage.isNullOrBlank()) {
                        Text(vpnStatus.errorMessage, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { if (vpnStatus.isConnected) onDisconnectVpn() else onQuickConnect() },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("quick_connect_button"),
                        ) {
                            Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (vpnStatus.isConnected) "Disconnect" else "Quick Connect")
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = onOpenCreateRoom,
                    modifier = Modifier.weight(1f).height(52.dp).testTag("home_create_room_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create Room")
                }
                OutlinedButton(
                    onClick = { showJoinDialog = true },
                    modifier = Modifier.weight(1f).height(52.dp).testTag("home_join_room_button"),
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Join Room")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Friends Online (${onlineFriends.size})", style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }

        if (onlineFriends.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(
                        "No friends currently online. Add friends from the Friends tab to invite them into your Virtual LAN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(onlineFriends, key = { it.userId }) { friend ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(OnlineGreen))
                                Column {
                                    Text(friend.username, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    if (friend.currentActivity.isNotBlank()) {
                                        Text(friend.currentActivity, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Recently Visited Rooms", style = MaterialTheme.typography.titleMedium)
        }

        if (recentRooms.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Create or join a gaming room to establish your first WireGuard Virtual LAN.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(recentRooms, key = { it.id }) { room ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenRoom(room) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(room.name, style = MaterialTheme.typography.titleMedium)
                            Text("Code: ${room.code} • ${room.subnetCidr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${room.memberCount}/${room.maxPlayers}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join Gaming Room") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Room Code or ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    showJoinDialog = false
                    onJoinByCode(code)
                }, enabled = code.isNotBlank()) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            },
        )
    }
}
