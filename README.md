# Volume Scroll

Android app for mapping hardware volume keys to vertical scroll gestures.

## Behavior
- Volume Up: swipe upward.
- Volume Down: swipe downward.
- When the switch is off, volume keys behave normally.
- When enabled, volume keys are consumed and system volume is not changed.

## Install
1. Build the APK with GitHub Actions (Actions → Build Android APK).
2. Download the `VolumeScroll-debug` artifact.
3. Install the APK on the Android phone.
4. Open the app and enable its Accessibility service in Android settings.
5. Return to the app and enable the switch.

## Notes
This is an initial debug build. Android/OEM accessibility behavior varies; test on the target device. The service needs Accessibility permission to receive volume key events and dispatch swipe gestures.
