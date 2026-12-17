package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.AiPresetDto
import com.example.data.remote.RoomDto
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.KabootarUiState

@Composable
fun RoomsScreen(
    uiState: KabootarUiState,
    showCreateDialogExternal: Boolean,
    onDismissCreateDialogExternal: () -> Unit,
    onSearch: (String, String, String) -> Unit,
    onCreateRoom: (String, String, String, Int, Boolean, String?, String) -> Unit,
    onJoinRoom: (String, String?) -> Unit,
    onOpenRoom: (RoomDto) -> Unit,
) {
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Public, 1 = My Rooms
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var passwordTargetRoom by remember { mutableStateOf<RoomDto?>(null) }
    val categories = listOf("All", "Survival", "Creative", "PvP", "Modded", "General")

    val openCreate = showCreateDialog || showCreateDialogExternal
    val rooms = if (tabIndex == 0) uiState.publicRooms else uiState.myRooms

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("create_room_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Room")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(selected = tabIndex == 0, onClick = { tabIndex = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text("Public Rooms")
                }
                SegmentedButton(selected = tabIndex == 1, onClick = { tabIndex = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text("My Rooms (${uiState.myRooms.size})")
                }
            }

            if (tabIndex == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearch(it, "All", selectedCategory)
                    },
                    placeholder = { Text("Search rooms or invite codes...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("room_search_input"),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                onSearch(searchQuery, "All", cat)
                            },
                            label = { Text(cat) },
                        )
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp),
            ) {
                if (rooms.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(
                                "No rooms found. Tap + to create your own Kabootar Virtual LAN gaming room.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                } else {
                    items(rooms, key = { it.id }) { room ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (room.isMember) onOpenRoom(room)
                                else if (room.hasPassword) passwordTargetRoom = room
                                else onJoinRoom(room.id, null)
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(room.name, style = MaterialTheme.typography.titleMedium)
                                        if (room.hasPassword) Icon(Icons.Filled.Lock, contentDescription = "Password protected", modifier = Modifier.size(16.dp))
                                    }
                                    StatusPill(label = "${room.memberCount}/${room.maxPlayers} players", isActive = room.onlineVpnCount > 0 || room.memberCount > 0)
                                }

                                if (room.description.isNotBlank()) {
                                    Text(room.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${room.gameType} • ${room.category} • Code: ${room.code}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Button(
                                        onClick = {
                                            if (room.isMember) onOpenRoom(room)
                                            else if (room.hasPassword) passwordTargetRoom = room
                                            else onJoinRoom(room.id, null)
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    ) {
                                        Text(if (room.isMember) "Open" else "Join")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (openCreate) {
        CreateRoomDialog(
            presets = uiState.aiPresets,
            onDismiss = {
                showCreateDialog = false
                onDismissCreateDialogExternal()
            },
            onCreate = { name, desc, cat, maxP, isPub, pass, preset ->
                showCreateDialog = false
                onDismissCreateDialogExternal()
                onCreateRoom(name, desc, cat, maxP, isPub, pass, preset)
            },
        )
    }

    passwordTargetRoom?.let { room ->
        var passInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordTargetRoom = null },
            title = { Text("Enter Password for ${room.name}") },
            text = {
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("Room Password") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    val id = room.id
                    passwordTargetRoom = null
                    onJoinRoom(id, passInput)
                }) { Text("Join Room") }
            },
            dismissButton = {
                TextButton(onClick = { passwordTargetRoom = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CreateRoomDialog(
    presets: List<AiPresetDto>,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, Int, Boolean, String?, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Survival") }
    var maxPlayers by remember { mutableStateOf("8") }
    var isPublic by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(presets.firstOrNull()?.key ?: "friendly_assistant") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Gaming Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room Name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") })
                OutlinedTextField(value = maxPlayers, onValueChange = { maxPlayers = it.filter(Char::isDigit) }, label = { Text("Max Players (2-64)") }, singleLine = true)
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (optional)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Public Discovery")
                    Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                }
                if (presets.isNotEmpty()) {
                    Text("Room @mili Personality", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { p ->
                            FilterChip(
                                selected = selectedPreset == p.key,
                                onClick = { selectedPreset = p.key },
                                label = { Text(p.label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val max = (maxPlayers.toIntOrNull() ?: 8).coerceIn(2, 64)
                    onCreate(name, description, category, max, isPublic, password.ifBlank { null }, selectedPreset)
                },
                enabled = name.trim().length >= 2,
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
