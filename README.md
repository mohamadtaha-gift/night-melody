# Night Melody Pro

Native Android music player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project baseline

- Minimum Android version: Android 8.0 (API 26)
- Target SDK: 35; compile SDK: 36
- JDK 17 and Gradle 8.11.1
- Kotlin compilation, JVM regression tests, Android Lint, debug APK build, checksum verification, and artifact upload run automatically in GitHub Actions for pushes to the development branch and qualifying pull requests.

## Download a CI test APK

1. Open the repository Actions tab.
2. Select a successful run of **NIGHT MELODY PRO - Automatic Android APK** for the `rebuild/night-melody-pro-final` branch.
3. Download the **NIGHT-MELODY-PRO-debug-apk** artifact from that run.

The artifact is an installable debug APK for testing, not a production-signed release. Artifacts expire according to the workflow retention policy. Public distribution requires a dedicated release signing key stored securely; never commit private keys or passwords.

## Pre-delivery checks

- Kotlin compilation and JVM regression tests pass.
- Android Lint completes and its report is reviewed.
- APK exists, its SHA-256 is recorded, and the artifact is uploaded.
- Install and launch on real Android devices.
- Verify audio permission behavior, background playback, media notification/controls, queue restoration, and rotation.
- Check responsive layouts, accessibility, and Persian, Arabic, and English strings.

A successful CI build does not prove behavior on every device. Real-device validation must be performed separately. Third-party downloads must use an official, authorized API or download interface.
