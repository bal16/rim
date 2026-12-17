# EdgeVol — Implementation Plan & Tracker

## Phase Status
| Phase | Scope | Implementer (OpenCode) | Build (`assembleDebug`) | Reviewer (Hydrogen) | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Phase 1 | Pure-Kotlin Project Scaffold & Manifest | Done (`subq-savant-1.4-free`) | Pass (`assembleDebug`) | Pass (0 High/Med, 3 Low) | Done |
| Phase 2 | DataStore Settings & `VolumeController` | Done (`subq-savant-1.4-free`) | Pass (`testDebugUnitTest` + `assembleDebug`) | Pass (0 High/Med, 4 Low) | Done |
| Phase 3 | `EdgeHandleView` & `MiniVolumePillView` | Done (`subq-savant-1.4-free`) | Pass (`testDebugUnitTest` + `assembleDebug`) | Pass (1 Med fixed, 4 Low) | Done |
| Phase 4 | On-Demand `FloatingVolumePanel` & `EdgeOverlayService` | Done (`subq-savant-1.4-free`) | Pass (`testDebugUnitTest` + `assembleDebug`) | Pass (1 High + 2 Low fixed) | Done |
| Phase 5 | `MainActivity` Settings & Onboarding UI | Done (`subq-savant-1.4-free`) | Pass (`testDebugUnitTest` + `assembleDebug`) | Pass (0 High/Med, 3 Low) | Done |

---

## Phase 1: Pure-Kotlin Android Project Scaffold
- [x] Generate Gradle 8.11.1 wrapper
- [x] Scaffold Gradle `.kts` files (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle.kts`)
- [x] Configure `AndroidManifest.xml` (permissions, `specialUse` FGS, zero `INTERNET` / `AccessibilityService`)
- [x] Add minimal Kotlin stubs (`EdgeVolApp.kt`, `Theme.kt`, `MainActivity.kt`, `EdgeOverlayService.kt`) & resources
- [x] Verify zero `.java` files and `./gradlew assembleDebug` passes
- [x] Hydrogen review & atomic commits

> **Hydrogen Review Notes (Phase 1 — Pass):** 0 High/Medium issues; 3 Low polish items deferred to Phase 5 (`values-night/themes.xml` dark splash, `ui-tooling` debug dependency, `enableEdgeToEdge()` for API 31–34).

## Phase 2: DataStore Settings & `VolumeController`
- [x] `EdgeSide` & `EdgeSettings` data model
- [x] `SettingsRepository` backed by Jetpack DataStore Preferences
- [x] `VolumeController` & `VolumeChangeObserver` (`AudioManager`, DND-safe ringer/notification handling)
- [x] Unit tests (`./gradlew testDebugUnitTest`) + Hydrogen review

> **Hydrogen Review Notes (Phase 2 — Pass):** 0 High/Medium issues; 4 Low notes (`StreamVolumeState` sharing `AudioStreamType.kt`, `Float.NaN` guard, `Settings.System` observer scope, `IOException` test coverage).

## Phase 3: `EdgeHandleView` & `MiniVolumePillView`
- [x] `EdgeHandleView` (vertical drag vs tap state machine, `setSystemGestureExclusionRects <= 200dp`, haptic ticks)
- [x] `MiniVolumePillView` (lightweight custom `View` indicator during drag)
- [x] Build verify + Hydrogen review

> **Hydrogen Review Notes (Phase 3 — Pass):** Fixed 1 Medium (`invalidate()` on press/release in `EdgeHandleView`) and 2 Low items (`volumeLabel` caching + `TypedValue.applyDimension` in `MiniVolumePillView`).

## Phase 4: On-Demand `FloatingVolumePanel` & `EdgeOverlayService`
- [x] `OverlayLifecycleOwner` (Lifecycle + SavedState + ViewModelStore for `ComposeView` in `Service`)
- [x] `FloatingVolumePanel` (Material You slider, Mute, Expand Ring/Alarm/Notif, auto-dismiss)
- [x] `EdgeOverlayService` (FGS notification, live DataStore settings sync, auto-hide in landscape, clean `ComposeView` disposal)
- [x] `BootReceiver` (respecting `startOnBoot` & overlay permission)
- [x] Build verify + Hydrogen review

> **Hydrogen Review Notes (Phase 4 — Pass):** Caught and fixed 1 High (`owner.attachToView(container)` instead of `composeView`) and 2 Low items (`removePill()` in `showPanel()`, `displayCutout()` in `safeBounds()`).

## Phase 5: `MainActivity` Settings & Onboarding UI
- [x] Permission onboarding cards (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`)
- [x] Master toggle & live handle customization controls
- [x] Final `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, and end-to-end Hydrogen review

> **Hydrogen Review Notes (Phase 5 & End-to-End — Pass):** 0 High/Medium issues; fixed Low #1 (`isEffectivelyActive` check in `SettingsScreen.kt`), 2 minor Low notes remaining (in-place handle update during slider drag, stale placeholder KDoc in `EdgeVolApp.kt`).
