# EdgeVol — Implementation Plan & Tracker

## Phase Status
| Phase | Scope | Implementer (OpenCode) | Build (`assembleDebug`) | Reviewer (Hydrogen) | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Phase 1 | Pure-Kotlin Project Scaffold & Manifest | Pending | Pending | Pending | In Progress |
| Phase 2 | DataStore Settings & `VolumeController` | Pending | Pending | Pending | Pending |
| Phase 3 | `EdgeHandleView` & `MiniVolumePillView` | Pending | Pending | Pending | Pending |
| Phase 4 | On-Demand `FloatingVolumePanel` & `EdgeOverlayService` | Pending | Pending | Pending | Pending |
| Phase 5 | `MainActivity` Settings & Onboarding UI | Pending | Pending | Pending | Pending |

---

## Phase 1: Pure-Kotlin Android Project Scaffold
- [ ] Generate Gradle 8.11.1 wrapper
- [ ] Scaffold Gradle `.kts` files (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/build.gradle.kts`)
- [ ] Configure `AndroidManifest.xml` (permissions, `specialUse` FGS, zero `INTERNET` / `AccessibilityService`)
- [ ] Add minimal Kotlin stubs (`EdgeVolApp.kt`, `Theme.kt`, `MainActivity.kt`, `EdgeOverlayService.kt`) & resources
- [ ] Verify zero `.java` files and `./gradlew assembleDebug` passes
- [ ] Hydrogen review & atomic commits

## Phase 2: DataStore Settings & `VolumeController`
- [ ] `EdgeSide` & `EdgeSettings` data model
- [ ] `SettingsRepository` backed by Jetpack DataStore Preferences
- [ ] `VolumeController` & `VolumeChangeObserver` (`AudioManager`, DND-safe ringer/notification handling)
- [ ] Unit tests (`./gradlew testDebugUnitTest`) + Hydrogen review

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
