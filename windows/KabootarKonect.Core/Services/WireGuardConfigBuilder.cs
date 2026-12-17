using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using KabootarKonect.Core.Models;

namespace KabootarKonect.Core.Services;

public static class WireGuardConfigBuilder
{
    public static (string PrivateKey, string PublicKey) GenerateKeyPair()
    {
        // Uses WireGuard's official wg.exe tool installed with WireGuard for Windows
        var privProc = RunProcess("wg", "genkey");
        var privKey = privProc.Trim();
        var pubKey = RunProcess("wg", "pubkey", privKey).Trim();
        return (privKey, pubKey);
    }

    public static async Task<string?> DiscoverPublicEndpointAsync(string relayHost, int relayPort, int localPort, CancellationToken ct = default)
    {
        try
        {
            using var udp = new UdpClient(localPort);
            udp.Client.ReceiveTimeout = 2500;
            var magic = Encoding.ASCII.GetBytes("KBT1\x01");
            await udp.SendAsync(magic, magic.Length, relayHost, relayPort);
            var res = await udp.ReceiveAsync(ct);
            using var doc = JsonDocument.Parse(Encoding.UTF8.GetString(res.Buffer));
            var addr = doc.RootElement.GetProperty("address").GetString();
            var port = doc.RootElement.GetProperty("port").GetInt32();
            return $"{addr}:{port}";
        }
        catch
        {
            return null;
        }
    }

    public static string BuildWgIniConfig(VpnMeshDto mesh, string privateKey, int listenPort)
    {
        var sb = new StringBuilder();
        sb.AppendLine("[Interface]");
        sb.AppendLine($"PrivateKey = {privateKey}");
        sb.AppendLine($"Address = {mesh.Self.VirtualIp}/24");
        sb.AppendLine($"ListenPort = {listenPort}");
        sb.AppendLine("MTU = 1280");
        sb.AppendLine();

        foreach (var peer in mesh.Peers)
        {
            if (string.IsNullOrWhiteSpace(peer.WgPublicKey)) continue;
            sb.AppendLine("[Peer]");
            sb.AppendLine($"PublicKey = {peer.WgPublicKey}");
            sb.AppendLine($"AllowedIPs = {peer.VirtualIp}/32");
            var endpoint = (!peer.RelayOnly && !string.IsNullOrWhiteSpace(peer.PublicEndpoint))
                ? peer.PublicEndpoint
                : mesh.RelayEndpoint;
            if (!string.IsNullOrWhiteSpace(endpoint))
            {
                sb.AppendLine($"Endpoint = {endpoint}");
            }
            sb.AppendLine("PersistentKeepalive = 20");
            sb.AppendLine();
        }
        return sb.ToString();
    }

    private static string RunProcess(string file, string args, string? stdin = null)
    {
        var psi = new ProcessStartInfo(file, args)
        {
            RedirectStandardInput = stdin != null,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            CreateNoWindow = true
        };
        using var proc = Process.Start(psi) ?? throw new InvalidOperationException($"Failed to launch {file}. Ensure WireGuard for Windows is installed.");
        if (stdin != null)
        {
            proc.StandardInput.WriteLine(stdin);
            proc.StandardInput.Close();
        }
        var output = proc.StandardOutput.ReadToEnd();
        proc.WaitForExit(4000);
        if (proc.ExitCode != 0)
        {
            var err = proc.StandardError.ReadToEnd();
            throw new InvalidOperationException($"{file} exited {proc.ExitCode}: {err}");
        }
        return output;
    }
}
