# Phase 5 — Voice Intelligence

## Implemented foundation
- Android platform speech recognition adapter with partial and final transcript callbacks.
- Android TextToSpeech adapter for spoken responses.
- Locale-aware recognition defaults with an override for language tags.
- Start, stop, cancel and shutdown lifecycle methods.
- Recognition availability check and explicit error/readiness callbacks.
- Android manifest declares RECORD_AUDIO and the recognition-service package query.

## Privacy and permission requirements
- The Compose screen requests RECORD_AUDIO only after the user taps Start listening; the recognition adapter itself does not initiate permission prompts.
- Do not start listening automatically at app launch. No always-on microphone or background recording is implemented.
- This adapter does not persist audio or upload it to the JARVIS backend. Android's selected recognition service may process audio according to that service's own privacy policy; users should be told this before enabling voice.
- Call `shutdown()` when the owning screen/activity is disposed.
- Speech recognition and TTS availability/language support depend on the Android device and installed services.

## Not yet included
- Wake-word detection, offline speech-to-text guarantees, streaming audio transport, conversation turn orchestration, voice settings UI, and device-specific language packs.
- End-to-end device testing, wake-word detection, offline speech-to-text guarantees, streaming audio transport, conversation turn orchestration, voice settings, and device-specific language packs remain future work.
