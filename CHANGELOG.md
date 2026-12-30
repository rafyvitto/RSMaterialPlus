# Changelog

All notable changes to RS Material+ are listed here. Versions follow the app's `versionName`;
alpha builds are published as GitHub pre-releases.

## [0.1.2-alpha] - 2026-12-30

### Improved
- **Modernized Foldate-inspired Settings (`SettingsFoldateKit.kt`, `SettingsScreen.kt`):**
  - Ported the adaptive Foldate Settings UI kit from [LauncherMaterialPlus commit `7b34516`](https://github.com/rafyvitto/LauncherMaterialPlus/commit/7b34516ba7420e1f024575c79f2efb1de37fea5e) — uppercase section kickers, `24.dp` grouped cards, `32.dp` tinted `IconTile`s, `60.dp` inset hairlines, right-aligned live values, raised segmented pill tracks, wrap choice pills, and a luminous active-style **Hero Banner** that adapts dynamically across all 4 design systems (Material 3 Expressive, Aurora Expressive, Material 3 Frosted, and Liquid Glass).
  - Organized Settings into a centered `720.dp` readable column with grouped **Design system**, **Theme & colors**, **RustDesk server**, **Identity & access**, **Video & performance**, and **System** cards showing live latency RTT, stream resolution/FPS, Accessibility status, and installed app version.
- **Upgraded Welcome onboarding & studio-grade feature showcase (`WelcomeScreen.kt`, `WelcomeFeatureShowcase.kt`):**
  - Upgraded onboarding chrome with a quiet monospace step eyebrow, animated segmented pill step progress track, centered `720.dp` column, hairline-divided bottom bar, live style Hero Banner, and grouped `24.dp` option & permission cards.
  - Added an interactive obsidian studio feature showcase with pill tabs, Play/Pause toggle, reduced-motion support, and 5 animated mini-device renders (**Share & ID**, **Full Remote Control**, **HEVC & Direct LAN :21118**, **E2E NaCl Security & Version Match**, and **Four Design Systems** cross-morph).

## [0.1.1-alpha] - 2026-12-29

### Added
- **GitHub in-app updater** (ported from [LauncherMaterialPlus commit `1b47625`](https://github.com/rafyvitto/LauncherMaterialPlus/commit/1b47625d179b95ef8a28ed87615ac853fde60cf3)):
  - **Proactive update dialog (`GitHubUpdateDialog.kt`, `RSApp.kt`):** automatically checks `rafyvitto/RSMaterialPlus` GitHub Releases (including `-alpha` pre-releases) at most once every 12 hours after onboarding completes (paused during active remote viewer sessions) and presents a Material 3 Expressive dialog with formatted release notes, **Update now**, **Later** (dismisses for the session), **Skip version** (persisted), and a manual browser download fallback.
  - **Live in-app APK download & install (`InAppApkInstaller.kt`, `GitHubUpdateChecker.kt`, `AndroidManifest.xml`):** streams release APKs into `cacheDir/updates/` with live progress and cancellation, verifies the archive's `packageName` matches `com.rafyvitto.rsmaterialplus` before installing, guides users through the one-time Android **Install unknown apps** permission with automatic install resume on return, and installs via Android's `PackageInstaller` session API (with Android 12+ `USER_ACTION_NOT_REQUIRED` self-update support and a `FileProvider` fallback).
  - **Settings → About update card (`AboutScreen.kt`):** checks for updates on open (reusing the session cache), shows release notes, and shares the same live download/permission/install controls with **Recheck** and **Release page** actions.
- **Unit tests (`GitHubUpdateCheckerTest.kt`):** added 9 tests covering SemVer & `-alpha` pre-release ordering, `RSMaterialPlus` APK asset selection and HTTPS validation, draft filtering, 12-hour auto-check throttling & clock skew, skip/dismiss dialog visibility, APK filename sanitization, download progress math, and release-note cleanup (**18 unit tests passing**).

## [0.1.0-alpha] - 2026-12-28

First public alpha. RS Material+ combines the Material 3 Expressive multi-engine UI from
[ContactsMaterial+](https://github.com/rafyvitto/ContactsMaterialPlus) with a native Kotlin
implementation of the open-source [RustDesk](https://github.com/rustdesk/rustdesk) remote support protocol.

### Added
- **Host & screen sharing (Share tab):**
  - Persistent 9-digit RustDesk ID, rotating one-time password, permanent password mode, and one-tap copy / Android Share Sheet invite.
  - Hardware screen capture (`MediaProjection` + `VirtualDisplay` + async `MediaCodec`) hosted in `RemoteSupportHostService` with an ongoing foreground notification and **Stop sharing** action.
  - Full remote device control via `RemoteControlAccessibilityService`: taps, smooth drags, long-presses, scroll swipes, keyboard text injection, volume keys, lock screen, and Back / Home / Recents navigation.
  - Active session list with per-session disconnect and optional on-screen **Allow / Decline** confirmation prompt.
- **Controller & remote viewer (Connect & Recent tabs):**
  - Connect to any RS Material+ or RustDesk peer by 9-digit ID or **Direct LAN IP** (`:21118`).
  - Live hardware-decoded `SurfaceView` viewer with direct touch forwarding (60 Hz move coalescing), 1 Hz telemetry HUD (`H.265`/`H.264`, FPS, RTT latency, `LAN`, E2E lock), and collapsible floating remote-control dock (Back, Home, Recents, Keyboard input, Clipboard push, Volume, Lock, Refresh).
  - Recent remote devices history with Material 3 Expressive polygon avatars for quick reconnection.
- **Low-latency & picture quality engine:**
  - Hardware **HEVC (H.265)** negotiation with automatic **H.264** fallback, `KEY_LOW_LATENCY`, zero B-frames (`KEY_MAX_B_FRAMES = 0`), realtime priority, BT.709 full-range color, scaled `VirtualDisplay` DPI, and async `MediaCodec.Callback` pipelines.
  - Bounded video queue with clean IDR recovery on congestion and live RTT-adaptive bitrate scaling (`PARAMETER_KEY_VIDEO_BITRATE`).
  - High-speed pure-Kotlin NaCl stream crypto (**5-limb radix-2²⁶ Poly1305** + register-unrolled **Salsa20**), Ed25519 identity signatures, X25519 key exchange, BLAKE2b v1 split directional keys, and salted SHA-256 password auth.
  - Four stream quality presets: **Saver** (`540p / 24fps`), **Balanced** (`1080p / 3.5 Mbps / 30fps`), **Smooth 60** (`1080p / 6 Mbps / 60fps`), and **Ultra** (`1440p / 9 Mbps / 60fps`).
  - Public RustDesk (`rs-ny.rustdesk.com`) by default plus custom self-hosted `hbbs`/`hbbr`/public-key configuration with live connectivity test and **Direct LAN fast mode (port 21118)**.
- **Bidirectional app version check:** verifies that both connected RS Material+ peers run the exact same app version (`1.4.0+rsm-0.1.0-alpha`), while remaining compatible with external RustDesk desktop clients.
- **UI, design engines & onboarding:**
  - Guided 3-step Welcome flow (intro, live Design Engine picker, Accessibility & Notifications setup) with splash-held DataStore startup so the welcome screen never flashes after setup.
  - Four design systems ported from ContactsMaterial+: **Material 3 Expressive**, **Aurora Expressive** (with rim glow slider & scalloped badges toggle), **Material 3 Frosted**, and **Liquid Glass (AGSL)**.
  - **Deep Cookie** Material 3 Expressive adaptive launcher icon and Material You monochrome icon.
  - About screen with open-source foundation links and **Support me on Ko-fi** card.
- **Release & verification:**
  - R8 keep rules preserving Kotlin stdlib multifile-facade package names for clean release startup.
  - JVM unit test suite covering official RustDesk `hbb_common/src/tcp.rs` wire crypto vectors, 128 KB Poly1305/Salsa20 roundtrips, `BytesCodec` framing, Protobuf schemas, Direct LAN detection, and app version checks.

### Known limitations
- Audio streaming and file transfer are not implemented yet.
- On Android 13+, sideloaded builds require enabling **Allow restricted settings** in App Info before turning on the Accessibility Service.
- Both RS Material+ Android devices must run the same version (`0.1.0-alpha`) to connect.

[0.1.2-alpha]: https://github.com/rafyvitto/RSMaterialPlus/releases/tag/v0.1.2-alpha
[0.1.1-alpha]: https://github.com/rafyvitto/RSMaterialPlus/releases/tag/v0.1.1-alpha
[0.1.0-alpha]: https://github.com/rafyvitto/RSMaterialPlus/releases/tag/v0.1.0-alpha
