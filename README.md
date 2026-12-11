# Dynamic Island — Galaxy S22 Ultra

A Dynamic Island-style floating control for the Samsung Galaxy S22 Ultra.

## Features
- Floating black island overlay with expand/collapse.
- Flashlight ON/OFF and adjustable torch strength where supported by Android 13+ hardware.
- YouTube Music and other Android media-session controls: previous, play/pause, next.
- Current track title and artist displayed in the expanded island.
- No audio recording, upload, or streaming by this app.

## Setup
1. Install the APK and open **Dynamic Island**.
2. Grant **Display over other apps** access.
3. Grant **Music notification access** in Android Settings.
4. Grant camera permission when prompted for flashlight control.
5. Start Dynamic Island, then play music in YouTube Music.
6. Tap the island to expand and use the music or flashlight controls.

## Notes
- Music controls depend on the source app publishing an Android media session. YouTube Music playback controls are supported through Android's media-session API; app behavior may vary with playback state and device settings.
- Torch strength is hardware-dependent; unsupported devices use ON/OFF.
- Media notification access is used only to discover and control active media sessions.
