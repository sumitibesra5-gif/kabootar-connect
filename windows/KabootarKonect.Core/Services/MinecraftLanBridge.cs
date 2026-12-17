using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using KabootarKonect.Core.Models;

namespace KabootarKonect.Core.Services;

public sealed class MinecraftLanBridge : IDisposable
{
    private const string JavaMulticastIp = "224.0.2.60";
    private const int JavaMulticastPort = 4445;
    private const int BedrockBroadcastPort = 19132;
    private static readonly Regex MotdRegex = new(@"\[MOTD\](.*?)\[/MOTD\]\[AD\](\d+)\[/AD\]", RegexOptions.Compiled);

    private CancellationTokenSource? _cts;
    public event Action<string, int>? LocalJavaWorldDetected;
    public event Action<string, int>? LocalBedrockWorldDetected;

    public void StartListeningAndBridging(Func<IReadOnlyList<MinecraftSessionDto>> getRemoteWorlds)
    {
        Stop();
        _cts = new CancellationTokenSource();
        var token = _cts.Token;

        // Listen for local Minecraft Java Edition LAN multicast announcements
        _ = Task.Run(async () =>
        {
            try
            {
                using var client = new UdpClient();
                client.Client.SetSocketOption(SocketOptionLevel.Socket, SocketOptionName.ReuseAddress, true);
                client.Client.Bind(new IPEndPoint(IPAddress.Any, JavaMulticastPort));
                client.JoinMulticastGroup(IPAddress.Parse(JavaMulticastIp));

                while (!token.IsCancellationRequested)
                {
                    var result = await client.ReceiveAsync(token);
                    var text = Encoding.UTF8.GetString(result.Buffer);
                    var match = MotdRegex.Match(text);
                    if (match.Success && int.TryParse(match.Groups[2].Value, out var port))
                    {
                        LocalJavaWorldDetected?.Invoke(match.Groups[1].Value, port);
                    }
                }
            }
            catch
            {
                // Multicast socket unavailable or cancelled
            }
        }, token);

        // Re-announce remote room Minecraft Java worlds onto local multicast so Minecraft Java Multiplayer screen sees them!
        _ = Task.Run(async () =>
        {
            using var sender = new UdpClient();
            var multicastEp = new IPEndPoint(IPAddress.Parse(JavaMulticastIp), JavaMulticastPort);
            while (!token.IsCancellationRequested)
            {
                try
                {
                    foreach (var world in getRemoteWorlds().Where(w => w.Edition == "java"))
                    {
                        var frame = $"[MOTD]{world.HostUsername} - {world.WorldName} ({world.HostVirtualIp})[/MOTD][AD]{world.Port}[/AD]";
                        var bytes = Encoding.UTF8.GetBytes(frame);
                        await sender.SendAsync(bytes, bytes.Length, multicastEp);
                    }
                }
                catch { }
                await Task.Delay(1500, token);
            }
        }, token);

        // Probe local Bedrock RakNet Unconnected Ping (19132)
        _ = Task.Run(async () =>
        {
            using var udp = new UdpClient();
            udp.EnableBroadcast = true;
            var offlinePingId = new byte[]
            {
                0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x01,
                0x00, 0xff, 0xff, 0x00, 0xfe, 0xfe, 0xfe, 0xfe, 0xfd, 0xfd, 0xfd, 0xfd, 0x12, 0x34, 0x56, 0x78,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
            };
            while (!token.IsCancellationRequested)
            {
                try
                {
                    await udp.SendAsync(offlinePingId, offlinePingId.Length, new IPEndPoint(IPAddress.Loopback, BedrockBroadcastPort));
                    if (udp.Available > 0)
                    {
                        var res = await udp.ReceiveAsync(token);
                        if (res.Buffer.Length > 35 && res.Buffer[0] == 0x1C)
                        {
                            var payload = Encoding.UTF8.GetString(res.Buffer, 35, res.Buffer.Length - 35);
                            var parts = payload.Split(';');
                            var worldName = parts.Length > 1 ? parts[1] : "Bedrock LAN World";
                            LocalBedrockWorldDetected?.Invoke(worldName, BedrockBroadcastPort);
                        }
                    }
                }
                catch { }
                await Task.Delay(3000, token);
            }
        }, token);
    }

    public void Stop()
    {
        _cts?.Cancel();
        _cts?.Dispose();
        _cts = null;
    }

    public void Dispose() => Stop();
}
