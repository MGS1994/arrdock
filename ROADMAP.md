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
- **`v1.7.0`** — Share/open magnet links to qBittorrent with category picker, Interactive Queue (category filter chips, multi-select batch Pause/Resume, change category/save path, per-torrent UL/DL speed limits), Queue Warnings 1-tap Import/Scan + Remove & Blocklist, optional Jellyseerr/Overseerr request approval card, optional Bazarr subtitle health card, Sonarr & Radarr Activity/History feed, Quality Profile switcher chips & 11-option Sonarr Monitor Mode editor in Details sheets, 4×1 Service Health & Streams Obsidian widget, optional local alerts toggle, Accent Theme Picker (`Cyan`/`Emerald`/`Violet`/`Amber`)
- **`v1.7.1`** — Security & reliability hardening: strict `BiometricPrompt` App Lock gating UI & polling (re-locks on background, preserves tab across rotation), fail-closed self-updater SHA-256 verification (exact filename match, partial APK cleanup, pre-release handling, 120s timeout), Speed widget signature permission & `goAsync()` coroutines, `CredentialStore` Keystore/`AEADBadTagException` recovery & synchronous `clearAll()`, per-service isolated OkHttp cookies & deduplicated Dual-URL fallback, tightened HTTP 200 checks, lifecycle-aware polling (`ON_STOP`) + serialized `refresh()` + error snackbars, Release CI unit test & secret gates
- **`v1.8.0`** — Compact Library search bar with collapsible Filters & Sort drawer, persisted Grid/List view mode, real-time queue status (`Downloading %`, `Importing`, `Waiting to Import`) in Movie cards/details & Season episode lists, Library `Wanted` tab (`Missing` & `Cutoff Unmet`) with batch Search Selected, `.torrent` file picker/share intent (`application/x-bittorrent`) multipart upload to qBittorrent, System Health banner (`/api/v3/health` + Prowlarr `/api/v1/health`), quick action buttons (`Rescan Files`, `Rename`, `RSS Sync`), Jellyfin active stream controls (`Play/Pause`, `Stop`, `Send Message`), Launcher App Shortcuts (`Queue`, `Search & Add`, `Wanted`, `Alt-Speed`), `README.md` refresh
- **`v1.9.0`** — Active-first Cockpit Live Queue prioritization, compact Queue search bar & collapsible Filters/Sort/Category drawer, configurable Queue swipe actions (`Pause/Play`, `Delete`, `Reannounce`, `Off`) in Settings, sleek animated Background Activity progress bar inside Library & Show/Movie Details (`Search`, `Refresh`, `Rescan Files`, `Rename`, `RSS Sync`), instant cold-start `"Syncing…"` state + progressive streaming refresh, `actions/setup-java@v5` CI bump

---

## `v1.9.1` — Planned *(Remaining Power-User Tools)*

1. **Manual Import Browser (Sonarr & Radarr)** — expose `/api/v3/manualimport` so users can map mismatched/multi-part/wrong-season downloads to the right series/movie/episode from their phone
2. **Tag Management & Bulk Actions** — filter Library and Queue by Sonarr/Radarr tags (`anime`, `4k`, `kids`, etc.) and bulk-update Quality Profile, Root Folder, Monitor status, or Tags
3. **qBittorrent Ratio / Seeding Rules & Free-Space Auto-Pause** — per-tracker share ratio summary, inline global UL/DL limits, and local threshold option to auto-toggle Alt-Speed or pause downloads when disk free space drops below X GB
4. **Calendar Month View + `.ics` Export** — swipeable monthly grid with poster thumbnails and Android Calendar export / premiere reminders
5. **Background Alerts via `WorkManager`** *(Zero Cloud / Zero Firebase)* — optional periodic checks for low disk space, stalled downloads, or offline services even when ArrDock is closed
6. **Custom Local TLS / Self-Signed Cert Toggle** — easier LAN HTTPS support for Caddy, Nginx Proxy Manager, or Step-CA
7. **Customizable Cockpit Cards** — reorder/hide optional Cockpit sections

---

## `v2.0.0` — Planned *(Batch 3 — Major Architecture & New Services)*

1. **Multi-Instance Support (e.g., Sonarr + Sonarr-Anime, Radarr + Radarr-4K)** — evolve `Models.kt` / `CredentialStore` from one config per `ServiceType` to multiple named instances with backup migration
2. **SABnzbd / Transmission Support** *(Optional)* — alternate download client support alongside qBittorrent for Usenet or mixed setups
3. **Lidarr / Readarr Integration** *(Optional)* — music & books monitoring alongside Sonarr and Radarr
