# SHADOW — Android Studio project

A thin WebView wrapper around the web game in `../shadow`. The game files are packaged as app assets, so it runs **offline** and saves progress (profile, settings, scores) in the WebView's storage.

## Run it on your phone
1. Open this `android/` folder in **Android Studio** (File → Open). Let Gradle sync.
2. Plug in your phone (USB debugging on) or start an emulator and press **Run**.

## Keeping it in your Mac's `~/AndroidStudioProjects`
Copy (or clone) the whole repo there, or just copy this `android/` folder **together with** the `shadow/` folder next to it
(the Gradle config reads the game from `../../shadow` relative to `app/`).

## Notes
- Status: written without an Android SDK available, so it has **not been built or run yet**. If Gradle complains about versions, let Android Studio apply its suggested upgrade of the Android Gradle Plugin / Gradle.
- The Back button opens the pause menu; the game pauses automatically when the app goes to the background.
- Gamepads work too (Bluetooth controller): stick to move, A jump, B dash, X slash, Y shuriken.
