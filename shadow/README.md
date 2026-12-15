# SHADOW

3D ninja action game (single file: `index.html`, three.js loaded from a CDN with an offline copy in `vendor/`).

- **Play:** open `index.html` in a browser (or serve this folder over https to install it as a phone app — see `manifest.webmanifest` / `sw.js`).
- **Android Studio:** see `../android/README.md`.
- `fighter2d.html` / `stealth.html` are the earlier 2D prototypes.

Modes: Fight, Co-op (2P), Boss Rush, Survival, Daily Challenge, Training Ground.
Maps: Bamboo Courtyard, Mountain Pass (snow, boulders), Castle Keep (columns block shots and sight), Reed Marsh (water slows, reeds hide) — pick one on the title screen (← →), or Random.
Open the in-game **How to play** screen for all controls (keyboard, gamepad, touch).

## Phone play
- Landscape is recommended (portrait shows a rotate prompt; fullscreen button on the title screen).
- Floating stick on the left half, buttons anchored to the right edge (left-handed layout in Settings), drag empty space to turn the camera.
- SKILL = slash in the direction you hold the stick (↑ rise, ↓ sweep, ← step, → crescent dash).
- Phones start in Performance mode automatically, and it switches on by itself if the frame rate stays low. Vibration feedback can be turned off in Settings.
- Install it: serve this folder over https and use "Add to Home screen" (manifest + offline cache included), or use the Android Studio project in `../android`.
