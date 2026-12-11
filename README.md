# Dynamic Island for Galaxy S22 Ultra

A lightweight Android overlay prototype inspired by Dynamic Island, developed for personal use on the Samsung Galaxy S22 Ultra (Snapdragon).

## Current features
- Floating pill overlay above other apps.
- Tap the pill to expand or collapse it.
- Battery percentage in the collapsed state and expanded details.
- Optional notification-listener integration to display recent notification title and text.
- Foreground service keeps the overlay active while enabled.
- GitHub Actions builds a debug APK on every push to main.

## Setup
1. Install the APK on the Galaxy S22 Ultra.
2. Open **Dynamic Island**.
3. Grant **Display over other apps** permission.
4. Optionally enable **Notification access** in Android settings.
5. Tap **Start Dynamic Island**. Use **Stop Dynamic Island** to turn it off.

## Privacy and permissions
Overlay permission is required to draw the pill above other apps. Notification access is optional and reads notification title/text for display in the island. Notification content is processed locally and is not uploaded by this project. Android displays a persistent foreground-service notification while the overlay is active.

## Compatibility
- Android 8.0 (API 26) and later.
- Designed for Samsung Galaxy S22 Ultra; behavior may vary across Android and One UI versions.
- This is an early prototype. Notification presentation and background execution may vary by device settings.

## Build
Run **gradle assembleDebug** with JDK 17 and Android SDK 35 installed, or use the **Android APK Build** workflow in GitHub Actions. The debug APK is published as the **Dynamic-Island-S22-Ultra-debug** workflow artifact.
