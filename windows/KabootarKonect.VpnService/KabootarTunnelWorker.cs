using System.Diagnostics;
using System.IO.Pipes;
using System.Net.NetworkInformation;
using System.Text;
using System.Text.Json;
using KabootarKonect.Core.Models;
using KabootarKonect.Core.Services;

namespace KabootarKonect.VpnService;

public sealed class KabootarTunnelWorker : BackgroundService
{
    public const string PipeName = "KabootarKonectVpnPipe";
    private const string TunnelName = "KabootarLAN";
    private readonly ILogger<KabootarTunnelWorker> _logger;
    private readonly string _configDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "KabootarKonect");
    private VpnServiceStatus _status = new();
    private VpnPipeCommand? _lastCommand;

    public KabootarTunnelWorker(ILogger<KabootarTunnelWorker> logger)
    {
        _logger = logger;
        Directory.CreateDirectory(_configDir);
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        _logger.LogInformation("Kabootar Virtual LAN Windows Service started.");
        _ = MonitorReconnectLoopAsync(stoppingToken);

        while (!stoppingToken.IsCancellationRequested)
        {
            try
            {
                await using var server = new NamedPipeServerStream(PipeName, PipeDirection.InOut, 4, PipeTransmissionMode.Byte, PipeOptions.Asynchronous);
                await server.WaitForConnectionAsync(stoppingToken);

                using var reader = new StreamReader(server, Encoding.UTF8, leaveOpen: true);
                await using var writer = new StreamWriter(server, Encoding.UTF8, leaveOpen: true) { AutoFlush = true };

                var line = await reader.ReadLineAsync(stoppingToken);
                if (!string.IsNullOrWhiteSpace(line))
                {
                    var cmd = JsonSerializer.Deserialize<VpnPipeCommand>(line);
                    if (cmd != null)
                    {
                        var result = await HandleCommandAsync(cmd);
                        await writer.WriteLineAsync(JsonSerializer.Serialize(result));
                    }
                }
            }
            catch (OperationCanceledException) { break; }
            catch (Exception ex)
            {
                _logger.LogError(ex, "VPN pipe handler error.");
                await Task.Delay(500, stoppingToken);
            }
        }

        await TeardownWireGuardAsync();
    }

    private async Task<VpnServiceStatus> HandleCommandAsync(VpnPipeCommand cmd)
    {
        switch (cmd.Action)
        {
            case "connect" when cmd.Mesh != null:
                _lastCommand = cmd;
                var confText = WireGuardConfigBuilder.BuildWgIniConfig(cmd.Mesh, cmd.PrivateKey, cmd.ListenPort);
                var confPath = Path.Combine(_configDir, $"{TunnelName}.conf");
                await File.WriteAllTextAsync(confPath, confText);

                await TeardownWireGuardAsync();
                RunWireGuard($"/installtunnelservice \"{confPath}\"");
                _status = new VpnServiceStatus
                {
                    IsConnected = true,
                    ActiveRoomId = cmd.Mesh.RoomId,
                    VirtualIp = cmd.Mesh.Self.VirtualIp,
                    TunnelName = TunnelName,
                    StatusMessage = $"WireGuard active on {cmd.Mesh.Self.VirtualIp}"
                };
                return _status;

            case "disconnect":
                _lastCommand = null;
                await TeardownWireGuardAsync();
                _status = new VpnServiceStatus { IsConnected = false, StatusMessage = "Disconnected" };
                return _status;

            default:
                return _status;
        }
    }

    private async Task MonitorReconnectLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            await Task.Delay(10_000, ct);
            if (_status.IsConnected && _lastCommand?.Mesh != null)
            {
                var adapterUp = NetworkInterface.GetAllNetworkInterfaces()
                    .Any(n => n.Name.Equals(TunnelName, StringComparison.OrdinalIgnoreCase) && n.OperationalStatus == OperationalStatus.Up);
                if (!adapterUp)
                {
                    _logger.LogWarning("KabootarLAN tunnel dropped; attempting auto-reconnect...");
                    try { await HandleCommandAsync(_lastCommand); }
                    catch (Exception ex) { _logger.LogError(ex, "Auto-reconnect failed."); }
                }
            }
        }
    }

    private Task TeardownWireGuardAsync()
    {
        try { RunWireGuard($"/uninstalltunnelservice {TunnelName}"); }
        catch { /* Tunnel not currently installed */ }
        return Task.CompletedTask;
    }

    private static void RunWireGuard(string args)
    {
        var wgExe = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "WireGuard", "wireguard.exe");
        if (!File.Exists(wgExe)) wgExe = "wireguard.exe";
        var psi = new ProcessStartInfo(wgExe, args)
        {
            UseShellExecute = false,
            RedirectStandardError = true,
            CreateNoWindow = true
        };
        using var proc = Process.Start(psi) ?? throw new InvalidOperationException("Unable to launch WireGuard service manager.");
        proc.WaitForExit(8000);
        if (proc.ExitCode != 0)
        {
            throw new InvalidOperationException(proc.StandardError.ReadToEnd());
        }
    }
}
