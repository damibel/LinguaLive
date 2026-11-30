# LinguaLive Android prototype (v0.2)

LinguaLive is an Android prototype for turning spoken Mandarin into English subtitles.

## Implemented in this phase
- Android app screen with microphone and floating-overlay permission flow
- Foreground microphone service with an ongoing notification
- Mandarin (zh-CN) speech recognition using the speech recognition service installed on the phone
- Chinese-to-English translation using the on-device Google ML Kit translation model
- Floating overlay that displays translated speech

## Important limitations
- This prototype listens through the phone microphone. To test with TikTok, play the video aloud so the microphone can hear it.
- It does **not** capture TikTok's internal audio stream yet. Android playback capture requires a separate MediaProjection consent flow and may be blocked by TikTok or device audio policy.
- Speech recognition quality and latency depend on the phone's installed recognition provider, internet availability, speaker volume and background noise.
- The first translation model download requires internet. After the model is downloaded, ML Kit translation runs on-device.
- This is an early prototype and has not yet been tested on a physical device. It is not a production-ready app.

## Build
The GitHub Actions workflow builds a debug APK. Open the latest successful workflow run in the repository's **Actions** tab and download the `LinguaLive-debug-apk` artifact.

## Test on an Android phone
1. Install the debug APK.
2. Open LinguaLive and grant **Display over other apps** permission.
3. Tap **Start microphone translation** and grant microphone permission.
4. Play a Mandarin video aloud on another device or through the phone speaker.
5. Wait for the Chinese-to-English model to download, then check the floating subtitle.
6. Tap **Stop translation** in LinguaLive to stop listening and remove the overlay.

## Next development stage
Improve partial-result handling and latency, test on the target Android device, then investigate Android MediaProjection playback capture as an optional input where the source app permits it.
