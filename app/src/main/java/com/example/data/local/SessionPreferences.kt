package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kabootar_konect_prefs")

data class AppSettingsState(
    val authToken: String = "",
    val serverUrl: String = BuildConfig.KABOOTAR_BACKEND_URL.ifBlank { "http://10.0.2.2:4000" },
    val darkTheme: Boolean = true,
    val accentMode: String = "blue",
    val vpnAutoConnect: Boolean = true,
    val vpnAutoReconnect: Boolean = true,
    val preferRelay: Boolean = false,
    val showLatency: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyRoomInvites: Boolean = true,
    val notifyChat: Boolean = true,
    val notifyVpnStatus: Boolean = true,
    val recentRoomIds: List<String> = emptyList(),
)

class SessionPreferences(private val context: Context) {
    private object Keys {
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val SERVER_URL = stringPreferencesKey("server_url")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_MODE = stringPreferencesKey("accent_mode")
        val VPN_AUTO_CONNECT = booleanPreferencesKey("vpn_auto_connect")
        val VPN_AUTO_RECONNECT = booleanPreferencesKey("vpn_auto_reconnect")
        val PREFER_RELAY = booleanPreferencesKey("prefer_relay")
        val SHOW_LATENCY = booleanPreferencesKey("show_latency")
        val NOTIFY_FRIENDS = booleanPreferencesKey("notify_friends")
        val NOTIFY_INVITES = booleanPreferencesKey("notify_invites")
        val NOTIFY_CHAT = booleanPreferencesKey("notify_chat")
        val NOTIFY_VPN = booleanPreferencesKey("notify_vpn")
        val RECENT_ROOMS = stringPreferencesKey("recent_rooms")
    }

    val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
        AppSettingsState(
            authToken = prefs[Keys.AUTH_TOKEN] ?: "",
            serverUrl = prefs[Keys.SERVER_URL]?.takeIf { it.isNotBlank() }
                ?: BuildConfig.KABOOTAR_BACKEND_URL.ifBlank { "http://10.0.2.2:4000" },
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            accentMode = prefs[Keys.ACCENT_MODE] ?: "blue",
            vpnAutoConnect = prefs[Keys.VPN_AUTO_CONNECT] ?: true,
            vpnAutoReconnect = prefs[Keys.VPN_AUTO_RECONNECT] ?: true,
            preferRelay = prefs[Keys.PREFER_RELAY] ?: false,
            showLatency = prefs[Keys.SHOW_LATENCY] ?: true,
            notifyFriendRequests = prefs[Keys.NOTIFY_FRIENDS] ?: true,
            notifyRoomInvites = prefs[Keys.NOTIFY_INVITES] ?: true,
            notifyChat = prefs[Keys.NOTIFY_CHAT] ?: true,
            notifyVpnStatus = prefs[Keys.NOTIFY_VPN] ?: true,
            recentRoomIds = (prefs[Keys.RECENT_ROOMS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
        )
    }

    suspend fun saveToken(token: String) {
        context.dataStore.edit { it[Keys.AUTH_TOKEN] = token }
    }

    suspend fun clearToken() {
        context.dataStore.edit { it.remove(Keys.AUTH_TOKEN) }
    }

    suspend fun setServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url.trim().trimEnd('/') }
    }

    suspend fun updateAppearance(darkTheme: Boolean, accentMode: String) {
        context.dataStore.edit {
            it[Keys.DARK_THEME] = darkTheme
            it[Keys.ACCENT_MODE] = accentMode
        }
    }

    suspend fun updateNetworkPrefs(autoConnect: Boolean, autoReconnect: Boolean, preferRelay: Boolean, showLatency: Boolean) {
        context.dataStore.edit {
            it[Keys.VPN_AUTO_CONNECT] = autoConnect
            it[Keys.VPN_AUTO_RECONNECT] = autoReconnect
            it[Keys.PREFER_RELAY] = preferRelay
            it[Keys.SHOW_LATENCY] = showLatency
        }
    }

    suspend fun updateNotificationPrefs(friends: Boolean, invites: Boolean, chat: Boolean, vpn: Boolean) {
        context.dataStore.edit {
            it[Keys.NOTIFY_FRIENDS] = friends
            it[Keys.NOTIFY_INVITES] = invites
            it[Keys.NOTIFY_CHAT] = chat
            it[Keys.NOTIFY_VPN] = vpn
        }
    }

    suspend fun recordRecentRoom(roomId: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.RECENT_ROOMS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != roomId }
            prefs[Keys.RECENT_ROOMS] = (listOf(roomId) + current).take(6).joinToString(",")
        }
    }
}
