# LinguaLive Android prototype (v0.4.0)

LinguaLive is an Android prototype with two translation modes that display English text in a floating overlay.

## Screen subtitle translation (new prototype)
- Requests Android's screen-capture consent before reading screen frames
- Uses OCR to scan visible text, focusing on the lower half of the screen where subtitles commonly appear
- Supports Latin, Chinese, Japanese, Korean and Devanagari OCR. Japanese, Korean and Devanagari are fallback passes when the faster Latin/Chinese pass finds no text.
- Detects the language and translates non-English text to English using on-device ML Kit translation
- Crops the lower 44% of the screen before OCR to reduce processing and ignore much of the app interface
- Places the floating translation panel closer to the lower subtitle area
- Uses an approximately 850 ms minimum interval between OCR starts; actual updates take longer because OCR and translation also need processing time
- Runs the additional script engines only when the fast Latin/Chinese pass finds no text, to reduce phone workload

## Voice translation
- Microphone-based Mandarin recognition using the phone's speech service
- Chinese-to-English translation using ML Kit

## Important limitations
- Screen OCR is an early prototype. It supports five script families, not every writing system. Arabic, Thai, Cyrillic and many others are not covered by these bundled OCR engines. Translation language coverage is also limited to languages supported by ML Kit.
- OCR and translation cannot guarantee perfect accuracy or subtitle timing. The scan interval is approximately one second plus OCR/model/translation latency, so it may lag.
- Android screen capture requires the user's consent. Some apps may block capture or show black frames for protected content.
- Screen capture is only for frames allowed by Android and the source app.
- Voice mode listens through the microphone; it does not directly capture TikTok internal audio.
- Translation models may need internet for their first download and then run on-device.
- This screen mode was compile-tested in GitHub Actions and APK inspected, but it has not been run on a real phone or Android emulator. Runtime speed, screen-capture compatibility, OCR quality, and subtitle timing are still unverified.

## Build
- APK contains ARM (32-bit and 64-bit) native binaries only to reduce size; this covers most Android phones and excludes x86 emulators.
The GitHub Actions workflow builds a debug APK. Open the latest successful workflow run in the repository's **Actions** tab and download the `LinguaLive-debug-apk` artifact.

## Test screen subtitles
1. Install the new APK.
2. Open LinguaLive and grant **Display over other apps** permission.
3. Tap **Start screen subtitle translation**.
4. Approve Android's screen-capture prompt.
5. Switch to the video/app with visible subtitles.
6. Check the floating English translation. Stop screen translation from LinguaLive when finished.

## Test microphone mode
1. Grant microphone permission.
2. Tap **Start microphone translation**.
3. Play Mandarin speech aloud.
4. Stop microphone translation when done.
