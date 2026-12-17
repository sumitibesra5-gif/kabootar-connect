using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Net.WebSockets;
using System.Text;
using System.Text.Json;
using KabootarKonect.Core.Models;

namespace KabootarKonect.Core.Services;

public sealed class KabootarApiClient : IDisposable
{
    private readonly HttpClient _http = new();
    private ClientWebSocket? _ws;
    private CancellationTokenSource? _wsCts;
    private string _baseUrl;

    public string? AuthToken { get; private set; }
    public UserDto? CurrentUser { get; private set; }

    public event Action<string, JsonElement>? WebSocketEventReceived;

    public KabootarApiClient(string baseUrl = "http://localhost:4000")
    {
        _baseUrl = baseUrl.TrimEnd('/');
    }

    public void SetBaseUrl(string baseUrl)
    {
        _baseUrl = baseUrl.TrimEnd('/');
    }

    private void ApplyAuthHeader()
    {
        _http.DefaultRequestHeaders.Authorization = string.IsNullOrWhiteSpace(AuthToken)
            ? null
            : new AuthenticationHeaderValue("Bearer", AuthToken);
    }

    public async Task<AuthSessionResponse> LoginAsync(string usernameOrEmail, string password)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/auth/login", new
        {
            usernameOrEmail,
            password,
            platform = "windows"
        });
        await EnsureSuccessAsync(resp);
        var session = (await resp.Content.ReadFromJsonAsync<AuthSessionResponse>())!;
        AuthToken = session.Token;
        CurrentUser = session.User;
        ApplyAuthHeader();
        await ConnectWebSocketAsync();
        return session;
    }

    public async Task<AuthSessionResponse> RegisterAsync(string username, string email, string password)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/auth/register", new
        {
            username,
            email,
            password,
            platform = "windows"
        });
        await EnsureSuccessAsync(resp);
        var session = (await resp.Content.ReadFromJsonAsync<AuthSessionResponse>())!;
        AuthToken = session.Token;
        CurrentUser = session.User;
        ApplyAuthHeader();
        await ConnectWebSocketAsync();
        return session;
    }

    public async Task<List<RoomDto>> GetRoomsAsync(string scope = "public", string search = "")
    {
        var resp = await _http.GetAsync($"{_baseUrl}/api/v1/rooms?scope={Uri.EscapeDataString(scope)}&search={Uri.EscapeDataString(search)}");
        await EnsureSuccessAsync(resp);
        using var doc = await JsonDocument.ParseAsync(await resp.Content.ReadAsStreamAsync());
        return JsonSerializer.Deserialize<List<RoomDto>>(doc.RootElement.GetProperty("rooms").GetRawText()) ?? new();
    }

    public async Task<RoomDto> CreateRoomAsync(string name, string description, int maxPlayers, bool isPublic, string? password)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/rooms", new
        {
            name,
            description,
            maxPlayers,
            isPublic,
            password = string.IsNullOrWhiteSpace(password) ? null : password
        });
        await EnsureSuccessAsync(resp);
        return (await resp.Content.ReadFromJsonAsync<RoomDto>())!;
    }

    public async Task<string> JoinRoomAsync(string roomIdOrCode, string? password = null)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/rooms/join", new
        {
            roomIdOrCode,
            password
        });
        await EnsureSuccessAsync(resp);
        using var doc = await JsonDocument.ParseAsync(await resp.Content.ReadAsStreamAsync());
        return doc.RootElement.GetProperty("roomId").GetString() ?? string.Empty;
    }

    public async Task<VpnMeshDto> UpdateVpnEndpointAsync(string roomId, string wgPublicKey, string? publicEndpoint, bool relayOnly, bool vpnConnected, int? latencyMs)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/vpn/rooms/{roomId}/endpoint", new
        {
            wgPublicKey,
            publicEndpoint,
            relayOnly,
            vpnConnected,
            latencyMs
        });
        await EnsureSuccessAsync(resp);
        return (await resp.Content.ReadFromJsonAsync<VpnMeshDto>())!;
    }

    public async Task<List<MinecraftSessionDto>> GetMinecraftSessionsAsync(string roomId)
    {
        var resp = await _http.GetAsync($"{_baseUrl}/api/v1/minecraft/rooms/{roomId}/sessions");
        await EnsureSuccessAsync(resp);
        using var doc = await JsonDocument.ParseAsync(await resp.Content.ReadAsStreamAsync());
        return JsonSerializer.Deserialize<List<MinecraftSessionDto>>(doc.RootElement.GetProperty("sessions").GetRawText()) ?? new();
    }

    public async Task AnnounceMinecraftWorldAsync(string roomId, string worldName, string edition, int port, int playerCount, int maxPlayers)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/minecraft/rooms/{roomId}/host", new
        {
            worldName,
            edition,
            port,
            playerCount,
            maxPlayers
        });
        await EnsureSuccessAsync(resp);
    }

    public async Task<List<ChatMessageDto>> GetRoomMessagesAsync(string roomId)
    {
        var resp = await _http.GetAsync($"{_baseUrl}/api/v1/chat/messages?channelType=room&roomId={Uri.EscapeDataString(roomId)}");
        await EnsureSuccessAsync(resp);
        using var doc = await JsonDocument.ParseAsync(await resp.Content.ReadAsStreamAsync());
        return JsonSerializer.Deserialize<List<ChatMessageDto>>(doc.RootElement.GetProperty("messages").GetRawText()) ?? new();
    }

    public async Task SendRoomMessageAsync(string roomId, string content)
    {
        var resp = await _http.PostAsJsonAsync($"{_baseUrl}/api/v1/chat/messages", new
        {
            channelType = "room",
            roomId,
            content
        });
        await EnsureSuccessAsync(resp);
    }

    private async Task ConnectWebSocketAsync()
    {
        if (string.IsNullOrWhiteSpace(AuthToken)) return;
        _wsCts?.Cancel();
        _ws?.Dispose();
        _wsCts = new CancellationTokenSource();
        _ws = new ClientWebSocket();

        var wsBase = _baseUrl.Replace("https://", "wss://").Replace("http://", "ws://");
        await _ws.ConnectAsync(new Uri($"{wsBase}/ws?token={Uri.EscapeDataString(AuthToken)}"), _wsCts.Token);

        _ = Task.Run(async () =>
        {
            var buf = new byte[8192];
            while (_ws.State == WebSocketState.Open && !_wsCts.IsCancellationRequested)
            {
                var res = await _ws.ReceiveAsync(buf, _wsCts.Token);
                if (res.MessageType == WebSocketMessageType.Close) break;
                var json = Encoding.UTF8.GetString(buf, 0, res.Count);
                using var doc = JsonDocument.Parse(json);
                var ev = doc.RootElement.GetProperty("event").GetString() ?? string.Empty;
                var data = doc.RootElement.GetProperty("data").Clone();
                WebSocketEventReceived?.Invoke(ev, data);
            }
        });
    }

    private static async Task EnsureSuccessAsync(HttpResponseMessage resp)
    {
        if (resp.IsSuccessStatusCode) return;
        var text = await resp.Content.ReadAsStringAsync();
        throw new InvalidOperationException($"API Error ({(int)resp.StatusCode}): {text}");
    }

    public void Dispose()
    {
        _wsCts?.Cancel();
        _ws?.Dispose();
        _http.Dispose();
    }
}
