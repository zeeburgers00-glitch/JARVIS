# Phase 7 — Vision and User-Authorized Automation

## Implemented

### On-device vision input
- Added Android Photo Picker image selection; JARVIS does not request broad photo or storage permissions.
- Added bundled Google ML Kit Latin text recognition for on-device OCR.
- Selected images are processed locally by the Android app; the image is not uploaded to the backend.
- The UI reports selected, processing, success, empty-result, and failure states.
- The text recognizer is closed with the Compose lifecycle.
- Current OCR scope is printed Latin-script text. Handwriting, Urdu/Arabic OCR, object detection, and scene understanding are not claimed.

### User-authorized automation proposals
- Added a backend proposal registry and API:
  - `POST /api/v1/automation/plans`
  - `GET /api/v1/automation/plans`
  - `GET /api/v1/automation/plans/{plan_id}`
  - `POST /api/v1/automation/plans/{plan_id}/approve`
  - `POST /api/v1/automation/plans/{plan_id}/cancel`
- Only a fixed allowlist of Android settings shortcuts and `speak_text` is accepted.
- Settings actions reject arbitrary payloads; speech accepts only a bounded, non-empty text field.
- New proposals begin as `pending_approval`, expire after 15 minutes, and require an explicit approval request with a one-time random bearer token. The token is returned only at creation, stored server-side as a hash, and never exposed by list/detail endpoints.
- Approval changes proposal state only. The backend never executes device actions, shell commands, arbitrary code, or skill code.
- Registry is in-memory and resets when the backend restarts.

## Privacy and safety boundaries
- Image selection is user-initiated through Android Photo Picker.
- OCR runs on-device; no image upload or cloud vision request is performed.
- No continuous camera access, background capture, root access, hidden UI automation, or broad media permission.
- Automation proposals are declarative and allowlisted; approval is not execution.

## Implementation status

Implementation and CI validation are complete. Physical-device acceptance remains external and is listed below.

## Remaining validation
- Confirm OCR output on a physical Android device with printed Latin text.
- Confirm image picker cancellation and unreadable/corrupt image handling.
- Confirm the bundled ML Kit model works in airplane mode after app installation.
- Confirm backend proposal expiry and API behavior through CI; physical Android testing remains a device acceptance task.
- Urdu/Arabic OCR and object/scene recognition require a separately selected local model and are not part of this implementation.
