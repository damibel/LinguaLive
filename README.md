# LinguaLive Android prototype (v0.1)

Starter Android Studio project for a Chinese-to-English live subtitle overlay.

## Current scope
- Compose starter screen
- Overlay permission request
- Demo floating subtitle service

## Not yet implemented
- TikTok/internal playback audio capture
- Streaming Mandarin ASR
- Incremental Chinese-to-English translation
- Updating overlay with translated chunks

## Open
Open the `LinguaLive` folder in Android Studio and allow Gradle sync. A compatible Android SDK (API 35) is required. Build APK from **Build > Build Bundle(s) / APK(s) > Build APK(s)**.


## Permissions
Android overlay permission is required for the demo overlay. Capturing playback audio later will require Android's MediaProjection consent flow and is subject to the source app's audio-capture policy. Microphone capture is a fallback where supported and must be user-enabled.
