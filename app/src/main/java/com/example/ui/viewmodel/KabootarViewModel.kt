package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsState
import com.example.data.local.SessionPreferences
import com.example.data.remote.*
import com.example.minecraft.LocalMinecraftDiscovery
import com.example.minecraft.MinecraftLanManager
import com.example.notifications.KabootarNotificationManager
import com.example.vpn.KabootarWireGuardManager
import com.example.vpn.VpnTunnelStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

enum class ChatChannelTab { GLOBAL, ROOM, DM, MILI_AI }

data class KabootarUiState(
    val isBootstrapping: Boolean = true,
    val isLoading: Boolean = false,
    val currentUser: UserProfileDto? = null,
    val banBannerMessage: String? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val serverHealthOk: Boolean? = null,
    val serverLatencyMs: Int? = null,
    val serverHealthError: String? = null,

    // Rooms
    val publicRooms: List<RoomDto> = emptyList(),
    val myRooms: List<RoomDto> = emptyList(),
    val selectedRoomDetail: RoomDetailResponse? = null,
    val activeVpnMesh: VpnMeshResponse? = null,
    val aiPresets: List<AiPresetDto> = emptyList(),
    val localMinecraftDiscovery: LocalMinecraftDiscovery? = null,

    // Friends
    val friends: List<FriendDto> = emptyList(),
    val incomingRequests: List<FriendRequestDto> = emptyList(),
    val blockedUsers: List<BlockedUserDto> = emptyList(),
    val userSearchResults: List<UserSearchDto> = emptyList(),
    val inspectedProfile: PublicProfileResponse? = null,

    // Chat
    val activeChatTab: ChatChannelTab = ChatChannelTab.GLOBAL,
    val activeChatRoomId: String? = null,
    val activeDmPeer: FriendDto? = null,
    val chatMessages: List<ChatMessageDto> = emptyList(),
    val unreadChatCount: Int = 0,

    // Notifications
    val notifications: List<NotificationDto> = emptyList(),
    val unreadNotificationCount: Int = 0,
)

class KabootarViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = SessionPreferences(application)
    val network = KabootarNetworkClient()
    val wireGuard = KabootarWireGuardManager(application)
    val minecraftLan = MinecraftLanManager(application)
    private val notifier = KabootarNotificationManager(application)

    private val _uiState = MutableStateFlow(KabootarUiState())
    val uiState: StateFlow<KabootarUiState> = _uiState.asStateFlow()

    val settingsState: StateFlow<AppSettingsState> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettingsState())

    val vpnStatus: StateFlow<VpnTunnelStatus> = wireGuard.status

    private var heartbeatJob: Job? = null
    private var pendingVpnRoomId: String? = null

    init {
        viewModelScope.launch {
            val initial = prefs.settingsFlow.first()
            network.baseUrl = initial.serverUrl
            if (initial.authToken.isNotBlank()) {
                network.authToken = initial.authToken
                restoreSession()
            } else {
                _uiState.update { it.copy(isBootstrapping = false) }
            }
            checkServerHealth()
        }
    }

    private suspend fun restoreSession() {
        try {
            val me = network.api.me()
            _uiState.update { it.copy(isBootstrapping = false, currentUser = me, banBannerMessage = null) }
            onAuthenticatedSetup()
        } catch (e: Exception) {
            val msg = extractError(e)
            if (e is HttpException && (e.code() == 401 || e.code() == 403)) {
                prefs.clearToken()
                network.authToken = ""
                _uiState.update { it.copy(isBootstrapping = false, currentUser = null, banBannerMessage = if (e.code() == 403) msg else null) }
            } else {
                _uiState.update { it.copy(isBootstrapping = false, errorMessage = msg) }
            }
        }
    }

    fun checkServerHealth() {
        viewModelScope.launch {
            _uiState.update { it.copy(serverHealthOk = null, serverHealthError = null) }
            val start = System.currentTimeMillis()
            try {
                val res = network.api.health()
                val elapsed = (System.currentTimeMillis() - start).toInt()
                _uiState.update { it.copy(serverHealthOk = res.status == "ok", serverLatencyMs = elapsed, serverHealthError = null) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        serverHealthOk = false,
                        serverLatencyMs = null,
                        serverHealthError = e.message ?: "Connection refused or timed out",
                    )
                }
            }
        }
    }

    fun updateServerUrl(url: String) {
        viewModelScope.launch {
            val raw = url.trim().trimEnd('/')
            val normalized = when {
                raw.startsWith("http://") || raw.startsWith("https://") -> raw
                raw.startsWith("10.") || raw.startsWith("192.168.") || raw.startsWith("127.") || raw.startsWith("localhost") -> "http://$raw"
                raw.isNotEmpty() -> "https://$raw"
                else -> ""
            }
            if (normalized.isNotEmpty()) {
                network.baseUrl = normalized
                prefs.setServerUrl(normalized)
                checkServerHealth()
                showStatus("Server endpoint updated to $normalized")
            } else {
                showError("Please enter a valid server URL.")
            }
        }
    }

    fun login(usernameOrEmail: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, banBannerMessage = null) }
            try {
                val resp = network.api.login(mapOf("usernameOrEmail" to usernameOrEmail, "password" to password, "platform" to "android"))
                network.authToken = resp.token
                prefs.saveToken(resp.token)
                _uiState.update { it.copy(isLoading = false, currentUser = resp.user) }
                onAuthenticatedSetup()
            } catch (e: Exception) {
                val msg = extractError(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg,
                        banBannerMessage = if (msg.contains("banned", true) || msg.contains("suspended", true)) msg else null,
                    )
                }
            }
        }
    }

    fun register(username: String, email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val resp = network.api.register(mapOf("username" to username, "email" to email, "password" to password, "platform" to "android"))
                network.authToken = resp.token
                prefs.saveToken(resp.token)
                _uiState.update { it.copy(isLoading = false, currentUser = resp.user) }
                onAuthenticatedSetup()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = extractError(e)) }
            }
        }
    }

    fun requestPasswordReset(email: String) {
        viewModelScope.launch {
            runCatching { network.api.forgotPassword(mapOf("email" to email)) }
                .onSuccess { showStatus("Reset instructions generated on the backend if the email exists.") }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun resetPassword(email: String, token: String, newPassword: String) {
        viewModelScope.launch {
            runCatching { network.api.resetPassword(mapOf("email" to email, "resetToken" to token, "newPassword" to newPassword)) }
                .onSuccess { showStatus("Password reset successfully. You may now sign in.") }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            runCatching { network.api.changePassword(mapOf("currentPassword" to currentPassword, "newPassword" to newPassword)) }
                .onSuccess {
                    _uiState.update { state -> state.copy(currentUser = state.currentUser?.copy(mustChangePassword = false)) }
                    showStatus("Password updated.")
                }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun logout() {
        viewModelScope.launch {
            runCatching { network.api.logout() }
            cleanupSession()
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            runCatching { network.api.deleteAccount() }
                .onSuccess { cleanupSession() }
                .onFailure { showError(extractError(it)) }
        }
    }

    private suspend fun cleanupSession() {
        heartbeatJob?.cancel()
        minecraftLan.stop()
        wireGuard.disconnect()
        network.disconnectWebSocket()
        network.authToken = ""
        prefs.clearToken()
        _uiState.value = KabootarUiState(isBootstrapping = false, serverHealthOk = _uiState.value.serverHealthOk)
    }

    private fun onAuthenticatedSetup() {
        refreshAllData()
        connectRealtimeHub()
    }

    fun refreshAllData() {
        viewModelScope.launch {
            runCatching { network.api.getRooms("public") }.onSuccess { r -> _uiState.update { it.copy(publicRooms = r.rooms) } }
            runCatching { network.api.getRooms("mine") }.onSuccess { r -> _uiState.update { it.copy(myRooms = r.rooms) } }
            runCatching { network.api.getFriends() }.onSuccess { f ->
                _uiState.update { it.copy(friends = f.friends, incomingRequests = f.incomingRequests, blockedUsers = f.blockedUsers) }
            }
            runCatching { network.api.getNotifications() }.onSuccess { n ->
                _uiState.update { it.copy(notifications = n.notifications, unreadNotificationCount = n.unreadCount) }
            }
            runCatching { network.api.getAiPresets() }.onSuccess { p -> _uiState.update { it.copy(aiPresets = p.presets) } }
            loadChatMessages()
        }
    }

    private fun connectRealtimeHub() {
        network.connectWebSocket(
            onEvent = { event, data, roomId ->
                when (event) {
                    "account_banned" -> {
                        val reason = data?.optString("reason") ?: "Account banned by administrator"
                        viewModelScope.launch {
                            notifier.postNotification(KabootarNotificationManager.CHANNEL_ADMIN, "Account Restricted", reason)
                            cleanupSession()
                            _uiState.update { it.copy(banBannerMessage = reason) }
                        }
                    }
                    "chat_message", "chat_message_edited", "chat_message_deleted" -> {
                        loadChatMessages()
                        if (event == "chat_message" && data?.optBoolean("is_ai") == true && settingsState.value.notifyChat) {
                            notifier.postNotification(
                                KabootarNotificationManager.CHANNEL_CHAT,
                                "@mili replied",
                                data.optString("content").take(120),
                            )
                        }
                    }
                    "vpn_mesh_updated", "minecraft_sessions_updated", "room_member_joined", "room_member_left", "room_updated" -> {
                        val selectedId = _uiState.value.selectedRoomDetail?.room?.id
                        if (selectedId != null && (roomId == null || roomId == selectedId)) {
                            openRoomDetail(selectedId, autoConnectIfEnabled = false)
                        }
                        if (event == "vpn_mesh_updated" && vpnStatus.value.isConnected && vpnStatus.value.activeRoomId == selectedId) {
                            viewModelScope.launch { syncWireGuardPeersForActiveRoom() }
                        }
                    }
                    "presence_update" -> refreshFriends()
                    "notification" -> {
                        val title = data?.optString("title") ?: "Kabootar Konect"
                        val body = data?.optString("body") ?: ""
                        val type = data?.optString("type") ?: ""
                        val shouldNotify = when (type) {
                            "friend_request", "friend_accepted" -> settingsState.value.notifyFriendRequests
                            "room_invite" -> settingsState.value.notifyRoomInvites
                            else -> settingsState.value.notifyChat
                        }
                        if (shouldNotify) {
                            notifier.postNotification(KabootarNotificationManager.CHANNEL_SOCIAL, title, body)
                        }
                        refreshNotifications()
                    }
                }
            },
            onClosed = {
                // Reconnect automatically while authenticated
                viewModelScope.launch {
                    delay(4000)
                    if (_uiState.value.currentUser != null && network.authToken.isNotBlank()) {
                        connectRealtimeHub()
                    }
                }
            },
        )
    }

    fun searchPublicRooms(query: String, game: String, category: String) {
        viewModelScope.launch {
            runCatching { network.api.getRooms("public", query, game, category) }
                .onSuccess { res -> _uiState.update { it.copy(publicRooms = res.rooms) } }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun createRoom(name: String, description: String, category: String, maxPlayers: Int, isPublic: Boolean, password: String?, aiPresetKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching {
                network.api.createRoom(
                    mapOf(
                        "name" to name,
                        "description" to description,
                        "category" to category,
                        "gameType" to "Minecraft",
                        "maxPlayers" to maxPlayers,
                        "isPublic" to isPublic,
                        "password" to password?.takeIf { it.isNotBlank() },
                        "aiPresetKey" to aiPresetKey,
                    ),
                )
            }.onSuccess { created ->
                _uiState.update { it.copy(isLoading = false) }
                prefs.recordRecentRoom(created.id)
                refreshAllData()
                openRoomDetail(created.id, autoConnectIfEnabled = settingsState.value.vpnAutoConnect)
                showStatus("Room ${created.name} created (Code: ${created.code})")
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showError(extractError(err))
            }
        }
    }

    fun joinRoom(roomIdOrCode: String, password: String? = null, onJoined: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching {
                network.api.joinRoom(mapOf("roomIdOrCode" to roomIdOrCode.trim(), "password" to password?.takeIf { it.isNotBlank() }))
            }.onSuccess { resp ->
                _uiState.update { it.copy(isLoading = false) }
                prefs.recordRecentRoom(resp.roomId)
                refreshAllData()
                openRoomDetail(resp.roomId, autoConnectIfEnabled = settingsState.value.vpnAutoConnect)
                onJoined(resp.roomId)
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false) }
                showError(extractError(err))
            }
        }
    }

    fun openRoomDetail(roomId: String, autoConnectIfEnabled: Boolean = false) {
        viewModelScope.launch {
            runCatching { network.api.getRoomDetail(roomId) }
                .onSuccess { detail ->
                    _uiState.update { it.copy(selectedRoomDetail = detail, activeChatRoomId = roomId) }
                    prefs.recordRecentRoom(roomId)
                    network.sendWsFrame(JSONObject().put("type", "subscribe_room").put("roomId", roomId))
                    if (detail.room.isMember) {
                        runCatching { network.api.getVpnMesh(roomId) }.onSuccess { mesh ->
                            _uiState.update { it.copy(activeVpnMesh = mesh) }
                        }
                        if (autoConnectIfEnabled && !vpnStatus.value.isConnected) {
                            connectVpnToRoom(roomId)
                        }
                    }
                }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun prepareVpnIntent(): Intent? = wireGuard.prepareVpnIntent()

    fun setPendingVpnRoom(roomId: String) {
        pendingVpnRoomId = roomId
    }

    fun onVpnPermissionResult(granted: Boolean) {
        val roomId = pendingVpnRoomId ?: _uiState.value.selectedRoomDetail?.room?.id ?: _uiState.value.myRooms.firstOrNull()?.id
        if (granted && roomId != null) {
            connectVpnToRoom(roomId)
        } else if (!granted) {
            showError("VPN permission was denied. Grant Android VPN permission to activate Kabootar Virtual LAN.")
        }
    }

    fun connectVpnToRoom(roomId: String) {
        viewModelScope.launch {
            val initialMesh = runCatching { network.api.getVpnMesh(roomId) }.getOrNull()
            if (initialMesh == null) {
                showError("Join the room first before connecting Virtual LAN.")
                return@launch
            }
            val discoveredEp = wireGuard.discoverPublicEndpoint(initialMesh.relayEndpoint)
            val latencyMs = wireGuard.measureEndpointLatency(initialMesh.relayEndpoint)
            val preferRelay = settingsState.value.preferRelay || discoveredEp == null

            val updatedMesh = runCatching {
                network.api.updateVpnEndpoint(
                    roomId,
                    mapOf(
                        "wgPublicKey" to wireGuard.publicKeyBase64,
                        "publicEndpoint" to discoveredEp,
                        "relayOnly" to preferRelay,
                        "vpnConnected" to true,
                        "latencyMs" to latencyMs,
                    ),
                )
            }.getOrElse {
                showError(extractError(it))
                return@launch
            }

            _uiState.update { it.copy(activeVpnMesh = updatedMesh) }

            val result = wireGuard.connectToMesh(updatedMesh, preferRelay, discoveredEp, latencyMs)
            result.onSuccess { status ->
                if (settingsState.value.notifyVpnStatus) {
                    notifier.postNotification(
                        KabootarNotificationManager.CHANNEL_VPN,
                        "Kabootar Virtual LAN Connected",
                        "${updatedMesh.roomName} • Virtual IP ${status.virtualIp}",
                    )
                }
                startVpnHeartbeatAndMinecraftBridge(roomId)
                openRoomDetail(roomId, autoConnectIfEnabled = false)
            }.onFailure { err ->
                showError(err.message ?: "Unable to start WireGuard tunnel")
            }
        }
    }

    private suspend fun syncWireGuardPeersForActiveRoom() {
        val roomId = vpnStatus.value.activeRoomId ?: return
        val mesh = runCatching { network.api.getVpnMesh(roomId) }.getOrNull() ?: return
        _uiState.update { it.copy(activeVpnMesh = mesh) }
        val discoveredEp = vpnStatus.value.publicEndpoint
        wireGuard.connectToMesh(mesh, settingsState.value.preferRelay, discoveredEp, vpnStatus.value.latencyMs)
    }

    private fun startVpnHeartbeatAndMinecraftBridge(roomId: String) {
        heartbeatJob?.cancel()
        minecraftLan.startLanDiscoveryAndBridge(
            scope = viewModelScope,
            remoteSessionsProvider = { _uiState.value.selectedRoomDetail?.minecraftSessions ?: emptyList() },
            onLocalWorldDetected = { found ->
                _uiState.update { it.copy(localMinecraftDiscovery = found) }
                viewModelScope.launch {
                    runCatching {
                        network.api.hostMinecraftWorld(
                            roomId,
                            mapOf(
                                "worldName" to found.worldName,
                                "edition" to found.edition,
                                "port" to found.port,
                                "playerCount" to 1,
                                "maxPlayers" to (_uiState.value.selectedRoomDetail?.room?.maxPlayers ?: 8),
                            ),
                        )
                    }
                }
            },
        )

        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                delay(8000)
                wireGuard.refreshTrafficStats()
                val mesh = _uiState.value.activeVpnMesh
                if (mesh != null) {
                    val latency = wireGuard.measureEndpointLatency(mesh.relayEndpoint)
                    if (latency != null) {
                        network.sendWsFrame(
                            JSONObject().put("type", "vpn_heartbeat").put("roomId", roomId).put("latencyMs", latency),
                        )
                    }
                    if (!wireGuard.status.value.isConnected && settingsState.value.vpnAutoReconnect) {
                        connectVpnToRoom(roomId)
                    }
                }
            }
        }
    }

    fun disconnectVpn() {
        viewModelScope.launch {
            val roomId = vpnStatus.value.activeRoomId
            heartbeatJob?.cancel()
            minecraftLan.stop()
            wireGuard.disconnect()
            if (roomId != null) {
                runCatching { network.api.disconnectVpn(roomId) }
                openRoomDetail(roomId, autoConnectIfEnabled = false)
            }
            if (settingsState.value.notifyVpnStatus) {
                notifier.postNotification(
                    KabootarNotificationManager.CHANNEL_VPN,
                    "Kabootar Virtual LAN Disconnected",
                    "Virtual network tunnel closed.",
                )
            }
        }
    }

    fun hostMinecraftWorld(roomId: String, worldName: String, edition: String, port: Int, playerCount: Int, maxPlayers: Int) {
        viewModelScope.launch {
            runCatching {
                network.api.hostMinecraftWorld(
                    roomId,
                    mapOf(
                        "worldName" to worldName,
                        "edition" to edition,
                        "port" to port,
                        "playerCount" to playerCount,
                        "maxPlayers" to maxPlayers,
                    ),
                )
            }.onSuccess {
                showStatus("Hosting $edition world '$worldName' on port $port")
                openRoomDetail(roomId)
            }.onFailure { showError(extractError(it)) }
        }
    }

    fun stopMinecraftHost(roomId: String, edition: String) {
        viewModelScope.launch {
            runCatching { network.api.stopMinecraftHost(roomId, edition) }
                .onSuccess { openRoomDetail(roomId) }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun leaveRoom(roomId: String, onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            if (vpnStatus.value.activeRoomId == roomId) disconnectVpn()
            runCatching { network.api.leaveRoom(roomId) }
                .onSuccess {
                    _uiState.update { it.copy(selectedRoomDetail = null) }
                    refreshAllData()
                    onLeft()
                }.onFailure { showError(extractError(it)) }
        }
    }

    fun updateRoomSettings(roomId: String, name: String, description: String, isPublic: Boolean, aiPresetKey: String) {
        viewModelScope.launch {
            runCatching {
                network.api.updateRoom(
                    roomId,
                    mapOf("name" to name, "description" to description, "isPublic" to isPublic, "aiPresetKey" to aiPresetKey),
                )
            }.onSuccess {
                showStatus("Room settings saved.")
                openRoomDetail(roomId)
            }.onFailure { showError(extractError(it)) }
        }
    }

    fun kickMember(roomId: String, userId: String) {
        viewModelScope.launch {
            runCatching { network.api.kickMember(roomId, userId) }
                .onSuccess { openRoomDetail(roomId) }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun inviteFriendToRoom(roomId: String, friendId: String) {
        viewModelScope.launch {
            runCatching { network.api.inviteToRoom(roomId, mapOf("recipientId" to friendId)) }
                .onSuccess { showStatus("Room invite sent!") }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun deleteRoom(roomId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            if (vpnStatus.value.activeRoomId == roomId) disconnectVpn()
            runCatching { network.api.deleteRoom(roomId) }
                .onSuccess {
                    _uiState.update { it.copy(selectedRoomDetail = null) }
                    refreshAllData()
                    onDeleted()
                }.onFailure { showError(extractError(it)) }
        }
    }

    // Friends
    fun refreshFriends() {
        viewModelScope.launch {
            runCatching { network.api.getFriends() }
                .onSuccess { f ->
                    _uiState.update { it.copy(friends = f.friends, incomingRequests = f.incomingRequests, blockedUsers = f.blockedUsers) }
                }
        }
    }

    fun searchUsers(query: String) {
        viewModelScope.launch {
            if (query.trim().length < 2) {
                _uiState.update { it.copy(userSearchResults = emptyList()) }
                return@launch
            }
            runCatching { network.api.searchUsers(query.trim()) }
                .onSuccess { res -> _uiState.update { it.copy(userSearchResults = res.users) } }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun sendFriendRequest(usernameOrId: String, byId: Boolean = false) {
        viewModelScope.launch {
            val payload = if (byId) mapOf("targetUserId" to usernameOrId) else mapOf("username" to usernameOrId.trim())
            runCatching { network.api.sendFriendRequest(payload) }
                .onSuccess { showStatus("Friend request sent.") }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun respondFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            runCatching { network.api.respondFriendRequest(requestId, mapOf("action" to if (accept) "accept" else "reject")) }
                .onSuccess { refreshFriends() }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun removeFriend(userId: String) {
        viewModelScope.launch {
            runCatching { network.api.removeFriend(userId) }.onSuccess { refreshFriends() }
        }
    }

    fun blockUser(userId: String) {
        viewModelScope.launch {
            runCatching { network.api.blockUser(userId) }.onSuccess {
                refreshFriends()
                loadChatMessages()
                showStatus("User blocked.")
            }
        }
    }

    fun unblockUser(userId: String) {
        viewModelScope.launch {
            runCatching { network.api.unblockUser(userId) }.onSuccess { refreshFriends() }
        }
    }

    fun inspectUserProfile(userId: String) {
        viewModelScope.launch {
            runCatching { network.api.getUserPublicProfile(userId) }
                .onSuccess { profile -> _uiState.update { it.copy(inspectedProfile = profile) } }
        }
    }

    fun clearInspectedProfile() {
        _uiState.update { it.copy(inspectedProfile = null) }
    }

    // Chat & @mili
    fun selectChatTab(tab: ChatChannelTab, roomId: String? = null, dmPeer: FriendDto? = null) {
        _uiState.update {
            it.copy(
                activeChatTab = tab,
                activeChatRoomId = roomId ?: it.activeChatRoomId ?: it.myRooms.firstOrNull()?.id,
                activeDmPeer = dmPeer ?: it.activeDmPeer,
            )
        }
        loadChatMessages()
    }

    fun loadChatMessages() {
        viewModelScope.launch {
            val st = _uiState.value
            val (channelType, roomId, peerId) = when (st.activeChatTab) {
                ChatChannelTab.GLOBAL, ChatChannelTab.MILI_AI -> Triple("global", null, null)
                ChatChannelTab.ROOM -> Triple("room", st.activeChatRoomId ?: st.myRooms.firstOrNull()?.id, null)
                ChatChannelTab.DM -> Triple("dm", null, st.activeDmPeer?.userId)
            }
            if (channelType == "room" && roomId == null) {
                _uiState.update { it.copy(chatMessages = emptyList()) }
                return@launch
            }
            if (channelType == "dm" && peerId == null) {
                _uiState.update { it.copy(chatMessages = emptyList()) }
                return@launch
            }
            runCatching { network.api.getMessages(channelType, roomId, peerId) }
                .onSuccess { res -> _uiState.update { it.copy(chatMessages = res.messages) } }
        }
    }

    fun sendChatMessage(content: String, replyToId: String? = null) {
        viewModelScope.launch {
            val st = _uiState.value
            val forceAi = st.activeChatTab == ChatChannelTab.MILI_AI
            val channelType = when (st.activeChatTab) {
                ChatChannelTab.ROOM -> "room"
                ChatChannelTab.DM -> "dm"
                else -> "global"
            }
            val roomId = if (channelType == "room") (st.activeChatRoomId ?: st.myRooms.firstOrNull()?.id) else null
            val recipientId = if (channelType == "dm") st.activeDmPeer?.userId else null

            runCatching {
                network.api.sendMessage(
                    mapOf(
                        "channelType" to channelType,
                        "roomId" to roomId,
                        "recipientId" to recipientId,
                        "replyToId" to replyToId,
                        "content" to if (forceAi && !content.contains("@mili", ignoreCase = true)) "@mili $content" else content,
                        "forceAi" to forceAi,
                    ),
                )
            }.onSuccess { resp ->
                if (!resp.aiError.isNullOrBlank()) {
                    showError(resp.aiError)
                }
                loadChatMessages()
            }.onFailure { showError(extractError(it)) }
        }
    }

    fun editChatMessage(messageId: String, content: String) {
        viewModelScope.launch {
            runCatching { network.api.editMessage(messageId, mapOf("content" to content)) }
                .onSuccess { loadChatMessages() }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun deleteChatMessage(messageId: String) {
        viewModelScope.launch {
            runCatching { network.api.deleteMessage(messageId) }
                .onSuccess { loadChatMessages() }
                .onFailure { showError(extractError(it)) }
        }
    }

    fun reportChatMessage(messageId: String, reason: String) {
        viewModelScope.launch {
            runCatching { network.api.reportMessage(messageId, mapOf("reason" to reason)) }
                .onSuccess { showStatus("Report submitted to administrators.") }
                .onFailure { showError(extractError(it)) }
        }
    }

    // Profile & Settings
    fun updateProfileDetails(bio: String, activity: String, visibility: String, showOnline: Boolean) {
        viewModelScope.launch {
            runCatching {
                network.api.updateProfile(
                    mapOf(
                        "bio" to bio,
                        "currentActivity" to activity,
                        "privacyProfileVisibility" to visibility,
                        "privacyOnlineStatus" to showOnline,
                    ),
                )
            }.onSuccess { updated ->
                _uiState.update { it.copy(currentUser = updated) }
                showStatus("Profile settings updated.")
            }.onFailure { showError(extractError(it)) }
        }
    }

    fun updateProfilePhotoFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read image")
                val capped = if (bytes.size > 90_000) bytes.copyOf(90_000) else bytes
                val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(capped, Base64.NO_WRAP)
                network.api.updateProfile(mapOf("avatarUrl" to dataUri))
            }.onSuccess { updated ->
                _uiState.update { it.copy(currentUser = updated) }
                showStatus("Profile picture updated.")
            }.onFailure { showError("Failed to upload avatar: ${extractError(it)}") }
        }
    }

    fun refreshNotifications() {
        viewModelScope.launch {
            runCatching { network.api.getNotifications() }.onSuccess { n ->
                _uiState.update { it.copy(notifications = n.notifications, unreadNotificationCount = n.unreadCount) }
            }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            runCatching { network.api.markAllNotificationsRead() }.onSuccess { refreshNotifications() }
        }
    }

    fun updateAppearance(darkTheme: Boolean, accentMode: String) {
        viewModelScope.launch { prefs.updateAppearance(darkTheme, accentMode) }
    }

    fun updateNetworkSettings(autoConnect: Boolean, autoReconnect: Boolean, preferRelay: Boolean, showLatency: Boolean) {
        viewModelScope.launch { prefs.updateNetworkPrefs(autoConnect, autoReconnect, preferRelay, showLatency) }
    }

    fun updateNotificationSettings(friends: Boolean, invites: Boolean, chat: Boolean, vpn: Boolean) {
        viewModelScope.launch { prefs.updateNotificationPrefs(friends, invites, chat, vpn) }
    }

    fun notifyUserMessage(msg: String) {
        showStatus(msg)
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun showError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }

    private fun showStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun extractError(t: Throwable): String {
        if (t is HttpException) {
            val raw = runCatching { t.response()?.errorBody()?.string() }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                if (!parsed.isNullOrBlank()) return parsed
            }
            return "Server returned HTTP ${t.code()}"
        }
        if (t is IOException) {
            return "Cannot reach server (${network.baseUrl}). Verify backend is running or adjust Server URL."
        }
        return t.message ?: "Unexpected error"
    }

    override fun onCleared() {
        heartbeatJob?.cancel()
        minecraftLan.stop()
        network.disconnectWebSocket()
        super.onCleared()
    }
}
