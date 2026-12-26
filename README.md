<div align="center">

# ArrDock

**Your self-hosted media stack, docked in obsidian.**  
*A fast, privacy-first Android cockpit for Sonarr, Radarr, qBittorrent, Jellyfin, Prowlarr, Jellyseerr & Bazarr.*

[![Android CI](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml/badge.svg)](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/MGS1994/arrdock?color=22D3EE&label=Release)](https://github.com/MGS1994/arrdock/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-22D3EE.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-10B981.svg)](#build-flavors)
[![Telemetry](https://img.shields.io/badge/Telemetry-Zero-10B981.svg)](#privacy--security)

*Open-source • Zero telemetry • Local EncryptedSharedPreferences vault • F-Droid ready*

</div>

---

## Overview

**ArrDock** brings your entire self-hosted media stack into one lightweight (~2.6 MB R8-minified), dark-mode Android cockpit — crafted in **Obsidian Bento 3.0** (`#05070C` deep canvas or `#000000` pure OLED black, ambient radial glow, glass hairline cards, floating pill navigation, interactive Bezier sparklines, and tabular numerals so live stats never jitter).

## Screenshots

<p align="center">
  <table>
    <tr>
      <td align="center"><b>Cockpit</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_cockpit.png" width="230" alt="ArrDock Cockpit"/></td>
      <td align="center"><b>Library</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_library.png" width="230" alt="ArrDock Library"/></td>
      <td align="center"><b>Queue</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_queue.png" width="230" alt="ArrDock Queue"/></td>
    </tr>
    <tr>
      <td align="center"><b>Settings • Stack</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_settings_stack.png" width="230" alt="ArrDock Settings Stack"/></td>
      <td align="center"><b>Settings • App</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_settings_app.png" width="230" alt="ArrDock Settings App"/></td>
      <td align="center"><b>Settings • Vault</b><br><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_settings_vault.png" width="230" alt="ArrDock Settings Vault"/></td>
    </tr>
  </table>
</p>

## Features (`v2.1.1`)

### Obsidian Bento 3.0 Cockpit
- **Unified Hero Command Card** — Live ↓/↑ speeds, rolling 30-sample sparkline, 1-tap **Pause/Play All** & **Alt-Speed (Turtle Mode)** pills, and an embedded 4-service live latency strip.
- **Seamless Silent Background Refresh** — Lifecycle-aware polling (pauses in `ON_STOP`), updates numbers and sparkline smoothly in place, and surfaces a subtle `Updated` pill on manual pull-to-refresh.
- **Dual-URL Auto-Switching (LAN ↔ Tailscale/Remote)** — Configure a Local URL and an optional Remote/Fallback URL per service with 2s LAN probing and `ConnectivityManager.NetworkCallback` reset.
- **System Health & Queue Warnings** — Surfaces native `/api/v3/health` (and Prowlarr `/api/v1/health`) checks plus stuck queue warnings with 1-tap **Retry Import** and **Remove & Blocklist** (`removeFromClient=true&blocklist=true`).
- **Disk Space Warnings & 7-Day Calendar** — Deduplicated free-space overview across Sonarr & Radarr drives (`< 15%` amber, `< 5%` rose) and combined upcoming episodes/movies agenda.
- **Jellyfin Pulse + Stream Controls** — Active stream count, `Direct Play` / `Transcode` indicator, **Play/Pause**, **Stop**, and **Send Message** controls per active session, **Recently Added**, and 1-tap **Scan Library**.
- **Optional Integrations** — **Prowlarr** indexer health + `Test All`, **Jellyseerr / Overseerr** pending request Approve/Decline, **Bazarr** missing subtitle count + search, and **Recent Activity / History** feed.

### Full Library & Content Management
- **Obsidian Poster Bento `Library` Tab (`Series` | `Movies` | `Wanted` | `Add`)** — Compact search bar with collapsible **Filters & Sort** drawer, **persisted List ↔ 3-column Poster Grid** toggle, and dedicated **Wanted** tab (`Missing` & `Cutoff Unmet`) with batch **Search Selected**.
- **Real-Time Queue Status in Details** — Movie cards, Movie Details, and Season Episode lists show live Sonarr/Radarr queue states (`Downloading %`, `Importing`, `Waiting to Import`) instead of `Missing`.
- **Privacy-First Poster Engine** — Zero extra dependencies (custom OkHttp + `LruCache` + 40 MB disk cache). Loads local `/api/v3/MediaCover` images first, falling back to `remoteUrl` without leaking your API key externally.
- **Show & Movie Details Sheets** — Poster header, overview, 4-pill action bar, **Quick Command pills** (**Rescan Files**, **Rename**, **RSS Sync**), Quality Profile switcher, and 11-option Sonarr Monitor Mode editor.
- **Expandable Seasons → Episodes** — Accurate episode states, 1-tap **Monitor toggle**, **Auto Search**, and **Interactive Release Search / Manual Grab**.
- **Safe Delete Dialog** — Shows disk space used, **Delete all files from disk** (default **OFF**), and **Add to import list exclusion** toggle.

### Queue, Widgets & System Integration
- **Fast Live Queue** — Dedicated Queue-only refresh (~50ms on LAN), category filter chips, multi-select batch Pause/Resume, change category/save path, per-torrent UL/DL limits, and **instant 0ms optimistic delete**.
- **Magnet Links & `.torrent` File Sharing** — Share or open `magnet:` URIs and `.torrent` (`application/x-bittorrent`) files directly into ArrDock to upload to qBittorrent with an optional category.
- **Home-Screen Widgets & Shortcuts** — **2×1 Speed** widget (with live Alt-Speed toggle), **4×1 Service Health & Streams** widget, **Quick Settings Alt-Speed tile**, and **Launcher App Shortcuts** (`Queue`, `Search & Add`, `Wanted`, `Alt-Speed`).
- **Accent Theme Picker** — Customize the Obsidian Bento highlight color (`Cyan`, `Emerald`, `Violet`, `Amber`) while preserving `#07090F`.

### Updates, Backup & Security
- **Fail-Closed Launch Update Popup** — Checks GitHub Releases on launch (toggleable in Settings) and verifies APKs against `SHA256SUMS.txt` (failing closed if missing or mismatched, deleting partial downloads).
- **Encrypted Local Vault** — Service credentials persisted synchronously (`.commit()`) via `EncryptedSharedPreferences` with Keystore / `AEADBadTagException` recovery and per-service isolated OkHttp cookies.
- **Optional AES-256-GCM Backup Encryption** — Export/import config JSON locally with an optional PBKDF2-derived passphrase.
- **Strict Biometric / Device Credential Lock** — Gates UI rendering and background polling behind `BiometricPrompt`, re-locking when backgrounded.
- **Optional Local Alerts** — Zero-cloud alerts for low disk space, stalled downloads, or offline services.

---

## Installation Note (Google Play Protect)

Because `arrdock-github-*.apk` is sideloaded directly from GitHub Releases and includes `REQUEST_INSTALL_PACKAGES` for in-app self-updates, **Google Play Protect** may occasionally show *"Harmful app blocked — This app may be harmful"*. This is a common false positive for newly sideloaded open-source APKs (similar to Obtainium or NewPipe):

- **GitHub flavor (`arrdock-github-v*.apk`):** Tap **Install anyway** — releases are built transparently by GitHub Actions, signed with a persistent release key, and verified against `SHA256SUMS.txt` before installation.
- **F-Droid flavor (`arrdock-fdroid-v*.apk`):** Omits `REQUEST_INSTALL_PACKAGES` (pairs cleanly with **Obtainium** or **F-Droid** once listed).
- **Verify integrity anytime:** Compare the downloaded APK hash against `SHA256SUMS.txt` attached to each release.

---

## Design Palette

| Role | Color | Hex |
| :--- | :--- | :--- |
| Canvas background | Obsidian | `#07090F` |
| Bento card surface | Frosted Slate | `#101521` (80% alpha) |
| Primary / Active / Sonarr | Cyan | `#22D3EE` |
| Healthy / Downloaded / Radarr | Emerald | `#10B981` |
| Missing / Alt-speed / Warning | Amber | `#F59E0B` |
| Critical / Delete / Errors | Rose | `#F43F5E` |
| Jellyfin Pulse / Monitor | Violet | `#A78BFA` |

## Privacy & Security

- **Zero telemetry:** No analytics, no crash-reporting SDKs, no Google Play Services, and no cloud sync.
- **Local-only vault:** Encrypted on-device with Android Keystore (`EncryptedSharedPreferences`).
- **Minimal permissions:** Only `INTERNET` and `ACCESS_NETWORK_STATE` on the F-Droid flavor (`REQUEST_INSTALL_PACKAGES` is isolated to the `github` flavor for opt-in self-updates).
- **No cloud backups:** `android:allowBackup="false"` keeps secrets off cloud backups.
- **Shared singleton OkHttpClient pools:** Smooth scrolling, fast keep-alive connections, and optional per-service self-signed TLS for homelab reverse proxies.

## Build Flavors

| Flavor | In-App APK Install | Use Case |
| :--- | :--- | :--- |
| `github` | Enabled (`REQUEST_INSTALL_PACKAGES` + `FileProvider` + SHA-256 check) | Direct installs from GitHub Releases |
| `fdroid` | Disabled (links to release page; F-Droid / Obtainium manages updates) | Reproducible F-Droid builds |

## GitHub Actions & Releases

- **CI (`.github/workflows/ci.yml`):** Runs unit tests and builds both `github` and `fdroid` debug APKs on every push and PR to `main`.
- **Release (`.github/workflows/release.yml`):** Builds persistently signed, R8-minified APKs for both flavors, generates `SHA256SUMS.txt`, pulls release notes from `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and publishes GitHub Releases automatically on `v*` tags (and nightly builds on `main`).

### Signing Secrets

Configured under **Settings → Secrets and variables → Actions** for seamless in-place updates:

| Secret | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` keystore file |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

## Building Locally

```bash
# Run unit tests
gradle testGithubDebugUnitTest

# Build debug APKs for both flavors
gradle assembleGithubDebug assembleFdroidDebug
```

## License

Released under the [MIT License](LICENSE).
