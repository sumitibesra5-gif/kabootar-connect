package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val token: String,
    val user: UserProfileDto,
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
    val id: String,
    val username: String,
    val email: String = "",
    val role: String = "user",
    val mustChangePassword: Boolean = false,
    val avatarUrl: String? = null,
    val bio: String = "",
    val isOnline: Boolean = false,
    val currentActivity: String = "",
    val privacyProfileVisibility: String = "public",
    val privacyOnlineStatus: Boolean = true,
    val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class PublicProfileResponse(
    val id: String,
    val username: String,
    val avatarUrl: String? = null,
    val bio: String = "",
    val isOnline: Boolean = false,
    val currentActivity: String = "",
    val createdAt: String = "",
    val friendCount: Int = 0,
    val isPrivate: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class RoomDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String = "",
    val category: String = "Survival",
    val gameType: String = "Minecraft",
    val ownerId: String = "",
    val ownerUsername: String = "",
    val maxPlayers: Int = 8,
    val isPublic: Boolean = true,
    val hasPassword: Boolean = false,
    val subnetCidr: String = "",
    val aiPresetKey: String = "friendly_assistant",
    val memberCount: Int = 0,
    val onlineVpnCount: Int = 0,
    val isMember: Boolean = false,
    val virtualIp: String? = null,
    val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class RoomsResponse(val rooms: List<RoomDto>)

@JsonClass(generateAdapter = true)
data class JoinRoomResponse(
    val roomId: String,
    val virtualIp: String = "",
    val subnetCidr: String = "",
)

@JsonClass(generateAdapter = true)
data class RoomMemberDto(
    val userId: String,
    val username: String,
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val role: String = "member",
    val virtualIp: String? = null,
    val vpnConnected: Boolean = false,
    val latencyMs: Int? = null,
    val joinedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class MinecraftSessionDto(
    val id: String,
    @Json(name = "room_id") val roomId: String = "",
    @Json(name = "host_user_id") val hostUserId: String = "",
    @Json(name = "host_username") val hostUsername: String,
    @Json(name = "world_name") val worldName: String,
    val edition: String,
    @Json(name = "host_virtual_ip") val hostVirtualIp: String,
    val port: Int,
    @Json(name = "player_count") val playerCount: Int = 1,
    @Json(name = "max_players") val maxPlayers: Int = 8,
    @Json(name = "is_active") val isActive: Boolean = true,
    @Json(name = "latency_ms") val latencyMs: Int? = null,
)

@JsonClass(generateAdapter = true)
data class RoomDetailResponse(
    val room: RoomDto,
    val members: List<RoomMemberDto>,
    val minecraftSessions: List<MinecraftSessionDto>,
)

@JsonClass(generateAdapter = true)
data class MinecraftSessionsResponse(val sessions: List<MinecraftSessionDto>)

@JsonClass(generateAdapter = true)
data class VpnPeerDto(
    val userId: String,
    val username: String,
    val virtualIp: String,
    val wgPublicKey: String? = null,
    val publicEndpoint: String? = null,
    val peerTagHex: String = "",
    val relayOnly: Boolean = false,
    val vpnConnected: Boolean = false,
    val latencyMs: Int? = null,
)

@JsonClass(generateAdapter = true)
data class VpnMeshResponse(
    val roomId: String,
    val roomName: String,
    val subnetCidr: String,
    val relayEndpoint: String,
    val roomTagHex: String = "",
    val self: VpnPeerDto,
    val peers: List<VpnPeerDto>,
)

@JsonClass(generateAdapter = true)
data class FriendDto(
    val friendshipId: String = "",
    val userId: String,
    val username: String,
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val currentActivity: String = "",
    val activePublicRoomId: String? = null,
)

@JsonClass(generateAdapter = true)
data class FriendRequestDto(
    @Json(name = "request_id") val requestId: String,
    @Json(name = "user_id") val userId: String,
    val username: String,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
    @Json(name = "created_at") val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class BlockedUserDto(
    @Json(name = "user_id") val userId: String,
    val username: String,
)

@JsonClass(generateAdapter = true)
data class FriendsListResponse(
    val friends: List<FriendDto>,
    val incomingRequests: List<FriendRequestDto>,
    val blockedUsers: List<BlockedUserDto>,
)

@JsonClass(generateAdapter = true)
data class UserSearchDto(
    val userId: String,
    val username: String,
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val bio: String = "",
)

@JsonClass(generateAdapter = true)
data class UserSearchResponse(val users: List<UserSearchDto>)

@JsonClass(generateAdapter = true)
data class ChatMessageDto(
    val id: String,
    @Json(name = "channel_type") val channelType: String = "global",
    @Json(name = "room_id") val roomId: String? = null,
    @Json(name = "recipient_id") val recipientId: String? = null,
    @Json(name = "sender_id") val senderId: String? = null,
    @Json(name = "sender_username") val senderUsername: String = "",
    @Json(name = "is_ai") val isAi: Boolean = false,
    @Json(name = "reply_to_id") val replyToId: String? = null,
    val content: String = "",
    @Json(name = "edited_at") val editedAt: String? = null,
    @Json(name = "created_at") val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class ChatMessagesResponse(val messages: List<ChatMessageDto>)

@JsonClass(generateAdapter = true)
data class SendMessageResponse(
    val message: ChatMessageDto,
    val aiMessage: ChatMessageDto? = null,
    val aiError: String? = null,
)

@JsonClass(generateAdapter = true)
data class NotificationDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    @Json(name = "is_read") val isRead: Boolean = false,
    @Json(name = "created_at") val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class NotificationsResponse(
    val notifications: List<NotificationDto>,
    val unreadCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class AiPresetDto(
    val key: String,
    val label: String,
    val personality: String = "",
)

@JsonClass(generateAdapter = true)
data class AiPresetsResponse(val presets: List<AiPresetDto>)

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String,
    val service: String = "",
    val version: String = "",
)
