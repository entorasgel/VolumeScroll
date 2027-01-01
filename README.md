# VolumeScroll 1.8.1

Android app that turns phone volume buttons or compatible headphone volume gestures into vertical swipe gestures.

## Download

Get the latest standalone APK from [GitHub Releases](https://github.com/entorasgel/VolumeScroll/releases/latest). Download `VolumeScroll-v1.8.1.apk` under **Assets**. No ZIP extraction is needed.

## Install

1. Download `VolumeScroll-v1.8.1.apk` on your Android phone.
2. Open the APK and install it over the previous VolumeScroll version. Existing swipe settings are preserved.
3. If Android blocks installation, allow **Install unknown apps** for the app used to open the APK, then retry.
4. Open VolumeScroll and make sure its Accessibility service is enabled.
5. Select one operating mode:
   - **Phone buttons** — phone volume buttons trigger vertical swipes.
   - **Headphones** — a headphone volume change triggers a swipe and restores the previous phone media-volume level. The earbuds must send their volume change to Android.
6. Only one control mode can be active at a time.

## App rules

Open **App rules** from the main screen. There are three ways to control where VolumeScroll works:

- **Exclusions** — works in every app except the selected apps.
- **Whitelist** — works only in the selected apps.
- **All apps** — ignores the selection and works everywhere.

The app list includes icons, name search, alphabetical sorting, **Select all**, **Clear selection**, and a selected-app counter. The same app rules apply to phone buttons and headphone gestures. The list follows the app's system/light/dark appearance setting.

## Other features

- Configurable swipe duration, gesture length and direction.
- One-tap reset of swipe settings to 260 ms, 44% screen height and normal direction.
- Separate service status and diagnostics.
- Mutually exclusive phone-button and headphone modes.

## Troubleshooting

- If phone-button scrolling stops, open Android **Settings → Accessibility → VolumeScroll**, turn the service off and on again, then return to the app.
- If headphone gestures are not detected, check that the headphone mode is selected and Bluetooth volume synchronization allows the earbuds to change Android's media volume.
- If app rules do not update after installing an update, turn the VolumeScroll Accessibility service off and on again.
- On Xiaomi/MIUI/HyperOS, allow VolumeScroll to run without battery restrictions where available.

## Compatibility

Requires Android 8.0 or later. Accessibility access is required to receive volume-key events, identify the active app for app rules, and dispatch swipe gestures. Android and manufacturer-specific restrictions can affect behavior; test on the target device.

## Version 1.8.1

This release brings the 1.8.1-test interface, swipe trail, session log and monitor recovery to the main app. It updates the stable Volume Scroll app. Volume Scroll Test is a separate install with its own settings. Enable only one Volume Scroll accessibility service at a time.
