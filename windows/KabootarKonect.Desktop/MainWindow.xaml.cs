using System.IO;
using System.IO.Pipes;
using System.Net.NetworkInformation;
using System.Text;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using KabootarKonect.Core.Models;
using KabootarKonect.Core.Services;

namespace KabootarKonect.Desktop;

public partial class MainWindow : Window
{
    private readonly KabootarApiClient _api = new();
    private readonly MinecraftLanBridge _mcBridge = new();
    private RoomDto? _selectedRoom;
    private VpnMeshDto? _currentMesh;
    private List<MinecraftSessionDto> _remoteWorlds = new();
    private (string PrivateKey, string PublicKey)? _wgKeys;

    public MainWindow()
    {
        InitializeComponent();
        _api.WebSocketEventReceived += OnWebSocketEvent;
        _mcBridge.LocalJavaWorldDetected += OnLocalJavaWorldDetected;
        _mcBridge.LocalBedrockWorldDetected += OnLocalBedrockWorldDetected;
    }

    private async void OnLoginClick(object sender, RoutedEventArgs e)
    {
        try
        {
            _api.SetBaseUrl(ServerUrlBox.Text.Trim());
            var session = await _api.LoginAsync(AuthUserBox.Text.Trim(), AuthPassBox.Password);
            EnterWorkspace(session.User);
            await RefreshRoomsAsync();
        }
        catch (Exception ex) { AuthStatusText.Text = ex.Message; }
    }

    private async void OnRegisterClick(object sender, RoutedEventArgs e)
    {
        try
        {
            _api.SetBaseUrl(ServerUrlBox.Text.Trim());
            var session = await _api.RegisterAsync(AuthUserBox.Text.Trim(), AuthEmailBox.Text.Trim(), AuthPassBox.Password);
            EnterWorkspace(session.User);
            await RefreshRoomsAsync();
        }
        catch (Exception ex) { AuthStatusText.Text = ex.Message; }
    }

    private void EnterWorkspace(UserDto user)
    {
        AuthPanel.Visibility = Visibility.Collapsed;
        WorkspaceGrid.Visibility = Visibility.Visible;
        UserBadgeText.Text = $"Signed in: {user.Username}";
        _mcBridge.StartListeningAndBridging(() => _remoteWorlds);
    }

    private async Task RefreshRoomsAsync()
    {
        var rooms = await _api.GetRoomsAsync("public");
        RoomsList.ItemsSource = rooms;
    }

    private async void OnJoinRoomClick(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(JoinCodeBox.Text)) return;
        try
        {
            await _api.JoinRoomAsync(JoinCodeBox.Text.Trim());
            await RefreshRoomsAsync();
        }
        catch (Exception ex) { MessageBox.Show(ex.Message, "Join Room"); }
    }

    private async void OnCreateRoomClick(object sender, RoutedEventArgs e)
    {
        var name = string.IsNullOrWhiteSpace(JoinCodeBox.Text) ? $"{_api.CurrentUser?.Username}'s LAN" : JoinCodeBox.Text.Trim();
        try
        {
            await _api.CreateRoomAsync(name, "Windows hosted Virtual LAN room", 8, true, null);
            await RefreshRoomsAsync();
        }
        catch (Exception ex) { MessageBox.Show(ex.Message, "Create Room"); }
    }

    private async void OnRoomSelected(object sender, SelectionChangedEventArgs e)
    {
        if (RoomsList.SelectedItem is not RoomDto room) return;
        _selectedRoom = room;
        ActiveRoomTitle.Text = $"{room.Name} ({room.Code})";
        ActiveRoomSubtitle.Text = $"Subnet: {room.SubnetCidr} • Owner: {room.OwnerUsername}";
        if (!room.IsMember)
        {
            await _api.JoinRoomAsync(room.Id);
        }
        await LoadRoomStateAsync(room.Id);
    }

    private async Task LoadRoomStateAsync(string roomId)
    {
        try
        {
            var mesh = await _api.UpdateVpnEndpointAsync(roomId, EnsureWgKeys().PublicKey, null, false, false, null);
            _currentMesh = mesh;
            PeersGrid.ItemsSource = mesh.Peers;
            _remoteWorlds = await _api.GetMinecraftSessionsAsync(roomId);
            MinecraftGrid.ItemsSource = _remoteWorlds;
            ChatList.ItemsSource = await _api.GetRoomMessagesAsync(roomId);
        }
        catch (Exception ex) { AuthStatusText.Text = ex.Message; }
    }

    private (string PrivateKey, string PublicKey) EnsureWgKeys()
    {
        _wgKeys ??= WireGuardConfigBuilder.GenerateKeyPair();
        return _wgKeys.Value;
    }

    private async void OnConnectVpnClick(object sender, RoutedEventArgs e)
    {
        if (_selectedRoom == null) return;
        try
        {
            var keys = EnsureWgKeys();
            var relayParts = (_currentMesh?.RelayEndpoint ?? "localhost:51820").Split(':');
            var relayHost = relayParts[0];
            var relayPort = relayParts.Length > 1 && int.TryParse(relayParts[1], out var p) ? p : 51820;

            var publicEp = await WireGuardConfigBuilder.DiscoverPublicEndpointAsync(relayHost, relayPort, 51821);
            var mesh = await _api.UpdateVpnEndpointAsync(_selectedRoom.Id, keys.PublicKey, publicEp, publicEp == null, true, 12);
            _currentMesh = mesh;

            var status = await SendPipeCommandAsync(new VpnPipeCommand
            {
                Action = "connect",
                PrivateKey = keys.PrivateKey,
                ListenPort = 51821,
                Mesh = mesh
            });

            VpnStateText.Text = status.IsConnected ? "Connected (WireGuard)" : "Error";
            VpnIpText.Text = $"Virtual IP: {mesh.Self.VirtualIp}";
            PeersGrid.ItemsSource = mesh.Peers;
        }
        catch (Exception ex)
        {
            VpnStateText.Text = "VPN Setup Error";
            MessageBox.Show($"Ensure WireGuard for Windows and KabootarKonect.VpnService are installed:\n{ex.Message}", "Kabootar Virtual LAN");
        }
    }

    private async void OnDisconnectVpnClick(object sender, RoutedEventArgs e)
    {
        await SendPipeCommandAsync(new VpnPipeCommand { Action = "disconnect" });
        VpnStateText.Text = "Disconnected";
        VpnIpText.Text = "Virtual IP: -";
    }

    private async void OnHostMinecraftClick(object sender, RoutedEventArgs e)
    {
        if (_selectedRoom == null) return;
        if (!int.TryParse(McPortBox.Text, out var port)) port = 25565;
        var edition = (McEditionBox.SelectedItem as ComboBoxItem)?.Content?.ToString() ?? "java";
        await _api.AnnounceMinecraftWorldAsync(_selectedRoom.Id, McWorldNameBox.Text.Trim(), edition, port, 1, _selectedRoom.MaxPlayers);
        _remoteWorlds = await _api.GetMinecraftSessionsAsync(_selectedRoom.Id);
        MinecraftGrid.ItemsSource = _remoteWorlds;
    }

    private async void OnSendChatClick(object sender, RoutedEventArgs e)
    {
        if (_selectedRoom == null || string.IsNullOrWhiteSpace(ChatInputBox.Text)) return;
        var text = ChatInputBox.Text.Trim();
        ChatInputBox.Text = string.Empty;
        await _api.SendRoomMessageAsync(_selectedRoom.Id, text);
        ChatList.ItemsSource = await _api.GetRoomMessagesAsync(_selectedRoom.Id);
    }

    private void OnLocalJavaWorldDetected(string motd, int port)
    {
        if (_selectedRoom == null) return;
        Dispatcher.Invoke(async () =>
        {
            try { await _api.AnnounceMinecraftWorldAsync(_selectedRoom.Id, motd, "java", port, 1, _selectedRoom.MaxPlayers); } catch { }
        });
    }

    private void OnLocalBedrockWorldDetected(string worldName, int port)
    {
        if (_selectedRoom == null) return;
        Dispatcher.Invoke(async () =>
        {
            try { await _api.AnnounceMinecraftWorldAsync(_selectedRoom.Id, worldName, "bedrock", port, 1, _selectedRoom.MaxPlayers); } catch { }
        });
    }

    private void OnWebSocketEvent(string ev, JsonElement data)
    {
        if (_selectedRoom == null) return;
        Dispatcher.Invoke(async () =>
        {
            if (ev is "chat_message" or "vpn_mesh_updated" or "minecraft_sessions_updated")
            {
                await LoadRoomStateAsync(_selectedRoom.Id);
            }
        });
    }

    private static async Task<VpnServiceStatus> SendPipeCommandAsync(VpnPipeCommand cmd)
    {
        await using var client = new NamedPipeClientStream(".", "KabootarKonectVpnPipe", PipeDirection.InOut, PipeOptions.Asynchronous);
        await client.ConnectAsync(3000);
        using var reader = new StreamReader(client, Encoding.UTF8, leaveOpen: true);
        await using var writer = new StreamWriter(client, Encoding.UTF8, leaveOpen: true) { AutoFlush = true };
        await writer.WriteLineAsync(JsonSerializer.Serialize(cmd));
        var line = await reader.ReadLineAsync();
        return string.IsNullOrWhiteSpace(line)
            ? new VpnServiceStatus()
            : (JsonSerializer.Deserialize<VpnServiceStatus>(line) ?? new VpnServiceStatus());
    }

    protected override void OnClosed(EventArgs e)
    {
        _mcBridge.Dispose();
        _api.Dispose();
        base.OnClosed(e);
    }
}
