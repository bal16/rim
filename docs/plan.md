# EdgeVol — Implementation Plan & Tracker

## Phase Status
| Phase | Scope | Implementer (OpenCode) | Build (`assembleDebug`) | Reviewer (Hydrogen) | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Phase 1 | Pure-Kotlin Project Scaffold & Manifest | Done (`subq-savant-1.4-free`) | Pass (`assembleDebug`) | Pass (0 High/Med, 3 Low) | Done |
| Phase 2 | DataStore Settings & `VolumeController` | Done (`subq-savant-1.4-free`) | Pass (`testDebugUnitTest` + `assembleDebug`) | Pass (0 High/Med, 4 Low) | Done |
| Phase 3 | `EdgeHandleView` & `MiniVolumePillView` | Pending | Pending | Pending | Pending |
| Phase 4 | On-Demand `FloatingVolumePanel` & `EdgeOverlayService` | Pending | Pending | Pending | Pending |
| Phase 5 | `MainActivity` Settings & Onboarding UI | Pending | Pending | Pending | Pending |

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
- [ ] `EdgeHandleView` (vertical drag vs tap state machine, `setSystemGestureExclusionRects <= 200dp`, haptic ticks)
- [ ] `MiniVolumePillView` (lightweight custom `View` indicator during drag)
- [ ] Build verify + Hydrogen review

## Phase 4: On-Demand `FloatingVolumePanel` & `EdgeOverlayService`
- [ ] `OverlayLifecycleOwner` (Lifecycle + SavedState + ViewModelStore for `ComposeView` in `Service`)
- [ ] `FloatingVolumePanel` (Material You slider, Mute, Expand Ring/Alarm/Notif, auto-dismiss)
- [ ] `EdgeOverlayService` (FGS notification, live DataStore settings sync, auto-hide in landscape, clean `ComposeView` disposal)
- [ ] `BootReceiver` (respecting `startOnBoot` & overlay permission)
- [ ] Build verify + Hydrogen review

## Phase 5: `MainActivity` Settings & Onboarding UI
- [ ] Permission onboarding cards (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`)
- [ ] Master toggle & live handle customization controls
- [ ] Final `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, and end-to-end Hydrogen review
