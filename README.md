# chaka-android

Native Android client for **Chaka** (`Kotlin` + `Jetpack Compose` + `VpnService` + Quick Settings Tile), embedding `ChakaCore.aar` built from `chaka-core/mobile`.

## Key Constraints

- Single VPN rule on Android: runs **embedded `tsnet` Tailnet** exclusively (no external `tailscaled` dependency).
- `ChakaVpnService` establishes the TUN interface and passes `tunFd` + app-private `filesDir` into `ChakaCore.aar`.
- `ChakaTileService` provides a one-tap Quick Settings toggle using the monochrome Chakana glyph.
