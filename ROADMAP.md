# ArrDock Unified Plan — `v1.2.0`

All planned features from the previous `v1.2.0`–`v1.4.0` milestones combined into **`v1.2.0`**. Nothing is committed or pushed until confirmed.

---

## 1. Release Signing & Seamless In-App Updates (Top Priority)
- Generate a dedicated release keystore (`arrdock-release.jks`) with a strong password and store it in GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) matching `MGS1994/nodevigil`.
- Remove the debug-key fallback from release builds so every `v1.x.x` APK uses the exact same signature.
- Add APK **SHA-256 verification** inside `AppUpdater` before opening the Android package installer.
- Auto-populate GitHub Release notes from `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` + `SHA256SUMS.txt` (matching `nodevigil`).

## 2. Seamless Background Refresh (UX Fix)
- Split `isManualRefreshing` (user pull-to-refresh / refresh icon) from `isBackgroundSyncing` (silent polling loop).
- **Never** pop the `PullToRefreshBox` spinner on automatic background polls on Cockpit or Queue.
- Stop header subtitle flickering (`"Syncing local stack…"` → calm steady status like `"Live • 2s ago"` with a subtle breathing pulse dot).
- Keep numbers, progress bars, and sparkline animating smoothly in place with zero layout shift.
- Add battery-friendly backoff if a service is repeatedly unreachable, plus per-service polling toggle.
- Redesign the **live Transfer Bento tile** to match the height, spacing, and visual balance of the other dashboard tiles.

## 3. Queue & Search Upgrades
- **Queue Sorting:** Sort by Name, Progress, Speed, ETA, Size, or Ratio.
- **Batch Queue Actions:** 1-tap Pause / Resume / Reannounce all stalled or filtered torrents.
- **Debounced Search-as-You-Type** across Queue and Search tabs.
- **Remember Last Used Profile & Root Folder** per service (`SONARR` / `RADARR`) in Quick Add.
- **Manual *arr Queue Actions:** Remove stuck/failed Sonarr or Radarr queue items (with optional blocklist toggle).

## 4. Deeper Cockpit & Jellyfin Experience
- **Jellyfin Recently Added Row:** Latest 5 added movies/episodes inside the Jellyfin Pulse sheet.
- **Sonarr / Radarr Calendar & Wanted Strip:** Upcoming releases in the next 7 days + missing-count badge.
- **Custom Service Display Labels:** Optional friendly names (e.g., `"Anime Sonarr"`, `"4K Radarr"`).
- **Backup UX & Validation:** Clear feedback toast/status on JSON Export/Import cancel/success, plus optional passphrase encryption.

## 5. Android Widgets & Quick Settings
- **Home-Screen Obsidian Bento Widgets** (Glance/RemoteViews):
  - Compact 2×1 Speed + Alt-Speed toggle widget
  - 4×2 Cockpit mini-summary (4 service dots + ↓/↑ speed + active streams)
- **Quick Settings Tile:** 1-tap qBittorrent Alt-Speed (Turtle Mode) tile in Android's notification shade.

## 6. Ecosystem, Security & F-Droid Prep
- **Optional Companion Services:** Prowlarr (indexer health), Bazarr (subtitle queue), Lidarr / Readarr.
- **Credential Store Upgrade:** Migrate behind the existing `CredentialStore` interface from `EncryptedSharedPreferences` to **Tink + Android Keystore + DataStore**.
- **F-Droid Submission Prep:** Verify reproducible builds, add phone screenshots under `fastlane/metadata/android/en-US/images/phoneScreenshots/`, and prepare the `fdroiddata` MR metadata.
