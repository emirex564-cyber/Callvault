# CallVault — English

CallVault is an Android prototype for recording audio through the device microphone and managing recordings in an in-app archive.

**Developed by Emir Parla.**

## Features
- Turkish and English interface; switch languages in Settings.
- Dark Material 3 interface with a black-and-gold palette.
- Microphone recording started and stopped by the user.
- Import audio recordings created by the Phone app through Android's document picker.
- Local M4A/AAC audio files.
- In-app recording archive and playback.
- Phone-call state display.
- KernelSU / root access status check.
- Android 16 (API 36) target; compatibility target for Xiaomi 13T and HyperOS 3.0 / 4.0.

## Important technical limitations
- The current version does **not automatically record cellular calls** and does not capture the internal two-way call audio stream; it records the device microphone only.
- If the Xiaomi/Google Phone app offers native call recording for the device, region, and carrier, use that built-in feature and import its audio file through CallVault > Recordings > Import call recordings.
- Android and HyperOS may restrict third-party access to both sides of cellular-call audio. Speakerphone may help on some devices, but behavior must be verified on real hardware.
- Recording does not start automatically or covertly. The user starts recording from inside the app.
- Android's microphone privacy indicator and foreground recording notification remain enabled.
- KernelSU integration only checks root access status; it is not used to bypass audio or privacy protections.
- HyperOS 3.0 / 4.0 support is a compatibility target, not a claim that every OS release has been tested.

Obtain informed consent from everyone involved before recording and comply with applicable local laws.

## Requirements
- JDK 17
- Android SDK Platform 36
- Android Studio
- Gradle 8.11.1 or a compatible Gradle installation managed by Android Studio

## Build the APK
Open the project in Android Studio and complete Gradle sync. Then run:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions also builds a debug APK on pushes to `main` and when manually dispatched. Download the `CallVault-debug-apk` artifact from the workflow run page.

## Developer
**Emir Parla**
