# Night Melody Pro

Native Android music player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project baseline

- Minimum Android version: Android 8.0 (API 26)
- Target / compile SDK: 35
- JDK 17 and Gradle 8.11.1
- Kotlin compilation and JVM regression tests run automatically in GitHub Actions.
- APK generation is manual only and is not triggered by source commits.

## Build a test APK

1. Select the rebuild/night-melody-pro-final branch.
2. Open the repository Actions tab.
3. Select the workflow named NIGHT MELODY PRO - Android APK.
4. Run it only after development and final source checks are complete.
5. Download the NIGHT-MELODY-PRO-debug-apk artifact from the successful run.

This is an installable debug APK for testing, not a production-signed release. Public distribution requires a dedicated release signing key stored securely; never commit private keys or passwords.

## Pre-delivery checks

- Kotlin compilation and JVM regression tests pass.
- APK exists and its SHA-256 is recorded.
- Install and launch on a real Android device.
- Verify audio permission behavior, background playback, media notification/controls, queue restoration, and rotation.
- Check responsive layouts and Persian, Arabic, and English strings.

A successful CI build does not prove behavior on every device. Real-device validation must be performed separately. Third-party downloads must use an official, authorized API or download interface.
