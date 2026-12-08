# Sia — personal assistant app (private)

A small native Android app named **Sia**, built for one person's own phone.
It is not published anywhere and is not on the Play Store.

## What it does

- **Chat** — talks to an OpenAI-compatible chat API that *you* configure.
  Default base URL: `https://coarena.ai/api/v1`, with models
  `deepseek-v4-1-flash-1017` and `gpt-6-luna` (or any custom model ID).
- **Settings** — enter your own API key and base URL inside the app.
  The key is stored only in the app's private storage on your phone.
  **No API key is included in this code or in the APK.**
- **Automation (AccessibilityService)** — after you enable "Sia Automation"
  in Android's Accessibility Settings, the Automation screen can:
  read the current screen's text, tap the centre of the screen, swipe up,
  and perform Back / Home / Recents. Actions only happen when you tap the
  buttons — nothing runs on its own.

## Honest limitation

The app **cannot answer phone calls or talk to the person on the other side
of a call**. Android does not allow normal apps to listen to or inject call
audio, so that feature is deliberately not included.

## How to get the APK

1. Open this repo on GitHub → **Actions** tab → latest **"Build debug APK"** run.
2. When it is green, open the run and download the **`sia-debug-apk`** artifact
   (a zip containing `app-debug.apk`).
3. Unzip it on the phone, tap the APK, and allow "install unknown apps" for
   your file manager/Chrome when Android asks. It installs only on your phone.

Every push to `main` rebuilds the APK automatically.

## Building locally (optional)

Requires JDK 17 and the Android SDK (compileSdk 34):

```sh
./gradlew assembleDebug
```

The APK appears at `app/build/outputs/apk/debug/app-debug.apk`.
Note: the binary `gradle-wrapper.jar` is not stored in this repo; the GitHub
Actions workflow regenerates the wrapper before building. Locally, run
`gradle wrapper --gradle-version 8.7` once (with any Gradle 8.x installed)
if `./gradlew` complains about a missing wrapper jar.
