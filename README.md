<p align="center">
  <img src="docs/icon.svg" width="128" alt="RS Material+ Deep Cookie icon" />
</p>

<h1 align="center">RS Material+</h1>

<p align="center">
  A simple, private remote support app for Android built with Jetpack Compose and Material 3 Expressive,<br/>
  powered by the open-source <b>RustDesk</b> protocol and optional <b>Aurora Expressive</b>, <b>Material 3 Frosted</b> and <b>Liquid Glass</b> design systems.
</p>

<p align="center">
  <a href="https://github.com/rafyvitto/RSMaterialPlus/releases"><img src="https://img.shields.io/github/v/release/rafyvitto/RSMaterialPlus?include_prereleases&label=release&color=7c3aed" alt="Latest release" /></a>
  <a href="https://github.com/rafyvitto/RSMaterialPlus/stargazers"><img src="https://img.shields.io/github/stars/rafyvitto/RSMaterialPlus?style=social" alt="GitHub stars" /></a>
  <a href="https://ko-fi.com/rafyvitto"><img src="https://img.shields.io/badge/Ko--fi-Support%20development-ff5e5b?logo=ko-fi&logoColor=white" alt="Support on Ko-fi" /></a>
</p>

> [!WARNING]
> **RS Material+ is in active development.**
> Remote control requires Android's **Accessibility Service** and per-session **Screen Capture (`MediaProjection`)** consent. Only share your ID and password with people you trust, and stop sharing anytime from the app or persistent notification.

---

<p align="center">
  <img src="docs/feature-showcase.svg" width="920" alt="Animated feature showcase of RS Material+: Instant Host Sharing, Connect &amp; Direct LAN, Full Remote Control, Low-Latency HEVC Video Engine, and Four Expressive Design Systems" />
</p>

## Features

### Host & screen sharing (Share tab)
- **9-digit RustDesk ID & password:** share your ID and rotating one-time password (or a fixed permanent password) so a support agent can connect in seconds.
- **One-tap copy & share sheet:** copy your ID, password, Direct LAN IP, or send a combined invite message.
- **Full remote control via Accessibility Service:** translates remote touches, smooth drags, long-presses, scroll swipes, text typing, volume keys, lock screen, and **Back / Home / Recents** navigation natively on Android.
- **Session control & safety:** live active-session list with one-tap disconnect, optional on-screen **Allow / Decline** confirmation prompt even when the password matches, and an ongoing foreground notification with a **Stop sharing** action.
- **MediaProjection consent:** Android prompts every time you tap **Start sharing screen**, so your display is never captured silently.

### Remote control viewer (Connect & Recent tabs)
- **Control another Android or RustDesk device:** enter a 9-digit RustDesk ID or a **Direct LAN IP** (`192.168.x.x`) plus password to view and control the remote screen in real time.
- **Direct touch & floating control dock:** tap and drag directly on the live stream, plus quick controls for **Back**, **Home**, **Recents**, **Remote Keyboard** text injection, **Clipboard push**, **Volume Up/Down**, **Lock Screen**, and **Refresh Video**.
- **Live telemetry HUD:** collapsible top pill showing E2E encryption lock status, active codec (`H.265` / `H.264`), live FPS, round-trip latency (`ms`), and `LAN` indicator.
- **Recent devices:** saves devices you've connected to with Material 3 Expressive polygon avatars for one-tap reconnection.

### Low-latency & picture quality engine
- **Hardware HEVC (H.265) & H.264 `MediaCodec`:** negotiates hardware H.265 (~35–45% sharper UI text at the same bitrate) with automatic fallback to H.264, `KEY_LOW_LATENCY`, zero B-frames (`KEY_MAX_B_FRAMES = 0`), realtime priority, BT.709 full-range color, scaled `VirtualDisplay` DPI, and asynchronous `MediaCodec.Callback` pipelines.
- **Adaptive bitrate & clean congestion recovery:** dynamically scales bitrate (`PARAMETER_KEY_VIDEO_BITRATE`) from live send latency and uses a bounded frame queue that requests a fresh IDR keyframe on congestion instead of dropping P-frames silently.
- **High-speed pure-Kotlin NaCl crypto:** constant-time **5-limb radix-2²⁶ Poly1305** and register-unrolled **Salsa20** (~30× faster than byte-limb loops, verified against RustDesk's official `hbb_common/src/tcp.rs` wire vectors).
- **Direct LAN fast mode (port `21118`):** bypasses WAN relays on the same Wi-Fi/LAN for sub-20 ms latency and uncapped high-clarity bitrates, alongside full public and self-hosted RustDesk `hbbs`/`hbbr` support.
- **Four quality presets:** **Saver** (`540p / 24fps`), **Balanced** (`1080p / 3.5 Mbps / 30fps`), **Smooth 60** (`1080p / 6 Mbps / 60fps`), and **Ultra** (`1440p / 9 Mbps / 60fps`).

### Security & version verification
- **End-to-end encryption:** Ed25519 identity signatures (`SignedId`), ephemeral X25519 key exchange (`PublicKey`), BLAKE2b v1 transcript-bound directional split keys, XSalsa20-Poly1305 authenticated stream cipher, and salted SHA-256 password challenge-response.
- **Bidirectional app version check:** encodes the RS Material+ version as SemVer build metadata (`1.4.0+rsm-1.0.0`) and verifies both RS Material+ peers run the same version before opening a session, while keeping compatibility with standard RustDesk desktop clients.

### Guided welcome & design customization
- **3-step Welcome flow & studio showcase:** opens with an interactive obsidian studio mini-device feature tour (Share & ID, Full Control, HEVC & Direct LAN, E2E Security, and live Design System cross-morph), lets you pick your Design Engine live, and walks you through enabling the Accessibility Service (including Android 13+ Restricted Settings) and Notifications. Persisted via DataStore with splash-held startup so the welcome screen never flashes once setup is finished.
- **Four design systems** (Settings → Appearance → Design system), ported directly from [ContactsMaterial+](https://github.com/rafyvitto/ContactsMaterialPlus):
  - **Material 3 Expressive:** solid tonal surfaces with 6-spring motion and shape-morphing controls.
  - **Aurora Expressive:** velvet aubergine surfaces, scalloped M3E badges, and luminous orchid-to-cyan gradient rims with adjustable rim glow.
  - **Material 3 Frosted:** milky frosted acrylic over a soft color backdrop powered by Haze 2.
  - **Liquid Glass:** refractive AGSL glass with highlights that react to the tilt of your phone.
- **Light / Dark / System** theme, dynamic wallpaper or preset **Accent colors** with cookie-morph swatches, **Palette styles** (Tonal Spot, Vibrant, Expressive, Pastel, Monochrome, Pitch Black AMOLED), **Rounded / Squared** navigation bars, and a **Deep Cookie** adaptive + Material You monochrome launcher icon.

### Settings
- **Appearance:** theme, design system, Aurora rim glow & scalloped badges, bar shape, accent color, and color style.
- **RustDesk server:** switch between public RustDesk (`rs-ny.rustdesk.com`) and custom self-hosted `hbbs` ID server, `hbbr` relay server, and public key, with a built-in latency test.
- **Security & remote access:** device name, 9-digit ID regeneration, password mode (One-time / Permanent / Both), permanent password, auto-accept & confirmation prompt toggles, HEVC (H.265) toggle, Direct LAN (`:21118`) toggle, stream quality preset, and keep-screen-awake.
- **About:** app info, **GitHub in-app updater** (proactive 12-hour release checks, live APK download progress, package verification, and `PackageInstaller` self-updates), **Support me on Ko-fi** card, and open-source foundation links.

## Requirements

- **Android 8.0 (API 26)** or newer (AGSL Liquid Glass shaders require Android 13+; older devices gracefully use the frosted/tonal fallback).
- **Accessibility Service** (`RS Material+ Remote Control`) enabled on the host device for full remote touch, typing, and navigation control. On Android 13+ with sideloaded APKs, open **App Info → ⋮ → Allow restricted settings** first if Android greys out the toggle.
- **Screen capture (`MediaProjection`)** permission granted when tapping **Start sharing screen**.

## Install

Download the signed APK from the [Releases](https://github.com/rafyvitto/RSMaterialPlus/releases) page (or build from source below) and install it on both Android devices. Once installed, RS Material+ checks GitHub Releases automatically every 12 hours and can download and install future updates directly in-app (or manually from **Settings → About**).

## Build from source

1. Clone the repo and open it in a recent Android Studio:
   ```sh
   git clone https://github.com/rafyvitto/RSMaterialPlus.git
   ```
2. Build a debug APK:
   ```sh
   ./gradlew :app:assembleDebug
   ```
   For a signed release build (`./gradlew :app:assembleRelease`), place a git-ignored `keystore.properties` file in the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Without it, release builds come out unsigned.
3. Run the unit test suite (including official RustDesk wire crypto vectors, 128 KB Poly1305/Salsa20 tests, Protobuf roundtrips, Direct LAN detection, and version checks):
   ```sh
   ./gradlew :app:testDebugUnitTest
   ```

**Tech stack:** Kotlin, Jetpack Compose, Material 3 (Expressive), Material 3 Adaptive, Android `MediaProjection`, hardware `MediaCodec` (H.265/H.264), `AccessibilityService`, DataStore, `graphics-shapes`, Haze 2, native RustDesk wire protocol (`hbbs`/`hbbr`/NaCl).

## Support

RS Material+ is free and open source. If you enjoy it, you can support development on [Ko-fi](https://ko-fi.com/rafyvitto).

## Credits

RS Material+ builds on and draws inspiration from these open-source projects:

- **[RustDesk](https://github.com/rustdesk/rustdesk)** & **[hbb_common](https://github.com/rustdesk/hbb_common)**: the open-source remote desktop protocol (`rendezvous.proto`, `message.proto`, `BytesCodec`, `hbbs`/`hbbr` relay architecture, E2E NaCl stream handshake, and Android `InputService` gesture model) (AGPL-3.0 / MIT).
- **[ContactsMaterial+](https://github.com/rafyvitto/ContactsMaterialPlus)**: my contacts app, and the foundation for RS Material+'s Deep Cookie icon language, Aurora Expressive theme, Settings layout, About & Ko-fi card, and floating glass navigation (GPL-3.0).
- **[MotoFoldCher / LauncherMaterialPlus](https://github.com/rafyvitto/MotoFoldCher)**: base for the theming engine, Material 3 Expressive components and 6-spring motion system, color styles, typography, and the Frosted & Liquid Glass design systems (GPL-3.0).
- **[QWEA0 / Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android)**: the Liquid Glass lens-rim AGSL shader (rounded-rectangle SDF refraction and dispersion) and gravity-sensor specular light controller, ported via MotoFoldCher (MIT License).
- **[Chris Banes / Haze](https://github.com/chrisbanes/haze)**: real-time backdrop blur (`hazeBlur`) and refractive glass (`hazeGlass`) powering the Frosted and Liquid Glass surfaces (Apache License 2.0).
- **[marodriguezd / material-3-frosted](https://github.com/marodriguezd/material-3-frosted)**: Material 3 Frosted design guidelines behind the Frosted design system (MIT License).
- **[kotlalipopus / Expressive-launcher](https://github.com/kotlalipopus/expressive-launcher)**: Liquid Glass and Material 3 Expressive design tokens and specular chrome that inspired MotoFoldCher's glass styling (MIT License).
- **[AndroidX / Jetpack Compose & Material 3](https://developer.android.com/jetpack/androidx)** (Apache License 2.0).

Each project above keeps its own license. Please see the linked repositories for full license texts and copyright notices.

## Status

This is a personal project in active development. Issues, testing feedback, and pull requests are welcome. See [CHANGELOG.md](CHANGELOG.md) for what changed in each release.
