package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.FriendDto
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.KabootarUiState

@Composable
fun FriendsScreen(
    uiState: KabootarUiState,
    activeRoomId: String?,
    onSearchUsers: (String) -> Unit,
    onSendFriendRequest: (String, Boolean) -> Unit,
    onRespondRequest: (String, Boolean) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onInviteToRoom: (String, String) -> Unit,
    onJoinFriendRoom: (String) -> Unit,
    onOpenDm: (FriendDto) -> Unit,
    onInspectProfile: (String) -> Unit,
    onDismissProfile: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var addUsername by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val onlineFriends = uiState.friends.filter { it.isOnline }
    val offlineFriends = uiState.friends.filter { !it.isOnline }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_friend_fab")) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add Friend")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchUsers(it)
                    },
                    placeholder = { Text("Search Kabootar Konect players...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("friends_search_input"),
                )
            }

            if (uiState.userSearchResults.isNotEmpty() && searchQuery.length >= 2) {
                item { Text("Search Results", style = MaterialTheme.typography.titleMedium) }
                items(uiState.userSearchResults, key = { it.userId }) { user ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.username, style = MaterialTheme.typography.titleMedium)
                                if (user.bio.isNotBlank()) Text(user.bio, style = MaterialTheme.typography.bodyMedium)
                            }
                            FilledTonalButton(onClick = { onSendFriendRequest(user.userId, true) }) {
                                Text("Add")
                            }
                        }
                    }
                }
            }

            if (uiState.incomingRequests.isNotEmpty()) {
                item { Text("Friend Requests (${uiState.incomingRequests.size})", style = MaterialTheme.typography.titleMedium) }
                items(uiState.incomingRequests, key = { it.requestId }) { req ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(req.username, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = { onRespondRequest(req.requestId, true) }) { Text("Accept") }
                                OutlinedButton(onClick = { onRespondRequest(req.requestId, false) }) { Text("Reject") }
                            }
                        }
                    }
                }
            }

            item { Text("Online Friends (${onlineFriends.size})", style = MaterialTheme.typography.titleMedium) }
            if (onlineFriends.isEmpty()) {
                item {
                    Text("No friends online right now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(onlineFriends, key = { it.userId }) { friend ->
                    FriendRowCard(
                        friend = friend,
                        activeRoomId = activeRoomId,
                        onOpenDm = { onOpenDm(friend) },
                        onInviteToRoom = { activeRoomId?.let { r -> onInviteToRoom(r, friend.userId) } },
                        onJoinRoom = { friend.activePublicRoomId?.let(onJoinFriendRoom) },
                        onRemove = { onRemoveFriend(friend.userId) },
                        onBlock = { onBlockUser(friend.userId) },
                        onInspect = { onInspectProfile(friend.userId) },
                    )
                }
            }

            item { Text("Offline Friends (${offlineFriends.size})", style = MaterialTheme.typography.titleMedium) }
            if (offlineFriends.isEmpty()) {
                item {
                    Text("Offline friends appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(offlineFriends, key = { it.userId }) { friend ->
                    FriendRowCard(
                        friend = friend,
                        activeRoomId = activeRoomId,
                        onOpenDm = { onOpenDm(friend) },
                        onInviteToRoom = { activeRoomId?.let { r -> onInviteToRoom(r, friend.userId) } },
                        onJoinRoom = { friend.activePublicRoomId?.let(onJoinFriendRoom) },
                        onRemove = { onRemoveFriend(friend.userId) },
                        onBlock = { onBlockUser(friend.userId) },
                        onInspect = { onInspectProfile(friend.userId) },
                    )
                }
            }

            if (uiState.blockedUsers.isNotEmpty()) {
                item { Text("Blocked Users", style = MaterialTheme.typography.titleMedium) }
                items(uiState.blockedUsers, key = { it.userId }) { blocked ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(blocked.username)
                            TextButton(onClick = { onUnblockUser(blocked.userId) }) { Text("Unblock") }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Friend by Username") },
            text = {
                OutlinedTextField(
                    value = addUsername,
                    onValueChange = { addUsername = it },
                    label = { Text("Username") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    showAddDialog = false
                    onSendFriendRequest(addUsername, false)
                    addUsername = ""
                }, enabled = addUsername.isNotBlank()) { Text("Send Request") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }

    uiState.inspectedProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = onDismissProfile,
            title = { Text(profile.username) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (profile.isPrivate) {
                        Text("This player's profile is private.")
                    } else {
                        Text(if (profile.isOnline) "Online" else "Offline", color = if (profile.isOnline) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (profile.bio.isNotBlank()) Text(profile.bio)
                        if (profile.currentActivity.isNotBlank()) Text("Activity: ${profile.currentActivity}")
                        Text("Friends: ${profile.friendCount}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissProfile) { Text("Close") } },
        )
    }
}

@Composable
private fun FriendRowCard(
    friend: FriendDto,
    activeRoomId: String?,
    onOpenDm: () -> Unit,
    onInviteToRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit,
    onInspect: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onInspect),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.size(10.dp).clip(CircleShape)
                        .background(if (friend.isOnline) OnlineGreen else MaterialTheme.colorScheme.outline),
                )
                Column {
                    Text(friend.username, style = MaterialTheme.typography.titleMedium)
                    if (friend.currentActivity.isNotBlank()) {
                        Text(friend.currentActivity, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (friend.activePublicRoomId != null) {
                    TextButton(onClick = onJoinRoom) { Text("Join") }
                }
                IconButton(onClick = onOpenDm) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Private message")
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Friend options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (activeRoomId != null) {
                            DropdownMenuItem(
                                text = { Text("Invite to Active Room") },
                                onClick = { menuExpanded = false; onInviteToRoom() },
                            )
                        }
                        DropdownMenuItem(text = { Text("Remove Friend") }, onClick = { menuExpanded = false; onRemove() })
                        DropdownMenuItem(text = { Text("Block User") }, onClick = { menuExpanded = false; onBlock() })
                    }
                }
            }
        }
    }
}
