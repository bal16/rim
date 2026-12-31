# AGENTS.md — EdgeVol

## Project Summary
`EdgeVol` (`dev.blly.rim`) is a Pixel-first, 100% pure-Kotlin Android application (`minSdk = 31`, `targetSdk = 35`, `compileSdk = 35`) that provides a Samsung-style Hybrid Edge Volume Gesture & Mini Floating Slider without Shizuku, ADB, root, or `AccessibilityService`, keeping it completely safe alongside mobile banking and finance apps.

## Build & Verify Commands
Always load the local Android toolchain and Gradle user home before running Gradle:
```bash
source /home/bal/App/android/env.sh && export GRADLE_USER_HOME=/home/bal/.gradle && ./gradlew assembleDebug
source /home/bal/App/android/env.sh && export GRADLE_USER_HOME=/home/bal/.gradle && ./gradlew testDebugUnitTest
```
Unit tests run headless on the JVM (Robolectric for Compose UI and Android views, `isIncludeAndroidResources = true`); no emulator or device is needed.

## Hard Guardrails (Non-Negotiable)
- **100% Pure Kotlin**: Only `.kt` and `.kts` source/build files. Zero `.java` files.
- **Zero `INTERNET` Permission**: Must remain completely offline (`android.permission.INTERNET` is strictly forbidden).
- **Zero Banking-Conflict Mechanisms**: No `AccessibilityService`, no Shizuku, no ADB/shell commands, no root.
- **Approach B Architecture**:
  - 24/7 `EdgeHandleView` and `MiniVolumePillView` MUST be lightweight custom Android `View` subclasses.
  - `FloatingVolumePanel` MUST be an on-demand `ComposeView` created on Tap and destroyed immediately on dismiss.
- **Pixel Full-Screen Gesture Safety**:
  - `EdgeHandleView` MUST register `View.setSystemGestureExclusionRects(...)` with height strictly `<= 200dp` (user-configurable 60dp–160dp, default 96dp).
  - Never overlap the bottom navigation gesture bar.
  - MUST NOT intercept horizontal swipe-in gestures (leave >80% of screen edges for native Pixel Back gesture).
- **Android 14–16 Compliance**:
  - `EdgeOverlayService` MUST declare `android:foregroundServiceType="specialUse"` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="edge_volume_overlay" />`.
  - Always start the foreground service from a foreground UI context (`MainActivity`) or valid system exemption.

## Folder Structure Convention
```text
app/src/main/java/dev/blly/rim/
  EdgeVolApp.kt
  data/        # SettingsRepository (DataStore), EdgeSettings, EdgeSide, HandleStyle, PanelStyle
  audio/       # VolumeController, AudioStreamType, VolumeChangeObserver
  overlay/     # EdgeOverlayService, EdgeHandleView, MiniVolumePillView, EdgeGestureTracker,
               # OverlayLifecycleOwner, BootReceiver, FloatingVolumePanel + panel components
  ui/          # MainActivity, theme/, screens/ (SettingsScreen stateful, SettingsContent
               # stateless, components/)
```

## Naming Conventions
- **Files**: `PascalCase.kt` matching the primary public class, object, or composable; one primary public symbol per file.
- **Classes / Interfaces / Enums / Objects**: `PascalCase`, noun-based with clear role suffix (`*Repository`, `*Controller`, `*Service`, `*View`, `*Screen`, `*State`, `*Receiver`, `*Owner`).
- **Functions**: `camelCase` verb-first (`adjustMediaVolume`, `updateExclusionRects`, `dismissPanel`). `@Composable` functions returning `Unit` use `PascalCase` nouns (`FloatingVolumePanel`, `SettingsScreen`).
- **Variables & Constants**: `camelCase` for properties/locals; `UPPER_SNAKE_CASE` for `const val`; private backing state prefixed with `_` (e.g., `_settings`).

## Project Skills
- Project-scoped skills are installed under `.agents/skills/`:
  - `ponytail`: Keep changes minimal, focused, and free of bloat or over-engineering (YAGNI).
  - `caveman`: Keep internal/agent reports terse and high-signal without losing technical facts (note: user-facing replies still follow the Language Convention below).

## Language Convention
- **Code, Comments, Docs, and Commit Messages**: Always write in clear, idiomatic **English** (identifiers, KDoc, inline comments, `docs/*.md`, `AGENTS.md`, git commit messages).
- **User Interaction**: Always communicate with the user in **Indonesian** (Bahasa Indonesia).

## Comment Convention
- Explain **why** (especially Android OS quirks such as the 200dp `setSystemGestureExclusionRects` cap, `FLAG_WATCH_OUTSIDE_TOUCH`, DND `SecurityException`, or `specialUse` FGS rules), never narrate obvious *what*.
- Add concise KDoc (`/** ... */`) on public classes and non-obvious public functions.
- Never leave commented-out dead code.

## Git Commit Convention (Atomic / Sliced)
- Use Conventional Commits in English: `<type>(<scope>): <concise summary>` (`feat`, `fix`, `refactor`, `docs`, `test`, `chore`).
- One logical slice per commit; every commit MUST leave `./gradlew assembleDebug` green.
- Never mix unrelated docs, refactors, and feature changes in a single commit.

## Release Convention
- `versionCode` and `versionName` in `app/build.gradle.kts` are the single source of truth; do not bump them unless the task is an explicit release.
- `versionName` is semver `X.Y.Z`. Derive `versionCode` deterministically as `MAJOR * 10000 + MINOR * 100 + PATCH` (e.g. `0.2.1 -> 201`, `1.0.0 -> 10000`). Do not pick `versionCode` manually; compute it from `versionName` to avoid release races. Legacy sequential codes `1..5` (used through `0.2.1`) remain as-is; the next release must use the formula.
- Tag releases as `vX.Y.Z`; `.github/workflows/release.yml` fails if the tag does not match `versionName`.
- Use a release commit `chore(release): bump version to X.Y.Z` whose body contains the curated user-facing summary (highlights, upgrade/install notes). The release workflow prepends that commit body to the generated changelog, so keep the body free of internal-only detail.
- `cliff.toml` intentionally includes only `feat`, `fix`, and `perf` commits in generated release notes; internal types (`docs`, `test`, `refactor`, `build`, `ci`, `chore`) are skipped.
- A signed release requires the workflow secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`; without all four, the workflow publishes a debug APK marked `prerelease=true`.
- Verify the GitHub Release contains the signed `rim-<version>.apk` (not `-debug.apk`), `SHA256SUMS`, and `prerelease=false`; see `docs/1.0-readiness.md`.
