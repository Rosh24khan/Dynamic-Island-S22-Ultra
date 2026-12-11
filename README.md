# Flashlight Island — Galaxy S22 Ultra

A focused Dynamic Island-style flashlight controller for personal use on the Samsung Galaxy S22 Ultra (Snapdragon).

## Features
- Floating black island overlay at the top of the screen.
- Tap the island to expand or collapse the control panel.
- Flashlight ON/OFF control inside the island.
- Brightness slider with 1–100% control and plus/minus adjustments.
- Slider changes are throttled for responsive hardware updates.
- Uses Android 13+ torch-strength APIs when the camera flash supports variable intensity.
- Older Android versions or unsupported flash hardware fall back to ON/OFF.

## Setup
1. Install the APK and open **Flashlight Island**.
2. Grant **Display over other apps** permission.
3. Tap **Start Flashlight Island** and grant camera permission.
4. Tap the floating island to expand it, switch the torch on, and adjust strength.
5. Use **Stop Flashlight Island** in the app to close the overlay; the service turns the torch off.

## Permissions and privacy
- **Display over other apps:** required for the floating island.
- **Camera:** required by Android to operate the camera LED torch. The app does not capture photos or video.
- No notification access or network permission is used; this app does not transmit data.

## Build
GitHub Actions builds a debug APK using JDK 17. Java and Kotlin compile targets are both set to JVM 17.
