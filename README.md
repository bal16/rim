# Rim

[![CI](https://github.com/bal16/rim/actions/workflows/ci.yml/badge.svg)](https://github.com/bal16/rim/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/bal16/rim?style=flat-square)](https://github.com/bal16/rim/releases/latest)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031--35)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%20You-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/Network-100%25%20Offline-0F9D58?style=flat-square)
![Banking Safe](https://img.shields.io/badge/M--Banking-Safe%20(No%20Shizuku%20%2F%20No%20Accessibility)-success?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

**Rim** (`dev.blly.rim`) is a Pixel-first, 100% pure-Kotlin Android utility that brings a Samsung-style **Hybrid Edge Volume Gesture & Mini Floating Slider** to standard Android devices—without Shizuku, ADB, root, `AccessibilityService`, or `INTERNET` permission—keeping it safe alongside mobile banking and finance apps.

---

## Beta Feedback

Trying Rim? Your feedback helps validate the 1.0 release across devices. Please fill in the [7-day beta feedback form](https://forms.gle/vMvxJpMUAx3nYSSN6) (about 5–8 minutes, voluntary).

---

## Key Features

- **Hybrid Edge Interaction**
  - **Vertical Drag**: Slide up or down directly on the edge handle to adjust **Media** volume in real time with subtle haptic ticks (`CLOCK_TICK`) and a lightweight `MiniVolumePillView` readout.
  - **Tap**: Toggle the Material You **Floating Volume Panel** (Media slider, Mute/Unmute, and expandable **Ring**, **Alarm**, and **Notification** sliders), synced live with hardware volume keys and auto-dismissed on timeout or outside touch. The panel can be turned off entirely in Settings with the **Floating Volume Panel** switch while the edge handle and drag gesture keep working.
  - **Long-Press (450 ms)**: Drag the handle directly to any vertical position—or snap across left/right edges—and persist automatically.
  - **Quick Settings tile**: Add the **Rim** tile to the Quick Settings panel to toggle the overlay from anywhere; long-press the tile to open Rim's settings.
- **Permissions & Onboarding**
  - **Display Over Other Apps** explanation dialog before opening Android Settings, with ordered fallbacks if the device has no overlay-settings screen, and the overlay enables itself automatically once you grant the permission and return.
  - **Floating panel shortcut**: the expanded panel header has a Settings button that opens Rim directly.
- **Pixel Full-Screen Gesture Safety**
  - Registers `ViewCompat.setSystemGestureExclusionRects` strictly `<= 200dp` (configurable `60dp–160dp`), leaving >80% of screen edges free for Pixel's native Back gesture.
  - Immediately yields horizontal swipes (`|dx| > |dy|`) to the system Back gesture.
  - Excludes status bar, navigation gesture bar, and display cutout insets, and shifts dynamically above the software keyboard (`IME`) when open.
- **Custom Edge Templates & 0%–100% Opacity**
  - Choose between **Pill**, **Thin Line**, **Edge Tab** (Samsung-style grip), or **Ghost** (invisible at idle, reveals on touch), with opacity ranging from `0% (Hidden)` to `100%`.
- **Customizable Floating Panel Styles**
  - Switch between **Solid** (Material You), **Liquid Glass** (translucent surface with a top-lit gradient rim, soft sheen and fine grain, plus a light dim behind the panel for contrast; system-wide blur is intentionally not requested), **Transparent**, **AMOLED Dark**, and **Tinted**.
- **Clean Systray Notification UX**
  - On Android 13+, `EdgeOverlayService` runs cleanly without requiring `POST_NOTIFICATIONS` permission at onboarding, keeping the status bar clutter-free, plus a 1-tap shortcut to manage/hide the notification channel.

---

## Updates

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22dev.blly.rim%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fbal16%2Frim%22%2C%22author%22%3A%22bal16%22%2C%22name%22%3A%22Rim%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5Erim-%5B0-9%5D%2B%5C%5C%5C%5C.%5B0-9%5D%2B%5C%5C%5C%5C.%5B0-9%5D%2B%5C%5C%5C%5C.apk%24%5C%22%7D%22%7D"><img src="docs/assets/obtainium-badge.png" alt="Get it on Obtainium" height="48"></a>

Tap the badge to add Rim to [Obtainium](https://github.com/ImranR98/Obtainium)
with the repo URL and signed-APK filter pre-filled (opens Obtainium's
confirmation screen; Obtainium must already be installed). Rim itself stays
completely offline and cannot update itself.

1. Install Obtainium once and allow it to install unknown apps.
2. Either tap the badge above, or in Obtainium tap **Add App** and add
   `https://github.com/bal16/rim` with APK regex filter
   `^rim-[0-9]+\.[0-9]+\.[0-9]+\.apk$` (excludes `-debug.apk`).
3. New releases then download and install over the existing app, keeping your
   settings. Manual download from GitHub Releases and `SHA256SUMS`
   verification remain available as a fallback.

## User Guide

See [docs/user-guide.md](docs/user-guide.md) for installation, first-run
permissions, gesture usage, settings, OEM troubleshooting, and privacy notes.

---

## Architecture

Rim uses a **Hybrid View + On-Demand ComposeView** architecture: the 24/7 edge handle and drag readout pill are plain Android `View` subclasses (zero Compose overhead at idle), while the floating panel is mounted on demand via `OverlayLifecycleOwner` and destroyed immediately on dismiss.

```mermaid
flowchart LR
    UI["MainActivity (SettingsScreen)"] --> Repo["SettingsRepository (DataStore)"]
    Repo --> Service["EdgeOverlayService (specialUse FGS)"]
    Service --> Handle["EdgeHandleView (24/7 View)"]
    Service --> Pill["MiniVolumePillView (Drag View)"]
    Service --> Panel["FloatingVolumePanel (On-Demand ComposeView)"]
    Owner["OverlayLifecycleOwner"] -.-> Panel
    Handle -->|"Vertical Drag / Tap"| Service
    Service --> Audio["VolumeController (AudioManager, DND-safe)"]
    Observer["VolumeChangeObserver"] -->|"System Volume Sync"| Service
```

### Edge Gesture State Machine

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> PENDING: "onDown (x, y, time)"
    PENDING --> IGNORED_HORIZONTAL: "abs(dx) > slop and abs(dx) > abs(dy) -> Yield to Pixel Back"
    PENDING --> DRAGGING: "abs(dy) >= slop and abs(dy) >= abs(dx)"
    PENDING --> REPOSITIONING: "Long-Press (450 ms)"
    PENDING --> IDLE: "onUp: <= 300 ms -> Toggle Floating Panel; else idle"
    PENDING --> IDLE: "onCancel"
    DRAGGING --> DRAGGING: "onMove -> VolumeStep (+1 / -1)"
    DRAGGING --> IDLE: "onUp / onCancel -> DragEnded"
    REPOSITIONING --> IDLE: "onUp -> Persist Y% & EdgeSide"
    IGNORED_HORIZONTAL --> IDLE: "onUp / onCancel"
```

---

## Permissions & Banking-App Safety

| Mechanism / Permission | Status | Purpose / Reason |
| :--- | :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | **Used** | Renders the edge handle, drag pill, and floating panel (`TYPE_APPLICATION_OVERLAY`). Banking apps using Android 12+ `setHideOverlayWindows(true)` automatically hide overlays on sensitive screens. |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | **Used** | Keeps `EdgeOverlayService` alive with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE="edge_volume_overlay"`. |
| `POST_NOTIFICATIONS` | **Optional** | Declared for Android 13+ notification channel control; not required for the service to run. |
| `RECEIVE_BOOT_COMPLETED` | **Optional** | Restarts the overlay after reboot only when *Start on Boot* is enabled. |
| `INTERNET` | **Forbidden** | 100% offline—zero telemetry, zero network requests. |
| `AccessibilityService` / Shizuku / ADB / Root | **Forbidden** | Never used, preventing RASP security blocks on mobile banking and finance apps. |

---

## Project Structure

```text
app/src/main/java/dev/blly/rim/
├── EdgeVolApp.kt
├── data/        # EdgeSettings, EdgeSide, HandleStyle, PanelStyle, SettingsRepository (DataStore)
├── audio/       # AudioStreamType, VolumeController, VolumeChangeObserver
├── overlay/     # EdgeOverlayService, EdgeHandleView, MiniVolumePillView, EdgeGestureTracker,
│                # EdgeTileService (Quick Settings tile), OverlayLifecycleOwner, BootReceiver,
│                # FloatingVolumePanel (host) and its components: CompactVolumePanel,
│                # ExpandedVolumePanel, VerticalVolumeSlider, PanelAppearance, LiquidGlassTones
└── ui/          # MainActivity, theme/, screens/ (SettingsScreen stateful entry point,
                 # SettingsContent stateless UI, components/)
```

---

## Build & Test

Load your local Android SDK / JDK 17 environment and run:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

UI and state tests run headless on the JVM with Robolectric and the Compose testing API (`app/src/test/`); no emulator or device is required.

---

## License

Licensed under the [MIT License](LICENSE).
