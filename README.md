<div align="center">

# ArrDock

**A fast, privacy-first Obsidian Bento cockpit for Sonarr, Radarr, qBittorrent, Jellyfin & Prowlarr.**

[![Android CI](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml/badge.svg)](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/MGS1994/arrdock?color=22D3EE&label=Release)](https://github.com/MGS1994/arrdock/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-22D3EE.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-10B981.svg)](#build-flavors)
[![Telemetry](https://img.shields.io/badge/Telemetry-Zero-10B981.svg)](#privacy--security)

*Open-source • Zero telemetry • Local EncryptedSharedPreferences vault • F-Droid ready*

</div>

---

## Overview

**ArrDock** brings the core controls of a self-hosted media stack into one lightweight (~1.68 MB R8-minified), dark-mode Android cockpit — crafted in an **Obsidian Bento** design language (`#07090F` deep canvas, frosted translucent cards, cyan/emerald accents, and tabular numerals so live stats never jitter).

## Features (`v1.6.0`)

### Obsidian Bento 2.0 Cockpit
- **Unified Hero Command Card** — Live ↓/↑ speeds, rolling 30-sample sparkline, 1-tap **Pause/Play All** & **Alt-Speed (Turtle Mode)** pills, and an embedded 4-service live latency strip.
- **Seamless Silent Background Refresh** — Updates numbers, progress bars, and sparkline smoothly in place without popping a refresh spinner on every poll. Manual pull-to-refresh shows a subtle `Updated` confirmation pill.
- **Dual-URL Auto-Switching (LAN ↔ Tailscale/Remote)** — Configure a Local URL and an optional Remote/Fallback URL per service. ArrDock automatically uses a 2s LAN probe, remembers the last working route, and resets on Wi-Fi / Cellular / VPN changes (`ConnectivityManager.NetworkCallback`).
- **Disk Space Warnings** — Deduplicated free-space overview across Sonarr & Radarr drives with exact `% free` and severity badges (amber `< 15%`, rose `< 5%`).
- **7-Day Upcoming Calendar** — Compact agenda combining Sonarr episodes and Radarr movie releases.
- **Queue Warnings with 1-Tap Remove & Blocklist** — Clear stuck Sonarr/Radarr queue items (`removeFromClient=true&blocklist=true`) directly from the Cockpit.
- **Jellyfin Pulse** — Active stream count, `Direct Play` / `Transcode` indicator, user/device/progress bar, **Recently Added** list, and 1-tap **Scan Library**.
- **Prowlarr Indexer Health (Optional 5th Service)** — Live healthy vs failing indexer summary with 1-tap **Test All**.

### Full Library & Content Management
- **Obsidian Poster Bento `Library` Tab (`Series` | `Movies` | `Add`)** — Browse with a **List ↔ 3-column Poster Grid** toggle, search-as-you-type, status filters, and sorting (`Title`, `Size`, `Progress`).
- **Privacy-First Poster Engine** — Zero extra dependencies (custom OkHttp + `LruCache` + 40 MB disk cache). Loads local `/api/v3/MediaCover` images with `X-Api-Key` / `?apikey=` first, falling back to `remoteUrl` *without* leaking your API key externally.
- **Show & Movie Details Sheets** — Poster header, overview, 4-pill action bar (**Search**, **Refresh**, **Monitor**, **Delete**), and **Update Quality Profile** support.
- **Expandable Seasons → Episodes** — Tap any season to view episodes with accurate states matching Sonarr (`Downloaded`, `Airs <date>`, `TBA`, `Missing`, `Unmonitored`), 1-tap **Monitor toggle**, **Auto Search**, and **Interactive Release Search / Manual Grab** (quality, size, seeders).
- **Sonarr Monitor Mode Picker on Add** — Choose Sonarr's exact monitor mode (`All`, `Future`, `Missing`, `Existing`, `Recent`, `Pilot`, `First Season`, `Last Season`, `Monitor Specials`, `Unmonitor Specials`, `None`), pick Quality Profile & Root Folder (remembered per service), and toggle **Search on Add**.
- **Safe Delete Dialog** — Shows disk space used, **Delete all files from disk** (default **OFF**), and **Add to import list exclusion** toggle.

### Queue, Widgets & System Integration
- **Fast Live Queue** — Dedicated Queue-only refresh (~50ms on LAN), search-as-you-type, filter chips, sort chips (`Speed`, `Progress`, `Name`, `ETA`, `Size`, `Ratio`), batch **Pause/Resume All** & **Reannounce Stalled**, and **instant 0ms optimistic delete**.
- **Torrent Details Sheet** — Tap any torrent to inspect seeds/peers/ratio/trackers, toggle **Sequential Download**, or set a **per-torrent download speed limit**.
- **2×1 Home-Screen Obsidian Bento Widget** — Live qBittorrent speeds and 1-tap **Alt-Speed** toggle right on your launcher.
- **Android Quick Settings Tile** — 1-tap qBittorrent Alt-Speed (Turtle Mode) toggle in the notification shade.
- **Subtle Haptic Feedback** — Tactile feedback on 1-tap controls.

### Updates, Backup & Security
- **Sleek Launch Update Popup** — Checks GitHub Releases once on launch (toggleable in Settings) and verifies downloaded APKs against `SHA256SUMS.txt` before opening the installer.
- **Encrypted Local Vault** — All service URLs, API keys, and passwords are persisted synchronously (`.commit()`) via `EncryptedSharedPreferences`.
- **Optional AES-256-GCM Backup Encryption** — Export/import config JSON locally with an optional PBKDF2-derived passphrase.
- **Optional Biometric / Device Credential Lock** — Require fingerprint, face, or PIN when opening ArrDock.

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
