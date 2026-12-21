# NIGHT MELODY PRO Stabilization and Foundations Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Establish a stable, testable playback core and the foundations for a premium EN/FA/AR native Android music player.

**Architecture:** Keep Kotlin, Jetpack Compose, and Media3. Diagnose the existing MediaSessionService/MediaController path before changing it; isolate playback commands and error mapping behind testable units. Add Android resource-based localization and a small set of Compose design tokens before screen-wide redesign.

**Tech Stack:** Kotlin 2.x as currently configured, Android Gradle Plugin as currently configured, Jetpack Compose Material 3, AndroidX Media3 1.5.1, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-21-night-melody-pro-design.md`

## Global Constraints
- Preserve the existing native Android stack and minSdk 26 unless a measured incompatibility requires discussion.
- Keep ExoPlayer owned by PlaybackService and control it through MediaController.
- No new third-party dependency without a demonstrated need.
- All user-facing copy must move to localized resources as screens are migrated.
- No merge, release, or forced branch update.

## Review Focus
- MediaController connection race or failed future: test unavailable-controller behavior and retry path.
- Invalid, removed, or permission-revoked media URI: test graceful error state rather than process termination.
- Empty or restored queue with invalid index/position: test safe queue restoration.
- Playback service lifecycle/background transition: verify service and session remain valid while audio is playing.
- Persian/Arabic mixed-direction strings and long translations: verify layout direction, truncation, and control order.

---

### Task 1: Capture the current failure and CI baseline

**Files:**
- Inspect: `PlaybackService.kt`, `MainActivity.kt`, `MusicRepository.kt`, `PlayerQueueStore.kt`, Android manifest, workflow files.
- Test: existing unit tests and current GitHub Actions build.

**Interfaces:**
- Produces a written failure map: exact reproduction steps, exception/error evidence, CI status, and suspected failing boundary. No speculative code fix.

- [ ] Fetch latest workflow runs for current PR head and inspect failed/cancelled job logs if available.
- [ ] Inspect existing playback tests, queue persistence tests, manifest permissions/service declarations, and recent diffs.
- [ ] Run or request a reproducible device trace for selecting a track and starting playback; record Logcat exception and Media3 error code.
- [ ] Document which boundary fails: permission/URI, controller connection, service/player initialization, media prepare/decoder, or Compose state.
- [ ] Do not modify production code until the failure is localized.

### Task 2: Add regression coverage for the confirmed playback failure

**Files:**
- Create/modify: focused playback policy/helper and its JUnit test, exact paths chosen after Task 1 evidence.

**Interfaces:**
- A small testable playback decision/error-mapping unit; no UI dependency.

- [ ] Write the smallest failing test for the confirmed failure behavior.
- [ ] Run that test and verify it fails for the expected reason.
- [ ] Implement the minimal root-cause correction.
- [ ] Run the focused test and full JVM unit test suite.
- [ ] Verify playback behavior on a physical Android device; CI success alone is insufficient.

### Task 3: Harden Media3 lifecycle and error handling

**Files:**
- Modify: `PlaybackService.kt`, `MainActivity.kt`, `PlayerQueueStore.kt`, manifest only where evidence requires.
- Test: focused tests for queue restoration, playback error mapping, and command availability.

**Interfaces:**
- PlaybackService remains the sole owner of ExoPlayer/MediaSession.
- MainActivity obtains/releases MediaController safely and renders explicit connection states.

- [ ] Add failing tests for empty/corrupt queue snapshots and invalid indices.
- [ ] Verify restore behavior for empty, valid, and malformed snapshots.
- [ ] Ensure controller future completion/release cannot leave stale UI state.
- [ ] Ensure invalid URI, missing file, permission loss, and decoder errors surface actionable localized states.
- [ ] Verify audio focus, noisy-route handling, background playback, and notification controls.

### Task 4: Introduce localization foundations

**Files:**
- Create: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-fa/strings.xml`, `app/src/main/res/values-ar/strings.xml`.
- Modify: `AndroidManifest.xml`, app theme/configuration only as needed.

**Interfaces:**
- Resource keys use stable semantic names, e.g. `library_title`, `playback_error_missing_file`, `action_play`.
- Default language is English; Persian and Arabic use Android RTL directionality and localized strings.

- [ ] Add tests or resource validation for required translation keys across all three locales.
- [ ] Add the English source strings and complete matching Persian/Arabic translations.
- [ ] Configure RTL support and verify layout direction changes by locale.
- [ ] Replace hard-coded strings in the playback-critical screens first.
- [ ] Verify mixed Arabic/Persian/Latin metadata, numbers, durations, and accessibility labels.

### Task 5: Establish the visual system and navigation foundations

**Files:**
- Create: focused Compose theme/token files and navigation destination definitions.
- Modify: `MainActivity.kt`, `NowPlayingScreen.kt`, existing screens as needed.

**Interfaces:**
- Shared color, spacing, shape, elevation, and motion tokens.
- Explicit destinations for Home, Library, Playlists, Search, Now Playing, Queue, Lyrics, Equalizer, Browser, and Settings.
- Native Compose effects only; no embedded CSS/web rendering engine.

- [ ] Add tests for navigation state and back-stack expectations.
- [ ] Define accessible design tokens for dark surfaces, violet accent, gold accent, depth, typography, and motion.
- [ ] Implement locale-aware layout mirroring and responsive constraints.
- [ ] Keep Now Playing immersive; Settings remains a dedicated destination reachable from a gear/overflow action.
- [ ] Verify TalkBack descriptions, touch target sizes, and large font scaling.

### Task 6: Redesign core screens and verify performance

**Files:**
- Modify: Home/Library, Now Playing, Queue, Lyrics, Equalizer, Settings, and navigation composables.

**Interfaces:**
- Reusable cards, controls, mini-player, artwork treatment, and screen scaffolds based on Task 5 tokens.

- [ ] Write screenshot/state tests for core screens and playback states.
- [ ] Implement refined artwork-led Now Playing and a compact persistent mini-player.
- [ ] Implement consistent dimensional cards, subtle lighting, and motion without continuous unnecessary recomposition.
- [ ] Add library views for tracks/albums/artists/folders and accessible search/filter/sort.
- [ ] Measure cold start, library scan, scroll performance, and playback command latency on a real device.

### Task 7: Validate advanced features in isolated increments

**Files:**
- Existing feature modules: audio effects, lyrics, browser, sleep timer, backup/restore, queue.

**Interfaces:**
- Each feature remains isolated and degrades gracefully when unsupported by a device or OS version.

- [ ] Add feature-specific tests before changing behavior.
- [ ] Verify equalizer/effects availability and release lifecycle.
- [ ] Validate gapless/crossfade and visualizer separately before exposing controls.
- [ ] Validate lyrics timing, sleep timer cancellation, browser state, and backup/restore corruption handling.
- [ ] Document device-dependent limitations rather than promising unsupported behavior.

### Task 8: Release-quality verification

**Files:**
- Modify tests/workflows only when a missing check is demonstrated.

- [ ] Run all unit tests and Android build tasks.
- [ ] Inspect CI logs and confirm a successful build artifact exists.
- [ ] Execute the real-device playback matrix: selection, play/pause, seek, next/previous, queue, background, lock-screen controls, audio focus, headset, missing/corrupt file, and revoked permission.
- [ ] Verify EN/FA/AR, RTL/LTR, accessibility, and narrow-screen behavior.
- [ ] Report verified results, known limitations, and remaining work; do not merge or release without explicit approval.
