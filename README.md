# VolumeScroll 1.4.4

Android app for turning volume controls into vertical swipe gestures.

## Download

The latest APK is published as a GitHub Actions artifact:

1. Open [Actions](https://github.com/entorasgel/VolumeScroll/actions/workflows/build-apk.yml).
2. Open the latest successful **Build Android APK** run.
3. In **Artifacts**, download **VolumeScroll-v1.4.4**.
4. Extract the ZIP archive; inside is `VolumeScroll-v1.4.4.apk`.

> GitHub Actions artifacts expire after the retention period shown by GitHub. This is currently an Actions build artifact, not a permanent GitHub Release asset.

## Install

1. Download and extract the artifact ZIP on the Android phone.
2. Open `VolumeScroll-v1.4.4.apk`.
3. If Android blocks the installation, allow **Install unknown apps** for the app used to open the APK (for example, Chrome or Files), then retry.
4. Complete installation and open **VolumeScroll**.
5. On the first launch, tap the button to open Accessibility settings.
6. Find **VolumeScroll** in the list of downloaded/installed accessibility services and enable it. Confirm Android's warning.
7. Return to VolumeScroll. The app should show that the accessibility service is connected.
8. Select one operating mode:
   - **Phone buttons** — volume buttons on the phone trigger vertical swipes.
   - **Headphones** — changing volume with the earbud stem controls triggers vertical swipes. This requires the headphone gesture to change Android's media volume; behavior can depend on the phone, earbuds and Bluetooth volume-sync setting.
9. Keep only one mode enabled. Enabling one mode automatically disables the other.

## Features

- Volume Up triggers an upward swipe.
- Volume Down triggers a downward swipe.
- Separate mutually exclusive modes for phone volume buttons and headphone stem volume gestures.
- In headphone mode, the app detects a media-volume change, sends the corresponding swipe, then restores the previous phone media-volume level.
- Diagnostics show service state, the latest detected input and the gesture result.
- Light and dark appearance options.

## Troubleshooting

- If phone-button scrolling stops, open Android **Settings → Accessibility → VolumeScroll**, turn the service off and on again, then return to the app.
- If headphone gestures are not detected, check that the headphone mode is selected and that Bluetooth volume synchronization allows the earbud gesture to change Android's media volume. If the earbuds adjust only their internal volume, Android cannot expose that change to the app.
- On Xiaomi/MIUI/HyperOS, if the service stops in the background, allow VolumeScroll to run without battery restrictions where that option is available.

## Compatibility notes

Requires Android 8.0 or later. Accessibility access is required to receive volume-key events and dispatch swipe gestures. Android and manufacturer-specific restrictions can affect behavior; test on the target device.
