# Aura Desktop OS — Remote Ubuntu & Backend Setup Guide

Developed by **Aura Community ACT**.

## 1. Architecture Overview

```text
Android App (Aura Desktop OS)
  ├── Google Sign-In (Credential Manager) + Firebase Auth & Firestore (Profile, Settings, Session/Transfer Logs)
  ├── Firebase AI Logic (Gemini 4 Hydrogen Search Grounding + Gemini 4 Carbon Deep Thinking)
  └── HTTPS Control API + WSS noVNC WebSocket Gateway
        ├── Control API (Node.js / FastAPI + Supabase Postgres/Auth or Firebase Admin JWT verifier)
        ├── Nginx / Caddy TLS Reverse Proxy (HTTPS + WSS termination; never expose raw VNC port 5900+)
        └── Isolated per-user Ubuntu 24.04 LTS XFCE4 + TigerVNC + noVNC/websockify containers
```

## 2. Ubuntu 24.04 LTS Host Stack Requirements

Each remote user session runs inside an isolated Ubuntu 24.04 LTS container or VM (never mount `/var/run/docker.sock` inside user sessions):

- **OS:** Ubuntu Server 24.04 LTS
- **Desktop:** `xfce4`, `xfce4-goodies`, `dbus-x11`
- **VNC Server:** `tigervnc-standalone-server` (bound to `127.0.0.1` inside the user sandbox with a randomized one-time session password)
- **WebSocket Proxy & Viewer:** `novnc` + `websockify` behind TLS (`wss://` only)
- **Installed Desktop Apps:** Firefox, Chromium, Thunar, `xfce4-terminal`, LibreOffice, GIMP, VLC

## 3. Required Control API Endpoints (`https://<your-domain>`)

All endpoints MUST verify the `Authorization: Bearer <token>` header and enforce session/path ownership on the server.

| Method & Path | Purpose |
| :--- | :--- |
| `GET /api/v1/servers/status` | Returns `{ online, nodeName, region, ubuntuVersion, desktopEnvironment, latencyMs, activeSessions, maxSessions, storageQuotaBytes, storageUsedBytes, installedApps, message }` |
| `POST /api/v1/sessions` | Accepts `{ resolution, desktopEnvironment, launchApp }`; starts an isolated XFCE4 + TigerVNC session and returns `SessionDto`. |
| `GET /api/v1/sessions/current` | Returns active/paused `SessionDto` for the authenticated user, or HTTP `404` when none exists. |
| `GET /api/v1/sessions/{sessionId}` | Returns `SessionDto` after verifying user ownership. |
| `POST /api/v1/sessions/{sessionId}/resume` | Resumes a paused session and returns updated `SessionDto`. |
| `POST /api/v1/sessions/{sessionId}/stop` | Terminates the user's TigerVNC/XFCE4 sandbox cleanly. |
| `POST /api/v1/sessions/{sessionId}/connection-ticket` | Issues a short-lived, single-use ticket: `{ sessionId, ticket, wsUrl, viewerUrl, expiresAtEpochMs, desktopEnvironment, resolution }`. `wsUrl` MUST use `wss://` and `viewerUrl` MUST use `https://`. |
| `GET /api/v1/files?path=~` | Lists files strictly inside the user's confined home directory (`~`), rejecting `..` or root escapes. |
| `POST /api/v1/files/upload-ticket` | Accepts `{ targetPath, fileName, sizeBytes, mimeType }`, checks quota, and returns `{ ticket, uploadUrl, expiresAtEpochMs, maxFileSizeBytes }`. |
| `POST /api/v1/files/download-ticket` | Accepts `{ remotePath }` and returns `{ ticket, downloadUrl, fileName, sizeBytes, mimeType, expiresAtEpochMs }`. |

## 4. Configuring the Android Client

1. Sign in to **Aura Desktop OS** on Android with Google Sign-In.
2. Open **Profile -> Desktop & Connection Settings**.
3. Enter your HTTPS Control API URL (for example, `https://gateway.example.com`) and tap **Save & Sync Preferences**.
4. Return to **Home** to view live Ubuntu node availability and launch or resume your XFCE4 desktop over noVNC.

## 5. Security Guarantees

- **HTTPS & WSS Only:** Cleartext HTTP/WS traffic and self-signed TLS bypasses are disabled at both network config and WebView layers.
- **No Permanent Passwords in APK:** Connection tickets are short-lived and requested dynamically per session.
- **Optional Supabase / Email Auth:** Firebase Google Sign-In is active out-of-the-box; to pair with Supabase Postgres/JWT or Firebase Email/Password, configure your provider in the Firebase/Supabase console and verify tokens server-side.
