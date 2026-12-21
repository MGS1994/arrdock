# ArrDock Roadmap

## Shipped Releases
- **`v1.0.0`** — Initial Obsidian Bento scaffold for Sonarr, Radarr, qBittorrent & Jellyfin
- **`v1.1.0`** — Sparkline graph, Test Connection, Quick Add picker, Jellyfin sessions, JSON backup, pull-to-refresh
- **`v1.2.0`** — Seamless silent background refresh, redesigned live Transfer tile, Queue search/sort/batch, Jellyfin Recently Added, remembered Add defaults, Quick Settings Alt-Speed tile, SHA-256 update verification, persistent signing
- **`v1.3.0`** — Obsidian Poster Bento `Library` tab (`Series` | `Movies` | `Add`), Option A custom OkHttp + `LruCache` `PosterLoader`, Details sheets, safe delete
- **`v1.3.1`** — Poster `/api/v3/MediaCover` + `?apikey=` + `remoteUrl` fallback, clickable Seasons → expandable Episodes list, 2-line titles, `No episodes` label, Clear Posters button
- **`v1.4.0`** — Dual-URL Local ↔ Remote fallback, Interactive Release Search & 1-tap Grab, 7-day Upcoming Calendar, Remove & Blocklist Queue Warnings
- **`v1.5.0`** — ProGuard serializer & synchronous `.commit()` vault fix, qBittorrent Dual-URL login/POST fix + 2s probe + `lastWorkingUrl` memory, optimistic 0ms torrent delete, fast Queue-only refresh, singleton `OkHttpClient` pools, accurate `EpisodeState` (`Downloaded`/`Missing`/`Airs`/`TBA`/`Unmonitored`), Obsidian Bento 2.0 Cockpit Hero Command Card, launch Update Bottom Sheet

- **`v1.6.0`** — `ConnectivityManager.NetworkCallback` LAN ↔ Tailscale auto-switch, optional AES-256-GCM passphrase-encrypted backup, subtle haptics, in-place `Configure` buttons, 2×1 Obsidian home-screen Speed widget, Torrent Details sheet (trackers/peers/Sequential/DL limit), Jellyfin `Direct Play`/`Transcode` + `Scan Library`, optional Prowlarr indexer health + `Test All`, Quality Profile update API, optional Biometric/Device Lock, Sonarr Monitor Mode Picker on Add + search-on-add toggle

---

## `v1.7.0` — Planned *(Waiting for go-ahead to start)*

1. **Share Magnet Links & `.torrent` Files into ArrDock** — Android share/open intent sending magnets or `.torrent` files straight to qBittorrent with category picker
2. **Jellyseerr / Overseerr Integration** *(Optional)* — view pending media requests and 1-tap Approve / Decline
3. **Sonarr & Radarr Activity / History Feed** — compact timeline of recently Grabbed, Imported, Upgraded, and Failed events
4. **qBittorrent Category & Tag Filtering + Move Save Path** — filter Queue by category (`anime`, `movies`, `sonarr`, `radarr`) and update category/save path
5. **Local Background Alerts** *(Zero Cloud / Zero Firebase)* — optional periodic `WorkManager` notifications for low disk space (`< 10%`), stalled/failed downloads, or service downtime
6. **Quality Profile Switcher UI inside Show / Movie Details** — expose the `updateQualityProfile()` API as selectable chips inside Details sheets
7. **Monitor Mode Editor on Existing Shows** — bring the 11-option Sonarr Monitor Mode picker into the Show Details sheet
8. **4×1 Service Health & Streams Home-Screen Widget** — companion widget showing live dots for Sonarr/Radarr/qBit/Jellyfin/Prowlarr + active streams count
9. **Bazarr Subtitle Status Tile** *(Optional)* — missing subtitle count + 1-tap missing subtitle search
10. **Accent Theme Picker (Cyan / Emerald / Violet / Amber)** — customize the Obsidian Bento highlight color in Settings while preserving `#07090F`
11. **Interactive Queue & Download Actions** — swipe/batch actions (pause/resume selected, change category/save path, set speed limits per torrent), plus a quick **Import / Blocklist** action for stalled or failed Sonarr/Radarr imports directly from the queue warning card
