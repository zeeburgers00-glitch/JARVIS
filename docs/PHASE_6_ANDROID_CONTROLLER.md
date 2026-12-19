# Phase 6 — Android Controller

## Initial implementation
- Added `DeviceActionController` as a narrow Android platform adapter.
- Added explicit user-tapped shortcuts to Android Wi-Fi, Bluetooth, display, and JARVIS app settings screens.
- Added Compose controls and visible feedback for each settings shortcut.
- Controller uses Android-owned settings screens; it does not silently toggle protected settings, alter radios in the background, or bypass OS permission dialogs.
- No root access, accessibility-service automation, background control, or hidden device actions are implemented.

## Safety boundaries
- Every action starts from a visible user tap.
- Android remains responsible for confirmation, authorization, and actual settings changes.
- Unsupported settings activities and security exceptions are handled as a failed launch with UI feedback.
- This is a settings-navigation foundation, not full device control.

## Next work
- Add explicit capabilities discovery and per-action availability checks.
- Design permission-gated actions with clear rationale and revocation handling.
- Add tests for action routing and error paths where practical.
- Validate behavior on physical Android versions and OEM variants.
