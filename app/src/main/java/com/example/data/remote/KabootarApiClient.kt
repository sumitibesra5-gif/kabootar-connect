package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface KabootarApiService {
    @GET("api/v1/health")
    suspend fun health(): HealthResponse

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: Map<String, @JvmSuppressWildcards Any>): AuthResponse

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: Map<String, @JvmSuppressWildcards Any>): AuthResponse

    @POST("api/v1/auth/logout")
    suspend fun logout(): Map<String, Boolean>

    @GET("api/v1/auth/me")
    suspend fun me(): UserProfileDto

    @POST("api/v1/auth/change-password")
    suspend fun changePassword(@Body body: Map<String, String>): Map<String, Any>

    @POST("api/v1/auth/forgot-password")
    suspend fun forgotPassword(@Body body: Map<String, String>): Map<String, Any>

    @POST("api/v1/auth/reset-password")
    suspend fun resetPassword(@Body body: Map<String, String>): Map<String, Any>

    @PATCH("api/v1/auth/profile")
    suspend fun updateProfile(@Body body: Map<String, @JvmSuppressWildcards Any?>): UserProfileDto

    @DELETE("api/v1/auth/account")
    suspend fun deleteAccount(): Map<String, Boolean>

    @GET("api/v1/rooms")
    suspend fun getRooms(
        @Query("scope") scope: String = "public",
        @Query("search") search: String = "",
        @Query("game") game: String = "",
        @Query("category") category: String = "",
    ): RoomsResponse

    @POST("api/v1/rooms")
    suspend fun createRoom(@Body body: Map<String, @JvmSuppressWildcards Any?>): RoomDto

    @POST("api/v1/rooms/join")
    suspend fun joinRoom(@Body body: Map<String, @JvmSuppressWildcards Any?>): JoinRoomResponse

    @GET("api/v1/rooms/{roomId}")
    suspend fun getRoomDetail(@Path("roomId") roomId: String): RoomDetailResponse

    @POST("api/v1/rooms/{roomId}/leave")
    suspend fun leaveRoom(@Path("roomId") roomId: String): Map<String, Boolean>

    @PATCH("api/v1/rooms/{roomId}")
    suspend fun updateRoom(@Path("roomId") roomId: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any>

    @POST("api/v1/rooms/{roomId}/kick/{userId}")
    suspend fun kickMember(@Path("roomId") roomId: String, @Path("userId") userId: String): Map<String, Boolean>

    @POST("api/v1/rooms/{roomId}/invite")
    suspend fun inviteToRoom(@Path("roomId") roomId: String, @Body body: Map<String, String>): Map<String, Boolean>

    @DELETE("api/v1/rooms/{roomId}")
    suspend fun deleteRoom(@Path("roomId") roomId: String): Map<String, Boolean>

    @GET("api/v1/vpn/rooms/{roomId}/mesh")
    suspend fun getVpnMesh(@Path("roomId") roomId: String): VpnMeshResponse

    @POST("api/v1/vpn/rooms/{roomId}/endpoint")
    suspend fun updateVpnEndpoint(@Path("roomId") roomId: String, @Body body: Map<String, @JvmSuppressWildcards Any?>): VpnMeshResponse

    @POST("api/v1/vpn/rooms/{roomId}/disconnect")
    suspend fun disconnectVpn(@Path("roomId") roomId: String): Map<String, Boolean>

    @GET("api/v1/minecraft/rooms/{roomId}/sessions")
    suspend fun getMinecraftSessions(@Path("roomId") roomId: String): MinecraftSessionsResponse

    @POST("api/v1/minecraft/rooms/{roomId}/host")
    suspend fun hostMinecraftWorld(@Path("roomId") roomId: String, @Body body: Map<String, @JvmSuppressWildcards Any>): Map<String, Any>

    @DELETE("api/v1/minecraft/rooms/{roomId}/host/{edition}")
    suspend fun stopMinecraftHost(@Path("roomId") roomId: String, @Path("edition") edition: String): Map<String, Boolean>

    @GET("api/v1/friends")
    suspend fun getFriends(): FriendsListResponse

    @GET("api/v1/friends/search")
    suspend fun searchUsers(@Query("q") query: String): UserSearchResponse

    @POST("api/v1/friends/request")
    suspend fun sendFriendRequest(@Body body: Map<String, String>): Map<String, String>

    @POST("api/v1/friends/requests/{requestId}/respond")
    suspend fun respondFriendRequest(@Path("requestId") requestId: String, @Body body: Map<String, String>): Map<String, Any>

    @DELETE("api/v1/friends/{userId}")
    suspend fun removeFriend(@Path("userId") userId: String): Map<String, Boolean>

    @POST("api/v1/friends/block/{userId}")
    suspend fun blockUser(@Path("userId") userId: String): Map<String, Boolean>

    @DELETE("api/v1/friends/block/{userId}")
    suspend fun unblockUser(@Path("userId") userId: String): Map<String, Boolean>

    @GET("api/v1/chat/messages")
    suspend fun getMessages(
        @Query("channelType") channelType: String,
        @Query("roomId") roomId: String? = null,
        @Query("peerUserId") peerUserId: String? = null,
    ): ChatMessagesResponse

    @POST("api/v1/chat/messages")
    suspend fun sendMessage(@Body body: Map<String, @JvmSuppressWildcards Any?>): SendMessageResponse

    @PATCH("api/v1/chat/messages/{messageId}")
    suspend fun editMessage(@Path("messageId") messageId: String, @Body body: Map<String, String>): Map<String, Any>

    @DELETE("api/v1/chat/messages/{messageId}")
    suspend fun deleteMessage(@Path("messageId") messageId: String): Map<String, Boolean>

    @POST("api/v1/chat/messages/{messageId}/report")
    suspend fun reportMessage(@Path("messageId") messageId: String, @Body body: Map<String, String>): Map<String, Boolean>

    @GET("api/v1/notifications")
    suspend fun getNotifications(): NotificationsResponse

    @POST("api/v1/notifications/read-all")
    suspend fun markAllNotificationsRead(): Map<String, Boolean>

    @GET("api/v1/users/ai-presets")
    suspend fun getAiPresets(): AiPresetsResponse

    @GET("api/v1/users/{userId}/profile")
    suspend fun getUserPublicProfile(@Path("userId") userId: String): PublicProfileResponse
}

class KabootarNetworkClient {
    @Volatile var baseUrl: String = "http://10.0.2.2:4000"
    @Volatile var authToken: String = ""

    private var activeWebSocket: WebSocket? = null

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val dynamicBaseUrlInterceptor = Interceptor { chain ->
        val original = chain.request()
        val parsedTarget = baseUrl.trimEnd('/').toHttpUrlOrNull()
        val newRequest = if (parsedTarget != null) {
            val baseSegments = parsedTarget.encodedPathSegments.filter { it.isNotEmpty() }
            val reqSegments = original.url.encodedPathSegments.filter { it.isNotEmpty() }
            val builder = original.url.newBuilder()
                .scheme(parsedTarget.scheme)
                .host(parsedTarget.host)
                .port(parsedTarget.port)
            if (baseSegments.isNotEmpty()) {
                builder.encodedPath("/" + (baseSegments + reqSegments).joinToString("/"))
            }
            original.newBuilder().url(builder.build()).build()
        } else {
            original
        }
        chain.proceed(newRequest)
    }

    private val authInterceptor = Interceptor { chain ->
        val builder = chain.request().newBuilder()
        val token = authToken
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        chain.proceed(builder.build())
    }

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(dynamicBaseUrlInterceptor)
        .addInterceptor(authInterceptor)
        .build()

    val api: KabootarApiService = Retrofit.Builder()
        .baseUrl("http://10.0.2.2:4000/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(KabootarApiService::class.java)

    fun connectWebSocket(
        onEvent: (event: String, data: JSONObject?, roomId: String?) -> Unit,
        onClosed: (reason: String) -> Unit,
    ) {
        disconnectWebSocket()
        if (authToken.isBlank()) return
        val wsUrl = baseUrl.trimEnd('/')
            .replace("https://", "wss://")
            .replace("http://", "ws://") + "/ws?token=${authToken}"

        val req = Request.Builder().url(wsUrl).build()
        activeWebSocket = okHttp.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    val ev = json.optString("event")
                    val data = json.optJSONObject("data")
                    val roomId = json.optString("roomId").ifBlank { null }
                    onEvent(ev, data, roomId)
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onClosed(t.message ?: "WebSocket connection closed")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onClosed(reason.ifBlank { "Closed ($code)" })
            }
        })
    }

    fun sendWsFrame(payload: JSONObject) {
        activeWebSocket?.send(payload.toString())
    }

    fun disconnectWebSocket() {
        activeWebSocket?.close(1000, "Client disconnect")
        activeWebSocket = null
    }
}
