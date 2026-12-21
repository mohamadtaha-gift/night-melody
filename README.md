# NIGHT MELODY PRO

A native Android music-player rebuild using Kotlin, Jetpack Compose and AndroidX Media3.

## Current foundation
- Native Compose interface with Persian/RTL-friendly labels and a dark violet / gold visual system.
- Local music library discovery through MediaStore with runtime permission handling.
- Media3 ExoPlayer playback hosted by MediaSessionService for system media controls and background playback integration.
- Search across title, artist and album.
- A persistent mini-player surface while the app is open.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.11.1.

```bash
gradle --no-daemon assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Roadmap
Artwork extraction, persistent playlists and favorites, equalizer/audio effects, synchronized lyrics, visualizer, browser module, settings persistence, automated tests and device validation are subsequent implementation milestones. The app does not claim parity with commercial streaming catalogs; online services require their own licensing and APIs.
