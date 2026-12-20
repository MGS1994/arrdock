<div align="center">

# ArrDock

**A fast, privacy-first Obsidian Bento cockpit for Sonarr, Radarr, qBittorrent & Jellyfin.**

[![Android CI](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml/badge.svg)](https://github.com/MGS1994/arrdock/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-22D3EE.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-10B981.svg)](#build-flavors)
[![Telemetry](https://img.shields.io/badge/Telemetry-Zero-10B981.svg)](#privacy--security)

*Open-source • Zero telemetry • Local EncryptedSharedPreferences vault • F-Droid ready*

</div>

---

## Overview

**ArrDock** brings the core controls of a self-hosted media stack into one lightweight, dark-mode Android dashboard — designed in an **Obsidian Bento** aesthetic (`#07090F` deep canvas, frosted translucent cards, cyan/emerald accents, and tabular numerals so live stats never jitter).

## Features (v1.0.0)

- **4-Service Health Strip** — Live ping and latency indicators for **Sonarr**, **Radarr**, **qBittorrent**, and **Jellyfin** right at the top of the cockpit.
- **1-Tap Transfer Controls** — Real-time ↓/↑ speeds with global **Pause All / Resume All** and **Alt-Speed (Turtle Mode)** toggles.
- **Live Download Queue** — Filterable torrent queue (*All / Downloading / Seeding / Paused / Stalled*) with per-item pause/resume, reannounce, and delete (with file-deletion confirmation).
- **Disk Space Warnings** — Deduplicated free-space overview across Sonarr & Radarr drives with automatic severity badges (amber `< 15%`, rose `< 5%`).
- **Quick Search & Add** — Search movies (**Radarr**) or TV series (**Sonarr**) and add them with your default profile & root folder in one tap.
- **Jellyfin Pulse** — Compact glance card showing active stream count, library totals, and now-playing titles.
- **Opt-In In-App Updates** — Checks GitHub Releases only when you tap **Check for updates** in Settings (never polls in the background).

## Design Palette

| Role | Color | Hex |
| :--- | :--- | :--- |
| Canvas background | Obsidian | `#07090F` |
| Bento card surface | Frosted Slate | `#101521` (80% alpha) |
| Primary / Active / Network | Cyan | `#22D3EE` |
| Healthy / Ready / Seeding | Emerald | `#10B981` |
| Low disk / Alt-speed / Stalled | Amber | `#F59E0B` |
| Critical / Errors | Rose | `#F43F5E` |
| Jellyfin Pulse | Violet | `#A78BFA` |

## Privacy & Security

- **Zero telemetry:** No analytics, no crash-reporting SDKs, no Google Play Services, and no cloud sync.
- **Local-only vault:** Service URLs, API keys, and credentials are encrypted on-device with Android Keystore (`EncryptedSharedPreferences`, isolated behind `CredentialStore`).
- **Minimal permissions:** Only `INTERNET` and `ACCESS_NETWORK_STATE` on the F-Droid flavor (`REQUEST_INSTALL_PACKAGES` is isolated to the `github` flavor for opt-in self-updates).
- **No automatic backups:** `android:allowBackup="false"` keeps secrets off cloud backups.
- **Optional LAN self-signed TLS:** Per-service toggle for homelab reverse proxies.

## Build Flavors

| Flavor | In-App APK Install | Use Case |
| :--- | :--- | :--- |
| `github` | Enabled (`REQUEST_INSTALL_PACKAGES` + `FileProvider`) | Direct installs from GitHub Releases |
| `fdroid` | Disabled (links to release page; F-Droid manages updates) | Reproducible F-Droid builds |

## GitHub Actions & Releases

- **CI (`.github/workflows/ci.yml`):** Runs unit tests and builds both `github` and `fdroid` debug APKs on every push and PR to `main`.
- **Release (`.github/workflows/release.yml`):** Push a version tag (`v*`) to build release APKs for both flavors, generate `SHA256SUMS.txt`, and publish a GitHub Release automatically.
- **Auto-wired updater:** `GITHUB_REPO` is injected from `${{ github.repository }}` during CI/Release builds, so forks automatically check their own releases.

### Optional Signing Secrets

Add these repository secrets under **Settings → Secrets and variables → Actions** to produce signed release APKs:

| Secret | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.keystore` file |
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

## Roadmap

- Home-screen Bento widgets
- Optional Prowlarr / Bazarr / Lidarr tiles
- Encrypted config export / import
- Optional Tink + DataStore migration for `CredentialStore`

## License

Released under the [MIT License](LICENSE).
