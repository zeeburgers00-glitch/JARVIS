# Phase 5 — Voice Intelligence

## Implemented foundation
- Android platform speech recognition adapter with partial and final transcript callbacks.
- Android TextToSpeech adapter for spoken responses.
- Locale-aware recognition defaults with an explicit language-tag override.
- Compose language selection for English (US) and Urdu (Pakistan).
- Start, stop, cancel and shutdown lifecycle methods.
- Recognition availability check and explicit error/readiness callbacks.
- Runtime microphone permission request only after the user taps Start listening.

## Privacy and permission requirements
- Do not start listening automatically at app launch. No always-on microphone or background recording is implemented.
- This adapter does not persist audio or upload it to the JARVIS backend. Android's selected recognition service may process audio according to that service's own privacy policy; users should be told this before enabling voice.
- Call `shutdown()` when the owning screen/activity is disposed.
- Speech recognition and TTS availability/language support depend on the Android device and installed services. The language selector requests a recognition locale; it cannot guarantee that the selected recognition service supports it.

## Not yet included
- Wake-word detection, offline speech-to-text guarantees, streaming audio transport, conversation turn orchestration, voice settings persistence, and device-specific language packs.
- End-to-end testing on physical Android devices remains necessary, including verifying Urdu recognition and installed TTS voices.


## Foreground lifecycle hardening
- Active speech recognition is cancelled and TextToSpeech output is stopped when the app enters the background (lifecycle ON_STOP).
- The user must bring JARVIS to the foreground and tap Start listening again to resume recognition.
