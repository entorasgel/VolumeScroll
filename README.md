# VolumeScroll 1.8.0 (in development)

Android app that turns phone volume buttons or compatible headphone volume gestures into vertical swipe gestures.

## Download

The 1.8.0 build is under development on the `release/v1.8.0-oled` branch. Do not install branch-validation debug artifacts as release updates.

## Install

1. Download `VolumeScroll-v1.7.2.apk` on your Android phone.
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


### v1.7.2 hotfix
Fixes the crash when opening App rules by declaring `ExcludedAppsActivity` in the Android manifest. Adds a launcher-intent `<queries>` declaration so the installed-app list can be populated on Android 11 and later.


### v1.8.0 — in development
- OLED-black interface (`#000000`) with graphite surfaces and the existing mint accent (`#75E0C1`).
- New Home, Swipe settings, and About navigation.
- App rules screen updated to the same OLED palette.
- Version label reads the Gradle version dynamically.
- Release APK signing is being migrated to a persistent keystore. A one-time uninstall/reinstall may be required when moving from older debug-signed APKs; future releases will share the persistent signing key.
