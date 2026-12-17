using System.Text.Json.Serialization;

namespace KabootarKonect.Core.Models;

public sealed class AuthSessionResponse
{
    [JsonPropertyName("token")] public string Token { get; set; } = string.Empty;
    [JsonPropertyName("user")] public UserDto User { get; set; } = new();
}

public sealed class UserDto
{
    [JsonPropertyName("id")] public string Id { get; set; } = string.Empty;
    [JsonPropertyName("username")] public string Username { get; set; } = string.Empty;
    [JsonPropertyName("email")] public string Email { get; set; } = string.Empty;
    [JsonPropertyName("role")] public string Role { get; set; } = "user";
    [JsonPropertyName("isOnline")] public bool IsOnline { get; set; }
}

public sealed class RoomDto
{
    [JsonPropertyName("id")] public string Id { get; set; } = string.Empty;
    [JsonPropertyName("code")] public string Code { get; set; } = string.Empty;
    [JsonPropertyName("name")] public string Name { get; set; } = string.Empty;
    [JsonPropertyName("description")] public string Description { get; set; } = string.Empty;
    [JsonPropertyName("gameType")] public string GameType { get; set; } = "Minecraft";
    [JsonPropertyName("ownerUsername")] public string OwnerUsername { get; set; } = string.Empty;
    [JsonPropertyName("maxPlayers")] public int MaxPlayers { get; set; }
    [JsonPropertyName("memberCount")] public int MemberCount { get; set; }
    [JsonPropertyName("subnetCidr")] public string SubnetCidr { get; set; } = string.Empty;
    [JsonPropertyName("isMember")] public bool IsMember { get; set; }
}

public sealed class VpnMeshDto
{
    [JsonPropertyName("roomId")] public string RoomId { get; set; } = string.Empty;
    [JsonPropertyName("roomName")] public string RoomName { get; set; } = string.Empty;
    [JsonPropertyName("subnetCidr")] public string SubnetCidr { get; set; } = string.Empty;
    [JsonPropertyName("relayEndpoint")] public string RelayEndpoint { get; set; } = string.Empty;
    [JsonPropertyName("roomTagHex")] public string RoomTagHex { get; set; } = string.Empty;
    [JsonPropertyName("self")] public VpnPeerDto Self { get; set; } = new();
    [JsonPropertyName("peers")] public List<VpnPeerDto> Peers { get; set; } = new();
}

public sealed class VpnPeerDto
{
    [JsonPropertyName("userId")] public string UserId { get; set; } = string.Empty;
    [JsonPropertyName("username")] public string Username { get; set; } = string.Empty;
    [JsonPropertyName("virtualIp")] public string VirtualIp { get; set; } = string.Empty;
    [JsonPropertyName("wgPublicKey")] public string? WgPublicKey { get; set; }
    [JsonPropertyName("publicEndpoint")] public string? PublicEndpoint { get; set; }
    [JsonPropertyName("peerTagHex")] public string PeerTagHex { get; set; } = string.Empty;
    [JsonPropertyName("relayOnly")] public bool RelayOnly { get; set; }
    [JsonPropertyName("vpnConnected")] public bool VpnConnected { get; set; }
    [JsonPropertyName("latencyMs")] public int? LatencyMs { get; set; }
}

public sealed class MinecraftSessionDto
{
    [JsonPropertyName("id")] public string Id { get; set; } = string.Empty;
    [JsonPropertyName("host_username")] public string HostUsername { get; set; } = string.Empty;
    [JsonPropertyName("world_name")] public string WorldName { get; set; } = string.Empty;
    [JsonPropertyName("edition")] public string Edition { get; set; } = "java";
    [JsonPropertyName("host_virtual_ip")] public string HostVirtualIp { get; set; } = string.Empty;
    [JsonPropertyName("port")] public int Port { get; set; }
    [JsonPropertyName("player_count")] public int PlayerCount { get; set; }
    [JsonPropertyName("max_players")] public int MaxPlayers { get; set; }
    [JsonPropertyName("latency_ms")] public int? LatencyMs { get; set; }
}

public sealed class ChatMessageDto
{
    [JsonPropertyName("id")] public string Id { get; set; } = string.Empty;
    [JsonPropertyName("sender_username")] public string SenderUsername { get; set; } = string.Empty;
    [JsonPropertyName("is_ai")] public bool IsAi { get; set; }
    [JsonPropertyName("content")] public string Content { get; set; } = string.Empty;
    [JsonPropertyName("created_at")] public string CreatedAt { get; set; } = string.Empty;
}

public sealed class VpnPipeCommand
{
    public string Action { get; set; } = "connect"; // connect | disconnect | status
    public string PrivateKey { get; set; } = string.Empty;
    public int ListenPort { get; set; } = 51821;
    public VpnMeshDto? Mesh { get; set; }
}

public sealed class VpnServiceStatus
{
    public bool IsConnected { get; set; }
    public string ActiveRoomId { get; set; } = string.Empty;
    public string VirtualIp { get; set; } = string.Empty;
    public string TunnelName { get; set; } = "KabootarLAN";
    public string StatusMessage { get; set; } = "Disconnected";
}
