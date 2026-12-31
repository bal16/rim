# Rim — User Guide

Rim is a Pixel-first Android utility that adds a Samsung-style edge volume
handle and floating volume panel. It works without root, Shizuku, ADB, or an
`AccessibilityService`, and it never requests network access.

## Requirements

- Android 12 or newer (`minSdk 31`). Tested on Android 12–17.
- Permission to display over other apps (`SYSTEM_ALERT_WINDOW`).
- A signed Rim APK from the official GitHub Releases page.

## Install

1. Open the latest release on GitHub and download the signed `rim-<version>.apk`.
   Do not use an asset whose name ends in `-debug.apk`; that is the unsigned
   fallback build.
2. Open the APK on the device and allow installation from your browser or file
   manager if Android asks.
3. Launch **Rim** from the app drawer.

Settings are kept when a newer signed APK is installed over the existing app,
as long as it is signed with the same key. A different signing key requires
uninstalling the old app first, which also clears its settings.

## Updates

Rim does not request network access, so it cannot download updates itself.
The recommended way to stay updated is [Obtainium](https://github.com/ImranR98/Obtainium),
an open-source external updater that checks GitHub Releases and drives
Android's installer.

### Set up Obtainium (once)

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22dev.blly.rim%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fbal16%2Frim%22%2C%22author%22%3A%22bal16%22%2C%22name%22%3A%22Rim%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5Erim-%5B0-9%5D%2B%5C%5C%5C%5C.%5B0-9%5D%2B%5C%5C%5C%5C.%5B0-9%5D%2B%5C%5C%5C%5C.apk%24%5C%22%7D%22%7D"><img src="assets/obtainium-badge.png" alt="Get it on Obtainium" height="52"></a>

1. Install Obtainium from its GitHub releases page (or F-Droid/IzzyOnDroid).
2. Allow Obtainium to **install unknown apps** when Android asks, and allow
   notifications so you see update alerts.
3. Tap the **Get it on Obtainium** badge above, or open Obtainium, tap
   **Add App**, and enter the repo URL `https://github.com/bal16/rim`.
   - The badge opens Obtainium's confirmation screen with the repo URL and
     `^rim-[0-9]+\.[0-9]+\.[0-9]+\.apk$` APK filter already filled in.
     Obtainium must already be installed; the redirect page offers a download
     link otherwise.
   - If adding manually, set **Filter APKs by Regular Expression** to
     `^rim-[0-9]+\.[0-9]+\.[0-9]+\.apk$` so only signed release APKs are
     picked (never `-debug.apk`).
4. Keep **Track-Only** off. Optionally turn on background checks or automatic
   updates for Rim.

When Rim publishes a new release, Obtainium detects it, downloads
`rim-<version>.apk`, and opens Android's installer. Because releases are
signed with the same key, installing over the old version keeps your settings
and permissions. Android may still ask you to confirm the installation.

### Manual update fallback

1. Download the latest signed `rim-<version>.apk` from GitHub Releases. Do not
   use `-debug.apk`; it cannot update a signed install.
2. Optionally verify the download against `SHA256SUMS` from the same release.
3. Open the APK and install it over the existing Rim.

## First Run

1. Open Rim.
2. In **Permissions & Quick Guide**, tap **Grant** next to
   **Display Over Other Apps**. A short explanation dialog appears; tap
   **Open Settings** and enable the permission in Android Settings. On many
   devices you may need to scroll the "Display over other apps" list to find
   **Rim**.
3. Return to Rim. The permission row should read **Granted**, and the overlay
   enables itself automatically if the permission was requested from the dialog.
4. If the switch is still off, turn on **Enable Edge Volume**. The edge handle
   appears after a moment.

Rim does not ask for notification permission during onboarding and can run
without it. To hide or manage its status bar notification, use
**Behavior → Status Bar Notification → Hide / Manage**. Turning the
notification channel off does not stop the overlay service.

## Using the Edge Handle

- **Drag vertically** on the handle to change Media volume. A small pill shows
  the current level. Short haptic ticks fire on volume steps when
  **Haptic Feedback** is enabled; **Drag Sensitivity** controls distance per
  step.
- **Tap** the handle to open or close the floating volume panel. If you turn off **Floating Volume Panel** under **Edge Volume**, tapping does nothing while dragging and the drag pill keep working.
- **Long-press** the handle for about 450 ms, then drag it to a new vertical
  position. With **Edge Side** set to **Left** or **Right**, dragging across the
  screen also moves the handle to the other edge. Release to save the position.

## Quick Settings Tile

Open the Quick Settings panel, tap **Edit**, and drag the **Rim** tile into your
active tiles.

- Tap the tile to turn the overlay on or off — the tile is highlighted while the
  overlay is enabled and the Display Over Other Apps permission is granted.
- If the overlay permission is not granted yet, tapping the tile opens Rim so
  you can grant it.
- Long-press the tile to open Rim's settings.
- Toggling **Enable Edge Volume** in the app keeps the tile in sync.

Rim reserves only the handle's own touch area for its gesture. Horizontal
swipes are left to Android's Back gesture, and the handle never covers the
bottom navigation bar. If Back gestures feel harder to trigger, reduce
**Handle Height** or move the handle away from the edge you swipe from most.

## Floating Volume Panel

- **Compact view:** Media slider, percentage readout, mute/unmute, and an
  expand button.
- **Expanded view:** Ring, Alarm, and Notification sliders in addition to Media.
  Ringer and notification changes are guarded against Do Not Disturb
  restrictions. The header has a Settings button next to Collapse and Close that
  closes the panel and opens Rim.
- The panel closes on an outside touch or after the **Auto-Dismiss Timeout**
  (default 2.5 seconds). It also follows hardware volume-key changes while open.
- The panel is optional: turn off **Edge Volume → Floating Volume Panel** to keep
  only the handle, drag gesture, and mini pill. An open panel closes right away.

## Settings Reference

### Handle Customization

| Setting | Options / Range | Notes |
| :--- | :--- | :--- |
| **Edge Side** | Right, Left, Both | Both shows a handle on each edge. |
| **Handle Style** | Pill, Thin Line, Edge Tab, Ghost | Ghost is invisible at idle and appears on touch. |
| **Floating Panel Style** | Solid, Liquid Glass, Transparent, AMOLED Dark, Tinted | Liquid Glass is a translucent surface with a top-lit rim, fine grain, and a light dim behind the panel; it does not request system-wide blur. |
| **Vertical Position** | 15%–80% | Keeps the handle away from the status and navigation bars. |
| **Handle Height** | 60–160 dp | Stays under Android's 200 dp Back-gesture exclusion cap. |
| **Handle Width** | 12–28 dp | The touch target remains usable even with a thin painted line. |
| **Handle Opacity** | 0%–100% | 0% hides the handle; Ghost reveals itself only while touched. |

### Edge Volume

| Setting | Options / Default | Notes |
| :--- | :--- | :--- |
| **Enable Edge Volume** | Off until the overlay permission is granted | Master switch for the edge handle. |
| **Floating Volume Panel** | On by default | Show the panel when tapping the handle; dragging and the mini pill still work when off. |

### Behavior

| Setting | Range / Default | Notes |
| :--- | :--- | :--- |
| **Drag Sensitivity** | 8–32 dp per volume step | Lower values change volume faster. |
| **Auto-Dismiss Timeout** | 1.5–5 s, default 2.5 s | Applies to the floating panel. |
| **Haptic Feedback** | On / Off | Uses short system tick feedback during drag. |
| **Auto-Hide in Landscape** | On by default | Removes handles while the screen is landscape. |
| **Start on Boot** | Off by default | Restarts the overlay after reboot or app update when the overlay permission is still granted. |
| **Status Bar Notification** | Hide / Manage | Opens the system notification channel settings. |

## Permissions & Privacy

| Permission / Mechanism | Why Rim Uses It |
| :--- | :--- |
| **Display over other apps** | Draws the edge handle, drag pill, and floating panel. Required. |
| **Foreground service (`specialUse`)** | Keeps the overlay alive while Rim is enabled. |
| **Notifications** | Optional channel for the foreground-service notification; can be hidden. |
| **Receive boot completed** | Optional restart after reboot when **Start on Boot** is enabled. |

Rim does **not** request `INTERNET`, does not use an `AccessibilityService`,
Shizuku, ADB, or root, and keeps settings on the device. Banking and finance apps
that call `setHideOverlayWindows(true)` hide Rim's overlay automatically on
sensitive screens.

## OEM Notes

Some manufacturers stop background foreground services aggressively:

- **Xiaomi HyperOS / MIUI:** allow Rim to autostart and run in the background if
  the handle disappears after a reboot or while the screen is off.
- **Vivo FuntouchOS / OriginOS:** check background power management and
  autostart settings for Rim.
- **Pixel / stock Android:** no extra configuration is normally needed.

If an OEM stops the service, opening Rim again restarts it when the app is
enabled and the overlay permission is granted.

## Troubleshooting

**The handle does not appear**
- Confirm **Display Over Other Apps** is granted and **Enable Edge Volume** is on.
- If the device is landscape, **Auto-Hide in Landscape** may have removed it.
  Rotate to portrait or turn that setting off.
- Open Rim once to restart the service after an OEM background kill.

**The handle disappears after reboot**
- Enable **Start on Boot**.
- Allow Rim to autostart in the OEM settings.
- Confirm the overlay permission is still granted, then open Rim once.

**Back or Home gestures are harder to trigger**
- Reduce **Handle Height**, move **Vertical Position** away from the gesture area,
  or switch the handle to the other edge.

**The panel closes too quickly**
- Increase **Auto-Dismiss Timeout** under **Behavior**.

**A banking app still complains about overlays**
- Most apps hide overlays automatically. If a specific app still restricts them,
  turn **Enable Edge Volume** off while using that app.

**Obtainium does not offer an update**
- Confirm the asset regex is `^rim-[0-9]+\.[0-9]+\.[0-9]+\.apk$` and the source
  URL is `https://github.com/bal16/rim`.
- Make sure the release is marked latest on GitHub and Obtainium has permission
  to install unknown apps.
- `-debug.apk` builds use a different signing key and cannot update a signed
  installation; install the signed release APK instead.

**Volume changes do not appear in the panel**
- Make sure Rim is enabled and the service is running; reopen Rim to restart it.

## Known Limitations

- No per-app volume mixer.
- Does not replace the system hardware volume-button UI.
- Requires the overlay permission; Rim cannot draw without it.
- Landscape handles are hidden by default to avoid covering full-screen content.
- Some apps and secure screens intentionally hide all overlays.
