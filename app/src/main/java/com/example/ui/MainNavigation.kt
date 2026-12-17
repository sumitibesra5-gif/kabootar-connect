package com.example.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.KabootarBrandLogo
import com.example.ui.screens.*
import com.example.ui.viewmodel.ChatChannelTab
import com.example.ui.viewmodel.KabootarViewModel

private data class NavDest(val route: String, val label: String, val icon: ImageVector)

private val MAIN_DESTINATIONS = listOf(
    NavDest("home", "Home", Icons.Filled.Home),
    NavDest("rooms", "Rooms", Icons.Filled.Lan),
    NavDest("friends", "Friends", Icons.Filled.Group),
    NavDest("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    NavDest("profile", "Profile", Icons.Filled.Person),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KabootarRootApp(viewModel: KabootarViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.onVpnPermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(uiState.currentUser?.id) {
        if (uiState.currentUser != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
        val msg = uiState.errorMessage ?: uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    fun requestVpnForRoom(roomId: String) {
        viewModel.setPendingVpnRoom(roomId)
        val intent = viewModel.prepareVpnIntent()
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            viewModel.connectVpnToRoom(roomId)
        }
    }

    if (uiState.isBootstrapping) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                KabootarBrandLogo(size = 64.dp)
                CircularProgressIndicator()
            }
        }
        return
    }

    if (uiState.currentUser == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                AuthScreen(
                    uiState = uiState,
                    currentServerUrl = settings.serverUrl,
                    onLogin = viewModel::login,
                    onRegister = viewModel::register,
                    onForgotPassword = viewModel::requestPasswordReset,
                    onResetPassword = viewModel::resetPassword,
                    onUpdateServerUrl = viewModel::updateServerUrl,
                    onCheckHealth = viewModel::checkServerHealth,
                )
            }
        }
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    var showCreateRoomOnRoomsTab by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (currentRoute != "room_detail") {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KabootarBrandLogo(size = 30.dp)
                                Text("Kabootar Konect", style = MaterialTheme.typography.titleLarge)
                            }
                        },
                        actions = {
                            BadgedBox(
                                badge = {
                                    if (uiState.unreadNotificationCount > 0) {
                                        Badge { Text("${uiState.unreadNotificationCount}") }
                                    }
                                },
                            ) {
                                IconButton(
                                    onClick = {
                                        viewModel.refreshNotifications()
                                        showNotificationsSheet = true
                                    },
                                    modifier = Modifier.testTag("notifications_button"),
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                                }
                            }
                        },
                    )
                }
            },
            bottomBar = {
                if (!useRail && currentRoute != "room_detail") {
                    NavigationBar {
                        MAIN_DESTINATIONS.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && currentRoute != "room_detail") {
                    NavigationRail {
                        MAIN_DESTINATIONS.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                uiState = uiState,
                                vpnStatus = vpnStatus,
                                recentRoomIds = settings.recentRoomIds,
                                showLatency = settings.showLatency,
                                onQuickConnect = {
                                    val targetId = uiState.selectedRoomDetail?.room?.id ?: uiState.myRooms.firstOrNull()?.id
                                    if (targetId != null) requestVpnForRoom(targetId)
                                    else navController.navigate("rooms")
                                },
                                onDisconnectVpn = viewModel::disconnectVpn,
                                onOpenCreateRoom = {
                                    showCreateRoomOnRoomsTab = true
                                    navController.navigate("rooms")
                                },
                                onJoinByCode = { code ->
                                    viewModel.joinRoom(code) { navController.navigate("room_detail") }
                                },
                                onOpenRoom = { room ->
                                    viewModel.openRoomDetail(room.id)
                                    navController.navigate("room_detail")
                                },
                            )
                        }

                        composable("rooms") {
                            RoomsScreen(
                                uiState = uiState,
                                showCreateDialogExternal = showCreateRoomOnRoomsTab,
                                onDismissCreateDialogExternal = { showCreateRoomOnRoomsTab = false },
                                onSearch = viewModel::searchPublicRooms,
                                onCreateRoom = { name, desc, cat, maxP, isPub, pass, preset ->
                                    viewModel.createRoom(name, desc, cat, maxP, isPub, pass, preset)
                                    navController.navigate("room_detail")
                                },
                                onJoinRoom = { roomIdOrCode, pass ->
                                    viewModel.joinRoom(roomIdOrCode, pass) { navController.navigate("room_detail") }
                                },
                                onOpenRoom = { room ->
                                    viewModel.openRoomDetail(room.id)
                                    navController.navigate("room_detail")
                                },
                            )
                        }

                        composable("room_detail") {
                            val detail = uiState.selectedRoomDetail
                            if (detail != null) {
                                RoomDetailScreen(
                                    detail = detail,
                                    currentUserId = uiState.currentUser!!.id,
                                    vpnStatus = vpnStatus,
                                    friends = uiState.friends,
                                    aiPresets = uiState.aiPresets,
                                    onBack = { navController.popBackStack() },
                                    onConnectVpn = { requestVpnForRoom(detail.room.id) },
                                    onDisconnectVpn = viewModel::disconnectVpn,
                                    onHostMinecraft = { world, edition, port ->
                                        viewModel.hostMinecraftWorld(detail.room.id, world, edition, port, 1, detail.room.maxPlayers)
                                    },
                                    onStopMinecraft = { edition -> viewModel.stopMinecraftHost(detail.room.id, edition) },
                                    onInviteFriend = { fId -> viewModel.inviteFriendToRoom(detail.room.id, fId) },
                                    onKickMember = { uId -> viewModel.kickMember(detail.room.id, uId) },
                                    onUpdateRoomSettings = { n, d, pub, preset ->
                                        viewModel.updateRoomSettings(detail.room.id, n, d, pub, preset)
                                    },
                                    onLeaveRoom = { viewModel.leaveRoom(detail.room.id) { navController.popBackStack() } },
                                    onDeleteRoom = { viewModel.deleteRoom(detail.room.id) { navController.popBackStack() } },
                                    onOpenRoomChat = {
                                        viewModel.selectChatTab(ChatChannelTab.ROOM, detail.room.id, null)
                                        navController.navigate("chat")
                                    },
                                    onStatusMessage = viewModel::notifyUserMessage,
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        composable("friends") {
                            FriendsScreen(
                                uiState = uiState,
                                activeRoomId = uiState.selectedRoomDetail?.room?.id ?: uiState.myRooms.firstOrNull()?.id,
                                onSearchUsers = viewModel::searchUsers,
                                onSendFriendRequest = viewModel::sendFriendRequest,
                                onRespondRequest = viewModel::respondFriendRequest,
                                onRemoveFriend = viewModel::removeFriend,
                                onBlockUser = viewModel::blockUser,
                                onUnblockUser = viewModel::unblockUser,
                                onInviteToRoom = viewModel::inviteFriendToRoom,
                                onJoinFriendRoom = { roomId ->
                                    viewModel.joinRoom(roomId) { navController.navigate("room_detail") }
                                },
                                onOpenDm = { friend ->
                                    viewModel.selectChatTab(ChatChannelTab.DM, null, friend)
                                    navController.navigate("chat")
                                },
                                onInspectProfile = viewModel::inspectUserProfile,
                                onDismissProfile = viewModel::clearInspectedProfile,
                            )
                        }

                        composable("chat") {
                            ChatScreen(
                                uiState = uiState,
                                onSelectTab = viewModel::selectChatTab,
                                onSendMessage = viewModel::sendChatMessage,
                                onEditMessage = viewModel::editChatMessage,
                                onDeleteMessage = viewModel::deleteChatMessage,
                                onReportMessage = viewModel::reportChatMessage,
                            )
                        }

                        composable("profile") {
                            ProfileScreen(
                                uiState = uiState,
                                settings = settings,
                                vpnStatus = vpnStatus,
                                onPickAvatarUri = viewModel::updateProfilePhotoFromUri,
                                onUpdateProfile = viewModel::updateProfileDetails,
                                onUpdateNetwork = viewModel::updateNetworkSettings,
                                onUpdateNotifications = viewModel::updateNotificationSettings,
                                onUpdateAppearance = viewModel::updateAppearance,
                                onUpdateServerUrl = viewModel::updateServerUrl,
                                onChangePassword = viewModel::changePassword,
                                onDeleteAccount = viewModel::deleteAccount,
                                onLogout = viewModel::logout,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Notifications", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = viewModel::markAllNotificationsRead) { Text("Mark All Read") }
                }
                if (uiState.notifications.isEmpty()) {
                    Text("No notifications yet.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 24.dp))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.notifications, key = { it.id }) { n ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                                    Text(n.title, style = MaterialTheme.typography.titleMedium)
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
