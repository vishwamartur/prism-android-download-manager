# Prism Android Download Manager

An independent Android download manager inspired by [Prism](https://github.com/FortoGraphy/prism-download-manager).

This repository contains the Android application as a standalone project. It is independently built, tested, maintained, and released; it is not an official Android release of the upstream Prism project.

## Features

- Native Kotlin and Jetpack Compose interface.
- Android system DownloadManager integration for reliable background downloads.
- Prism Engine (beta): app-managed HTTP downloads with pause, resume, cancel, persistent queue, and bounded concurrency.
- HTTP Range-based resume with validation and retry/backoff handling.
- Room persistence for download metadata and transfer state.
- Download search, filters, sorting, priority, rename, retry, and bulk management.
- Share-to-download, open/share completed files, and app-specific storage.
- Contextual notification permission requests and notification-channel status.
- Foreground service recovery and download progress notifications.

## Build

Requirements:
- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35
- Gradle 8.11.1

Open this repository root in Android Studio. To build from a terminal with Gradle 8.11.1 installed:

```sh
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## CI

GitHub Actions runs JVM unit tests and assembles the debug APK on pushes, pull requests, and manual dispatch. The APK is uploaded as a workflow artifact.

## Project status

This is an independent early-stage Android project, not feature parity with the Prism desktop application. The stable download path uses Android's DownloadManager; the Prism Engine path is beta. Physical-device testing and further Android-version compatibility validation remain ongoing.

## Attribution and license

This project was developed independently from the Android implementation contributed to the Prism repository and is based on the MIT-licensed code there. Copyright and license notices are retained in [LICENSE](LICENSE). Prism is referenced for attribution; this repository is not endorsed or maintained by the upstream Prism maintainers.
