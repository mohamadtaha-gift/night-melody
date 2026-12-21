# NIGHT MELODY PRO Product Design

**Date:** 2026-12-21

## Intent
Turn NIGHT MELODY PRO into a reliable, premium native Android music player with a distinctive dark-violet / warm-gold visual identity, polished dimensional surfaces, and complete English, Persian, and Arabic localization.

## Goals
- Eliminate the reported crash, freezing, and silent playback through evidence-led diagnosis.
- Keep playback reliable across foreground/background, queue changes, interruptions, and invalid or revoked media access.
- Provide complete EN / FA / AR localization, including correct RTL layout and locale-aware formatting.
- Deliver a coherent, modern multi-screen Compose experience with accessible controls and responsive layouts.
- Expand advanced audio and library capabilities only after the core player is stable and measurable.

## Non-goals
- No web/CSS runtime inside the native Android app; visual styling will use native Compose drawing, gradients, shapes, elevation, and motion.
- No claims of universal codec or device-effect support.
- No release or merge until CI and real-device playback checks pass.

## Product direction
- Platform: native Kotlin + Jetpack Compose + AndroidX Media3, preserving the existing stack.
- Visual language: immersive dark surfaces, restrained 3D depth, violet light, champagne-gold accents, album-art-led Now Playing, consistent motion, and reduced visual noise.
- Navigation: dedicated destinations for Home, Library, Playlists, Search, Now Playing, Queue, Lyrics, Equalizer, Browser, and Settings. Settings remains a separate screen reachable from a gear/overflow action.
- Playback architecture: Media3 ExoPlayer owned by MediaSessionService; UI controls through MediaController; lifecycle, audio focus, permissions, queue persistence, and errors handled explicitly.
- Localization: Android string resources for English, Persian, and Arabic; explicit RTL support; no hard-coded user-facing copy in composables.

## Delivery sequence
1. Stability: reproduce and trace crashes, inspect CI/device evidence, isolate the failing layer, add regression tests, then fix one root cause at a time.
2. Foundations: establish localization, design tokens, navigation state, accessibility semantics, and responsive layout rules.
3. Experience: redesign core screens and navigation with native Compose 3D-inspired visual treatments.
4. Advanced capabilities: validate and polish equalizer/effects, gapless/crossfade, visualizer, lyrics, sleep timer, browser, backup/restore, and library organization.
5. Quality: automated tests, CI build verification, performance checks, and real-device playback matrix.

## Quality gates
- No production fix without a regression test where the behavior is testable.
- No performance or stability claim based only on a successful APK build.
- Verify play/pause/seek/next/previous, queue, background playback, notification controls, audio focus, permission revocation, missing files, and unsupported media.
- Verify EN/FA/AR text, RTL/LTR mirroring, font scaling, talkback labels, and narrow-screen layouts.
- Preserve the existing branch and open draft PR; do not merge or publish a release without explicit approval.
