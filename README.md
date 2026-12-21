# Night Melody Pro

Native Android music player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Project baseline

- Minimum Android version: Android 8.0 (API 26)
- Target / compile SDK: 35
- JDK: 17
- Gradle: 8.11.1
- Kotlin compile and JVM regression checks run in GitHub Actions.
- APK generation is deliberately separated into a manual workflow.

## Build a test APK

The manual workflow is .github/workflows/build-debug-apk.yml.

1. Open the repository's Actions tab.
2. Select Build Night Melody Debug APK.
3. Run it only after development and final checks are complete.
4. Download the Night-Melody-debug-APK artifact from the successful run.

The artifact is a debug APK for installation and testing. It is not a production-signed release. Public distribution requires a separately configured release signing key stored securely as a GitHub Actions secret; never commit private signing keys or passwords.

## Pre-delivery checks

- Kotlin compilation and JVM regression tests pass.
- APK artifact exists and its SHA-256 is recorded.
- Install and launch on a real Android device.
- Verify media permission behavior, background playback, media notification/controls, queue restore, audio focus, and rotation.
- Check responsive layouts and Persian, Arabic, and English strings.

A successful CI build does not prove behavior on every device. Device validation must be performed on actual hardware. Third-party music downloading must use an official, authorized API or download interface; this project must not bypass provider restrictions.
