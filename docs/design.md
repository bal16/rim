# EdgeVol — Design Specification

## 1. Intent & Target User
- **Target User**: Pixel phone power user who relies on full-screen navigation gestures, avoids physical volume buttons, and uses mobile banking / finance apps daily.
- **Core Problem**: Existing third-party volume gesture apps are either deprecated or rely on Shizuku/ADB/`AccessibilityService`, which trigger RASP security blocks in banking apps.

## 2. Goals, Non-Goals & Anti-Goals
- **Goals**:
  - Instant, one-handed volume adjustment via a subtle edge handle (vertical drag for Media volume, tap for mini floating panel).
  - Material You (Dynamic Color) look & feel tailored for Android 12–16 on Pixel.
  - Ultra-low idle memory & battery footprint.
- **Non-Goals**:
  - Per-app individual volume mixer (impossible on non-Samsung devices without Shizuku/root).
  - Replacing the system hardware volume button UI via `AccessibilityService`.
- **Anti-Goals (Failure Conditions)**:
  - Conflicting with Pixel's left/right Back gesture or bottom navigation gesture bar.
  - Triggering m-banking / finance app security blocks.
  - Requesting `INTERNET` permission or any intrusive background capability.

## 3. Approaches Considered
1. **Approach A — Pure Android `View` for Overlay + Compose for Settings**: Ultra-lightweight, but manual `Canvas`/View styling for the floating panel is rigid.
2. **Approach B — Hybrid `View` 24/7 + On-Demand `ComposeView` *(Selected)***: Keeps 24/7 `EdgeHandleView` and `MiniVolumePillView` as pure `View`s (zero Compose overhead at idle), while rendering `FloatingVolumePanel` via an on-demand `ComposeView` created on Tap and destroyed immediately on dismiss.
3. **Full-Compose 24/7 *(Rejected)***: Excessive RAM/lifecycle overhead for an always-on edge handle.

## 4. UX & Interaction Specification (Hybrid Mode)
- **Edge Tile (`EdgeTileService`)**:
  - Quick Settings tile labelled **Rim** (`TOGGLEABLE_TILE=true`); tap toggles `enabled` and starts/stops `EdgeOverlayService`.
  - Active only when `enabled && Settings.canDrawOverlays()`; without the overlay permission a tap opens `MainActivity`'s permission flow instead of toggling.
  - Long-press reaches `MainActivity` through the `QS_TILE_PREFERENCES` intent filter. `SettingsScreen` calls `requestListeningState` on toggle and resume so the tile stays in sync.
- **Edge Handle (`EdgeHandleView`)**:
  - Thin pill along the configured screen edge (Left, Right, or Both), positioned vertically in a safe zone away from the bottom gesture bar.
  - Registers `setSystemGestureExclusionRects` covering only the handle bounds (60dp–160dp, strictly `<= 200dp`), leaving >80% of screen edges for native Pixel Back gestures.
  - **Vertical Drag**: Immediately adjusts `STREAM_MUSIC` via `AudioManager.setStreamVolume`, triggers subtle haptic ticks (`HapticFeedbackConstants.CLOCK_TICK`) per step, and shows `MiniVolumePillView` (compact percentage/bar pill) which auto-hides ~1000ms after release.
  - **Tap**: Spawns `FloatingVolumePanel` near the handle's vertical position. A no-op when `panelEnabled` is false.
- **Mini Floating Panel (`FloatingVolumePanel`)**:
  - Compact Mode: Vertical Media volume slider, percentage readout, Mute/Unmute toggle, Expand (`⋯`) button.
  - Expanded Mode: Adds Ring, Alarm, and Notification sliders, safely guarding against `SecurityException` when Do Not Disturb restricts ringer/notification changes. The header shows Collapse, Settings (dismisses the panel and opens `MainActivity`), and Close buttons.
  - Auto-dismisses after configured timeout (default `2500ms`) or outside touch (`FLAG_WATCH_OUTSIDE_TOUCH`), immediately destroying the `ComposeView`.
  - Translucent styles (`LIQUID_GLASS`, `TRANSPARENT`) add `FLAG_DIM_BEHIND` with `dimAmount = 0.18f` for contrast; the dim updates in place when the style changes while open.
  - Syncs in real time with external volume changes (e.g., hardware buttons).

## 5. Settings Schema (`EdgeSettings` via Jetpack DataStore)
| Key | Type | Range / Options | Default |
| :--- | :--- | :--- | :--- |
| `enabled` | Boolean | `true` / `false` | `false` (until permissions granted) |
| `edgeSide` | Enum (`EdgeSide`) | `RIGHT`, `LEFT`, `BOTH` | `RIGHT` |
| `verticalPositionPercent` | Float | `0.15f` – `0.80f` | `0.45f` |
| `handleHeightDp` | Int | `60` – `160` | `96` |
| `handleWidthDp` | Int | `12` – `28` | `18` |
| `handleOpacity` | Float | `0.0f` – `0.60f` | `0.20f` |
| `dragSensitivityDpPerStep` | Int | `8` – `32` | `16` |
| `hapticsEnabled` | Boolean | `true` / `false` | `true` |
| `panelEnabled` | Boolean | `true` / `false` | `true` |
| `autoDismissMs` | Long | `1500L` – `5000L` | `2500L` |
| `autoHideInLandscape` | Boolean | `true` / `false` | `true` |
| `startOnBoot` | Boolean | `true` / `false` | `false` |

### DataStore Schema Freeze (1.0+)

Settings live in the Preferences DataStore named `edge_vol_settings`
(`SettingsRepository.kt`). Keys are private `PreferenceKeys` strings and enum
values are persisted by their enum `.name`; both are part of the stable 1.x
schema.

- Never rename or remove a key or enum constant after 1.0 without a DataStore
  migration or fallback. Unknown persisted values must keep falling back to the
  documented defaults via `fromName()`.
- New settings must be additive: add a default in `EdgeSettings` and clamp it in
  `EdgeSettings.clamped()`.
- Changing a key, enum constant, or stored representation requires an explicit
  migration and round-trip coverage in `SettingsRepositoryTest`.

## 6. Permissions & Android 12–16 Compliance
- `SYSTEM_ALERT_WINDOW`: Required for `TYPE_APPLICATION_OVERLAY` edge handle & panel. Banking apps using `setHideOverlayWindows(true)` on Android 12+ safely hide overlays automatically while on sensitive screens.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`: Required for `EdgeOverlayService` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="edge_volume_overlay" />`.
- `POST_NOTIFICATIONS`: Runtime permission for Android 13+ foreground service notification.
- `RECEIVE_BOOT_COMPLETED`: Optional auto-start when `startOnBoot` is enabled.
- `BIND_QUICK_SETTINGS_TILE`: Not requested by the app; declared on `EdgeTileService` so only SystemUI can bind the Quick Settings tile (`exported=true`).
- **Explicitly Excluded**: `INTERNET`, `BIND_ACCESSIBILITY_SERVICE`, Shizuku/ADB APIs.
