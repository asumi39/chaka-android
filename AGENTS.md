# AGENTS.md — chaka-android · Agent Handoff Handbook

`chaka-android` is the native Android client scaffold for **Chaka** (`Kotlin`, `Jetpack Compose`, `VpnService`, Quick Settings Tile), designed to embed `ChakaCore.aar` compiled from `chaka-core/mobile`.

> Any AI agent taking over this repository should read this file together with `chaka-core/AGENTS.md`, `chaka-core/docs/ARCHITECTURE.md`, and `chaka-core/docs/DESIGN-SYSTEM.md`. No prior chat history is required.

## Ecosystem Map

| Repository | Visibility | Stack | Status |
| --- | --- | --- | --- |
| `asumi39/chaka-core` | Public (MIT) | Go 1.24 · `mihomo v1.19.36` · `sing-tun@v0.4.30` | **Production · `v0.1.0`** |
| `asumi39/chaka-macos` | Public (MIT) | SwiftPM · SwiftUI · AppKit · WKWebView | **Production · `v0.1.0`** |
| `asumi39/chaka-windows` | Public (MIT) | .NET 8 · WinUI 3 (`ARM64` + `x64`) · WebView2 · Inno Setup 6 | **Preview · `v0.1.0`** |
| `asumi39/chaka-linux` | Public (MIT) | Rust · GTK4 / Libadwaita · systemd | Scaffold |
| `asumi39/chaka-android` | Public (MIT) | Kotlin · Jetpack Compose · VpnService | **Scaffold (not yet released)** |
| `asumi39/chaka-ios` | Public (MIT) | SwiftUI · `NEPacketTunnelProvider` | Reserved scaffold |

## Shared Product Principles & Non-Negotiable Invariants

- **"Less is More" minimalism** + **V2-2d Obsidian Indigo** palette (`#0E1320` canvas, `#161E31` surface, `#7B9CFF` accent), Chakana emblem, and intentional country flag emojis.
- **Zero hardcoded service domains**: Never embed private backend hostnames, IPs, or tokens in public code, tests, docs, or release notes. All runtime configuration, sync intervals, update feed URLs, minimum versions, and optional H5 announcements come from backend live runtime JSON (no manual update-source override UI).
- **Android single-VPN invariant**: Android permits only one active `VpnService`. Run **embedded `tsnet` Tailnet** exclusively inside `ChakaCore.aar` (no external `tailscaled` dependency), enforcing single-active multi-tailnet switching.
- **TUN FD handoff**: `ChakaVpnService` establishes the `VpnService` TUN interface and passes `tunFd` + app-private `filesDir` directly into `ChakaCore.aar`.
- **4-tier HTTPS latency color scale**: `< 300 ms` green `#3ECF8E`, `300–699 ms` amber `#F0B429`, `700–1199 ms` warm orange `#F0883E`, `>= 1200 ms` / timeout red `#EF7A82`.
- **Trilingual UI**: `en`, `zh-Hans`, `zh-Hant` with key-set parity tests.

## Current Repository Layout

- `app/src/main/java/xyz/asumi/chaka/protocol/ProtocolV1.kt`: Wire models matching early `protocol/v1`.
- `app/src/main/java/xyz/asumi/chaka/vpn/ChakaVpnService.kt`: `VpnService` scaffold.
- `app/src/main/java/xyz/asumi/chaka/tile/ChakaTileService.kt`: Quick Settings tile scaffold.
- `app/src/main/res/drawable/`: `ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_qs_chaka.xml` (monochrome Chakana glyph).
- `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png`: V2-2d launcher icon.

## Known Pitfalls & Notes

- This repo does not yet contain Gradle wrapper/build scripts (`build.gradle.kts`, `settings.gradle.kts`, `AndroidManifest.xml`). Add those first before building APKs or running unit tests.
- Use `gomobile bind` against `chaka-core/mobile` to produce `ChakaCore.aar` (`arm64-v8a` primary, `x86_64` for emulators). Remember to call `ConfigureMobileMemory` so memory stays lean on mobile devices.
- Sync `ProtocolV1.kt` against `chaka-core/protocol/v1/types.go` (`UpdateInfo`, announcements, quota/activity, tailnet states).

## Current Status & Parity Roadmap

- **Current status**: Initial Kotlin scaffold + V2-2d adaptive icons (`582ddd7`). No release yet.
- **Next steps**:
  1. Add Gradle Kotlin DSL project files, `AndroidManifest.xml`, and GitHub Actions CI building `arm64-v8a` + `x86_64`.
  2. Integrate `ChakaCore.aar` from `chaka-core/mobile` with full `tunFd` lifecycle and foreground service notification.
  3. Build Jetpack Compose Obsidian Indigo UI (Bootstrap, SignIn, Dashboard, Settings, AddTailnet via Chrome Custom Tabs OAuth).
  4. Add WebView H5 announcement modal (`#0E1320`, injected `--chaka-*` tokens, `window.chaka` bridge), trilingual string resources with parity tests, and in-app APK update notifications with SHA-256 verification.
