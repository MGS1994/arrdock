# ArrDock Roadmap

## Shipped Releases
- **`v1.0.0`** — Initial Obsidian Bento scaffold for Sonarr, Radarr, qBittorrent & Jellyfin
- **`v1.1.0`** — Sparkline graph, Test Connection, Quick Add picker, Jellyfin sessions, JSON backup, pull-to-refresh
- **`v1.2.0`** — Seamless silent background refresh, redesigned live Transfer tile, Queue search/sort/batch, Jellyfin Recently Added, remembered Add defaults, Quick Settings Alt-Speed tile, SHA-256 update verification, persistent signing
- **`v1.3.0`** — Obsidian Poster Bento `Library` tab (`Series` | `Movies` | `Add`), Option A custom OkHttp + `LruCache` `PosterLoader`, Details sheets, safe delete
- **`v1.3.1`** — Poster `/api/v3/MediaCover` + `?apikey=` + `remoteUrl` fallback, clickable Seasons → expandable Episodes list, 2-line titles, `No episodes` label, Clear Posters button
- **`v1.4.0`** — Dual-URL Local ↔ Remote fallback, Interactive Release Search & 1-tap Grab, 7-day Upcoming Calendar, Remove & Blocklist Queue Warnings
- **`v1.5.0`** — ProGuard serializer & synchronous `.commit()` vault fix, qBittorrent Dual-URL login/POST fix + 2s probe + `lastWorkingUrl` memory, optimistic 0ms torrent delete, fast Queue-only refresh, singleton `OkHttpClient` pools, accurate `EpisodeState` (`Downloaded`/`Missing`/`Airs`/`TBA`/`Unmonitored`), Obsidian Bento 2.0 Cockpit Hero Command Card, launch Update Bottom Sheet

---

## `v1.6.0` — Planned *(Waiting for go-ahead to start)*

1. **Auto-switch LAN ↔ Tailscale on network change** (`ConnectivityManager.NetworkCallback` resets `lastWorkingUrl` on Wi-Fi / Cellular / VPN change)
2. **Passphrase-encrypted JSON backup** (optional AES-256-GCM encryption for exported config backups)
3. **Subtle haptic feedback on 1-tap controls** (Pause/Resume, Alt-Speed, Grab release, Delete confirm)
4. **In-place setup shortcuts on empty tabs** (1-tap `Configure` button in Queue & Library empty states)
5. **Home-Screen Obsidian Bento Widgets** (2×1 live speed + Alt-Speed toggle widget & 4×1 service health dot strip)
6. **Torrent Details Sheet** (trackers, peers, ratio, share limit, Sequential Download toggle, per-torrent speed limit)
7. **Jellyfin `Direct Play` / `Transcode` Badge + `Scan Library` button** inside the Jellyfin Pulse sheet
8. **Prowlarr Indexer Health Tile** (optional 5th service showing healthy vs failing/throttled indexers + 1-tap `Test All`)
9. **Change Quality Profile / Root Folder on existing Shows & Movies** right inside the Details sheet
10. **Optional Biometric App Lock** (fingerprint / face unlock toggle in Settings)
11. **Monitor Mode Picker when Adding (and Editing) Sonarr Shows** — choose Sonarr's exact `monitor` options (`All Episodes`, `Future Episodes`, `Missing Episodes`, `Existing Episodes`, `Recent Episodes`, `Pilot Episode`, `First Season`, `Last Season`, `Monitor Specials`, `Unmonitor Specials`, `None`) plus an option to search immediately on add
