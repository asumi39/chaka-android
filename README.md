# chaka-android

Native Android client for **Chaka** (`Kotlin`, `Jetpack Compose`, `VpnService`, Quick Settings Tile, Chrome Custom Tabs, `WebView`), embedding `ChakaCore.aar` compiled from `chaka-core/mobile`.

## Architecture

- **Single VPN engine**: Runs embedded `mihomo` + single-active embedded `tsnet` Tailnet exclusively inside `ChakaCore.aar` (no external `tailscaled` dependency).
- **TUN FD handoff**: `ChakaVpnService` establishes the `VpnService` TUN interface (`172.19.0.1/30`, `fdfe:dcba:9876::1/126`, MTU `9000`), calls `addDisallowedApplication(packageName)`, protects outbound sockets via `SocketProtector`, tracks underlying network DNS/reconciliation, and passes the detached FD directly to `ChakaCore.aar`.
- **V2-2d Obsidian Indigo UI**: Canvas `#0E1320`, surface `#161D2E`, Cobalt `#4E77CE` / `#6E96E8`, Glacier `#41D1E0`, D4-symmetric Chakana emblem, 4-tier HTTPS latency grading, 14-day activity strip, 4-tab Settings sheet, official Tailscale browser OAuth, and trilingual localization (`en`, `zh-Hans`, `zh-Hant`).
- **Live runtime config & updates**: Endpoints, sync intervals, update feeds, minimum versions, and optional H5 announcement modals come from backend runtime JSON. In-app APK updates verify SHA-256 before handing off to Android's package installer.
- **Post-sign-in startup defaults**: Auto-connect on boot stays off before sign-in, auto-enables once after sign-in when unset, and always honors explicit user toggles.

## Build & Test

Prerequisites: JDK 21, Go 1.24, Android SDK (`platforms;android-35`, `build-tools;35.0.0`), Android NDK `27.2.12479018`, and a sibling checkout of `chaka-core` (or set `CHAKA_CORE_DIR`).

```bash
set -euo pipefail

# 1. Build ChakaCore.aar (arm64-v8a + x86_64)
./scripts/build-core.sh

# 2. Run JVM unit tests (including trilingual key-set parity)
./gradlew testDebugUnitTest

# 3. Build release APKs (arm64-v8a, x86_64, universal)
./gradlew assembleRelease
```

Optional release signing uses `CHAKA_KEYSTORE_PATH`, `CHAKA_KEYSTORE_PASSWORD`, `CHAKA_KEY_ALIAS`, and `CHAKA_KEY_PASSWORD` (falling back to the debug keystore for unsigned CI preview builds).
