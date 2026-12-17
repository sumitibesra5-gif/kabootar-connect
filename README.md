# Kabootar Konect

Cross-platform **WireGuard Virtual LAN**, **Minecraft Java & Bedrock LAN Multiplayer**, **Real-Time Community Chat**, and **Administrator-Configurable `@mili` OpenRouter AI** platform.

## Architecture Overview

1. **Backend Server (`/backend`)** — Node.js + TypeScript + PostgreSQL + WebSockets (`/ws`) + UDP NAT-Echo & Room-Isolated Relay (`51820/udp`) + OpenRouter AI proxy + Versioned REST API (`/api/v1/*`).
2. **Administrator Dashboard (`/backend/src/public/admin`)** — Served at `http://<server>:4000/admin`.
   - Initial setup admin account: username `mili`, initial password `mililovesme` (hashed with bcrypt; mandatory password replacement on first login).
   - Full user search/suspend/ban (revokes sessions, removes from rooms, disconnects WebSockets & UDP relay), room/chat moderation, live `@mili` AI personality presets (8 presets), Custom System Prompt Editor with version history, OpenRouter API key & model management, and isolated AI Testing Playground.
3. **Android Application (`/app`)** — Kotlin + Jetpack Compose + Material 3 + `com.wireguard.android:tunnel` (`GoBackend` / Android `VpnService`) + `WifiManager.MulticastLock` Java (`224.0.2.60:4445`) & Bedrock RakNet (`19132`) LAN discovery.
4. **Windows Desktop Client & Background VPN Service (`/windows`)** — C# / .NET 8 WPF desktop application (`KabootarKonect.Desktop`) + Windows Background Service (`KabootarKonect.VpnService`) controlling WireGuard tunnels over Named Pipes (`KabootarKonectVpnPipe`).

## Backend Deployment (Docker)

```bash
docker compose up -d --build
```

Ports exposed:
- `4000/tcp`: HTTP API, WebSocket hub (`/ws`), and Admin Dashboard (`/admin`)
- `51820/udp`: Kabootar NAT Discovery Echo & Room-Isolated UDP Relay

Configure environment variables (e.g., `PUBLIC_HOST`, `JWT_SECRET`, `ENCRYPTION_KEY`, `OPENROUTER_API_KEY`) in `.env` before running Docker Compose, or configure the OpenRouter API key directly inside `/admin`.

## Android Setup

- Set `KABOOTAR_BACKEND_URL` in AI Studio Secrets (or `.env`) OR tap the server icon on the Sign-In screen inside the app to point to your deployed backend URL (defaults to `http://10.0.2.2:4000` for Android Emulator host loopback).
- Accept the Android VPN connection prompt when joining/connecting a Virtual LAN room.

## Windows Setup (Build on Windows Host)

The Linux Android build container does not include the Windows Desktop SDK (`net8.0-windows`). On a Windows 10/11 machine with **.NET 8 SDK** and **WireGuard for Windows** installed:

```powershell
dotnet build windows\KabootarKonect.sln -c Release
# Install background VPN service (Administrator PowerShell):
sc.exe create KabootarVpnService binPath= "C:\Path\To\KabootarKonect.VpnService.exe" start= auto
sc.exe start KabootarVpnService
```

## Notes & Limitations

- **Java vs Bedrock**: Minecraft Java Edition and Bedrock Edition use incompatible network protocols; Kabootar Konect supports both editions independently and does not cross-connect them without a dedicated bridge server (such as GeyserMC).
- **Backend Required**: All accounts, rooms, friends, chat, `@mili` AI, and Virtual LAN peer coordination connect to the real Node.js + PostgreSQL backend; ensure the backend stack is running and reachable from your Android/Windows devices.
