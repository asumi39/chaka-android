# AGENTS.md — chaka-android · Agent Handoff Handbook

`chaka-android` is the native Android client for **Chaka** (`Kotlin`, `Jetpack Compose`, `VpnService`, Quick Settings Tile, Chrome Custom Tabs, `WebView`), embedding `ChakaCore.aar` compiled from `chaka-core/mobile`.

> Any AI agent taking over this repository should read this file together with `chaka-core/AGENTS.md`, `chaka-core/docs/ARCHITECTURE.md`, and `chaka-core/docs/DESIGN-SYSTEM.md`. No prior chat history is required.

## Ecosystem Map

| Repository | Visibility | Stack | Status |
| --- | --- | --- | --- |
| `asumi39/chaka-core` | Public (MIT) | Go 1.24 · `mihomo v1.19.36` · `sing-tun@v0.4.30` | **Production · `v0.2.0`** |
| `asumi39/chaka-macos` | Public (MIT) | SwiftPM · SwiftUI · AppKit · WKWebView | **Production · `v0.2.0`** |
| `asumi39/chaka-windows` | Public (MIT) | .NET 8 · WinUI 3 (`ARM64` + `x64`) · WebView2 · Inno Setup 6 | **Preview · `v0.2.0`** |
| `asumi39/chaka-linux` | Public (MIT) | Rust · GTK4 / Libadwaita · systemd | Scaffold |
| `asumi39/chaka-android` | Public (MIT) | Kotlin · Jetpack Compose · VpnService | **Preview · `v0.2.0`** |
| `asumi39/chaka-ios` | Public (MIT) | SwiftUI · `NEPacketTunnelProvider` | **Preview · `v0.1.9`** |

## Shared Product Principles & Non-Negotiable Invariants

- **"Less is More" minimalism** + **V2-2d Obsidian Indigo** palette (`#0E1320` canvas, `#161D2E` surface, `#4E77CE`/`#6E96E8` accent, `#41D1E0` glacier), Chakana emblem, and intentional country flag emojis.
- **Versioning policy**: Major/minor bumps (`X.Y.0`) are full-stack feature updates synchronized across all repositories; patch bumps (`X.Y.Z`) are per-repo bug fixes and do **not** bump unrelated repositories. Client CI / `build-core.sh` checks validate major.minor (`X.Y.*`) compatibility against `chaka-core`.
- **Zero hardcoded service domains**: Never embed private backend hostnames, IPs, or tokens in public code, tests, docs, or release notes. All runtime configuration, sync intervals, update feed URLs, minimum versions, and optional H5 announcements come from backend live runtime JSON (no manual update-source override UI).
- **Android single-VPN invariant**: Android permits only one active `VpnService`. Run **embedded `tsnet` Tailnet** exclusively inside `ChakaCore.aar` (no external `tailscaled` dependency), enforcing single-active multi-tailnet switching.
- **TUN FD handoff**: `ChakaVpnService` establishes the `VpnService` TUN interface (`172.19.0.1/30`, `fdfe:dcba:9876::1/126`, MTU `9000`), calls `addDisallowedApplication(packageName)`, wires `SocketProtector` and `updateSystemDNS`, and passes the detached FD directly into `ChakaCore.aar`.
- **4-tier HTTPS latency color scale**: `< 300 ms` green `#3ECF8E`, `300–699 ms` amber `#F0B429`, `700–1199 ms` warm orange `#F0883E`, `>= 1200 ms` / timeout red `#EF7A82`.
- **Trilingual UI**: `en`, `zh-Hans`, `zh-Hant` with automated key-set parity tests (`LocalizationTests`).
- **Post-sign-in startup defaults**: `autoConnectOnBoot` uses tri-state persistence (`AppPreferences`) — off before sign-in, auto-enabled once after sign-in when unset, and always respecting explicit user toggles.
- **Cross-platform release hygiene**: Publish LF-only `SHA256SUMS.txt` alongside `Chaka-<ver>-android-{arm64,x86_64,universal}.apk`.

## Repository Layout

- `scripts/build-core.sh`: Builds `app/libs/ChakaCore.aar` via pinned `gomobile`/`gobind` (`v0.0.0-20250606033058-a2a15c67f36f`, Go `1.24`, NDK `27.2.12479018`, `-tags with_gvisor,cmfa`).
- `app/src/main/java/xyz/asumi/chaka/protocol/ProtocolV1.kt`: Full 1:1 `chaka-core/protocol/v1` wire contract.
- `app/src/main/java/xyz/asumi/chaka/core/`: `LatencyTier`, `FlagCode`, `Localization`, `AppPreferences`, `AppUpdaterCore`, `CoreBridge`, `CoreClient`.
- `app/src/main/java/xyz/asumi/chaka/platform/AndroidPlatform.kt`: Obsidian Indigo Chrome Custom Tabs, clipboard, system settings intents.
- `app/src/main/java/xyz/asumi/chaka/updater/AndroidAppUpdater.kt`: Streaming HTTPS APK download, proxy fallback, SHA-256 verification, `FileProvider` install handoff.
- `app/src/main/java/xyz/asumi/chaka/vpn/`: `ChakaVpnService` (`specialUse` foreground service + `NetworkCallback` + `SocketProtector`) and `BootReceiver`.
- `app/src/main/java/xyz/asumi/chaka/tile/ChakaTileService.kt`: Quick Settings toggle synced with live `StateSnapshot`.
- `app/src/main/java/xyz/asumi/chaka/state/AppStore.kt` & `ChakaApplication.kt`: Process-wide observable state store.
- `app/src/main/java/xyz/asumi/chaka/ui/`: Obsidian Indigo theme, `ChakanaEmblem`, `PriorityBanner`, `DailyActivityStrip`, `BootstrapScreen`, `SignInScreen`, `DashboardScreen`, `SettingsSheet` (4 tabs), `AddTailnetSheet` (OAuth + Advanced), `AnnouncementDialog` (`WebView` + `--chaka-*` tokens + `window.chaka` bridge).
- `app/src/main/java/xyz/asumi/chaka/MainActivity.kt`: Edge-to-edge dark UI host, `VpnService.prepare` & `POST_NOTIFICATIONS` launchers, `chaka://auth` / `asumi://bind` deep links.
- `app/src/test/java/xyz/asumi/chaka/`: JVM unit tests (`LocalizationTests`, `ProtocolV1Tests`, `LatencyTierTests`, `FlagCodeTests`, `PreferencesTests`, `AppUpdaterTests`).
- `.github/workflows/ci.yml`: Builds `ChakaCore.aar`, runs unit tests, builds & verifies `arm64`/`x86_64`/`universal` APKs, generates LF `SHA256SUMS.txt`, and publishes tagged GitHub Releases.

## Build & Verification Commands

```bash
set -euo pipefail
./scripts/build-core.sh
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

## Known Pitfalls & Notes

- Pin `golang.org/x/mobile` to `v0.0.0-20250606033058-a2a15c67f36f` (`GOTOOLCHAIN=local`) so `chaka-core/go.mod` stays at `go 1.24`.
- `chaka-core/mobile` exports `Mobile.updateSystemDNS` (uppercase `DNS`) and `SocketProtector.protect(long)`; keep `CoreBridge.kt` aligned with `gomobile` output.
- Always keep `app/libs/*.aar` gitignored; CI compiles `ChakaCore.aar` cleanly from `asumi39/chaka-core`.
- **Optional release signing & package ID**: Optional release signing uses repository secrets `CHAKA_KEYSTORE_*` / `CHAKA_KEY_*`; without them CI signs preview builds with the debug keystore and verifies signatures via `apksigner verify`. Override `applicationId` at build time via `CHAKA_BUNDLE_ID` (fallback `CHAKA_APPLICATION_ID`, default `xyz.asumi.chaka`) while keeping Kotlin `namespace` neutral (`xyz.asumi.chaka`).

## Current Status & Next Steps

- **Current status**: `v0.2.0` preview (`Preview · v0.2.0`, build `3`, paired with `chaka-core v0.2.0`) — adds the hidden real-time **Debug Console** (`DebugConsoleSheet`, `ClientLogBuffer`, `logs.tail`/`logs.clear`/`logs.setLevel`, `RuntimeStats`, 5-tap version row trigger in Settings → Updates, auto-reset to `warn` core level on close, trilingual l10n), on top of dynamic `CHAKA_BUNDLE_ID` `applicationId`, Compose Obsidian Indigo UI, `ChakaCore.aar` TUN FD handoff, Quick Settings tile, `BootReceiver`, Chrome Custom Tabs OAuth, WebView announcement modal, and SHA-256 APK updater.
- **Next steps**:
  - Run real-device testing on Android ARM64 (VPN permission, TUN FD stability across Tailnet/network switches, Quick Settings tile, BootReceiver reconnect, Custom Tabs Tailscale OAuth, WebView announcement modal, hidden Debug Console, APK update install).
  - Configure a permanent release signing keystore in GitHub Actions secrets when graduating from preview.
