# Phase 6 — Android Controller

## Implemented
- Added `DeviceActionController` as a narrow Android platform adapter.
- Added explicit user-tapped shortcuts to Android Wi-Fi, Bluetooth, display, sound, JARVIS app details, and JARVIS app notification settings screens.
- Added runtime capability checks; settings buttons are disabled when the device cannot resolve the corresponding Android settings activity, including sound and app-notification settings.
- Added device summary (manufacturer/model, Android API level, total RAM, primary CPU ABI, available app storage) to the controller screen.
- Added battery percentage and charging-state reporting using Android's sticky battery broadcast; no runtime permission is requested.
- Added visible success/failure feedback for settings navigation.
- Added a microphone privacy explanation beside the voice controls: permission is requested only after the user taps Start listening, can be denied or revoked in Android settings, and audio handling depends on the selected Android recognition service.
- Uses Android-owned settings screens; it does not silently toggle protected settings, alter radios in the background, or bypass OS permission dialogs.

## Safety boundaries
- Every action starts from a visible user tap.
- Android remains responsible for confirmation, authorization, and actual settings changes.
- Unsupported settings activities and security exceptions are handled safely.
- No root access, accessibility-service automation, background control, or hidden device actions are implemented.
- Device information is limited to basic platform/build and available app-storage data; no serial number, IMEI, contacts, or location is collected.

## Remaining Phase 6 work
- Add permission-gated controller actions with clear rationale and revocation handling.
- Add focused tests for action routing and error paths where practical.
- Validate behavior on physical Android versions and OEM variants.
