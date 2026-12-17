package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.ChatMessageDto
import com.example.data.remote.FriendDto
import com.example.ui.viewmodel.ChatChannelTab
import com.example.ui.viewmodel.KabootarUiState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    uiState: KabootarUiState,
    onSelectTab: (ChatChannelTab, String?, FriendDto?) -> Unit,
    onSendMessage: (String, String?) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onReportMessage: (String, String) -> Unit,
) {
    var messageInput by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<ChatMessageDto?>(null) }
    var actionTarget by remember { mutableStateOf<ChatMessageDto?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessageDto?>(null) }
    var reportingMessage by remember { mutableStateOf<ChatMessageDto?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.chatMessages.size) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf(
                ChatChannelTab.GLOBAL to "Global",
                ChatChannelTab.ROOM to "Rooms",
                ChatChannelTab.DM to "DMs",
                ChatChannelTab.MILI_AI to "@mili",
            ).forEachIndexed { idx, (tab, label) ->
                SegmentedButton(
                    selected = uiState.activeChatTab == tab,
                    onClick = { onSelectTab(tab, null, null) },
                    shape = SegmentedButtonDefaults.itemShape(idx, 4),
                ) { Text(label) }
            }
        }

        if (uiState.activeChatTab == ChatChannelTab.ROOM && uiState.myRooms.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                items(uiState.myRooms, key = { it.id }) { room ->
                    FilterChip(
                        selected = uiState.activeChatRoomId == room.id,
                        onClick = { onSelectTab(ChatChannelTab.ROOM, room.id, null) },
                        label = { Text(room.name) },
                    )
                }
            }
        }

        if (uiState.activeChatTab == ChatChannelTab.DM && uiState.friends.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                items(uiState.friends, key = { it.userId }) { friend ->
                    FilterChip(
                        selected = uiState.activeDmPeer?.userId == friend.userId,
                        onClick = { onSelectTab(ChatChannelTab.DM, null, friend) },
                        label = { Text(friend.username) },
                    )
                }
            }
        }

        if (uiState.activeChatTab == ChatChannelTab.MILI_AI) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        "Ask @mili about Minecraft LAN, WireGuard VPN issues, or gaming recommendations.",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(uiState.chatMessages, key = { it.id }) { msg ->
                val isMine = msg.senderId == uiState.currentUser?.id
                val containerColor = when {
                    msg.isAi -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                    isMine -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.surface
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { replyingTo = msg },
                            onLongClick = { actionTarget = msg },
                        ),
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (msg.isAi) "${msg.senderUsername} (AI)" else msg.senderUsername,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (msg.isAi) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = msg.createdAt.take(16).replace("T", " "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(msg.content, style = MaterialTheme.typography.bodyLarge)
                        if (!msg.editedAt.isNullOrBlank()) {
                            Text("(edited)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        replyingTo?.let { reply ->
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Replying to ${reply.senderUsername}: ${reply.content.take(40)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { replyingTo = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel reply")
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = messageInput,
                onValueChange = { messageInput = it },
                placeholder = {
                    Text(
                        if (uiState.activeChatTab == ChatChannelTab.MILI_AI) "Ask @mili anything..."
                        else "Message or mention @mili...",
                    )
                },
                modifier = Modifier.weight(1f).testTag("chat_message_input"),
                maxLines = 3,
            )
            FilledIconButton(
                onClick = {
                    val txt = messageInput.trim()
                    if (txt.isNotEmpty()) {
                        messageInput = ""
                        onSendMessage(txt, replyingTo?.id)
                        replyingTo = null
                    }
                },
                modifier = Modifier.size(50.dp).testTag("chat_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
            }
        }
    }

    actionTarget?.let { target ->
        val isMine = target.senderId == uiState.currentUser?.id
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("Message Options") },
            text = {
                Column {
                    TextButton(onClick = { replyingTo = target; actionTarget = null }) { Text("Reply") }
                    if (isMine) {
                        TextButton(onClick = { editingMessage = target; actionTarget = null }) { Text("Edit Message") }
                        TextButton(onClick = { onDeleteMessage(target.id); actionTarget = null }) {
                            Text("Delete Message", color = MaterialTheme.colorScheme.error)
                        }
                    } else if (!target.isAi) {
                        TextButton(onClick = { reportingMessage = target; actionTarget = null }) {
                            Text("Report Message", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actionTarget = null }) { Text("Close") } },
        )
    }

    editingMessage?.let { msg ->
        var draft by remember { mutableStateOf(msg.content) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it }) },
            confirmButton = {
                Button(onClick = {
                    onEditMessage(msg.id, draft.trim())
                    editingMessage = null
                }, enabled = draft.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } },
        )
    }

    reportingMessage?.let { msg ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportingMessage = null },
            title = { Text("Report Message") },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason for report") })
            },
            confirmButton = {
                Button(onClick = {
                    onReportMessage(msg.id, reason.trim())
                    reportingMessage = null
                }, enabled = reason.trim().length >= 3) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { reportingMessage = null }) { Text("Cancel") } },
        )
    }
}
