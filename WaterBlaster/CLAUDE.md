# Splash Patrol: handoff notes

A water bottle blaster game for Android (Kotlin + libGDX 1.12.1). Built in a cloud session;
these notes carry it to Android Studio on a Mac.

## Get it
```bash
mkdir -p ~/AndroidStudioProjects && cd ~/AndroidStudioProjects
git clone -b claude/happy-dijkstra-sx8rso https://github.com/ruturaj3192/API1.git
```
Open `API1/WaterBlaster` in Android Studio (not `API1`). Let Gradle sync, then run the
**android** configuration on a phone with USB debugging on.

- AGP 8.13.2, Kotlin 2.0.21, compileSdk/targetSdk 34, minSdk 24, Java 17 bytecode.
- App id `com.splashpatrol.game`, portrait only.
- A build from the Mac has a different debug key from the cloud APKs. Installing over one of
  those fails; uninstalling first erases the saved progress.

## Command line
```bash
./gradlew :core:test                  # game rule tests
./gradlew :android:assembleDebug      # APK in android/build/outputs/apk/debug/
./gradlew :desktop:run                # play on the computer
./gradlew :desktop:run --args=demo    # self-playing 3D world; also: skins, bosses, boss0..boss7
python3 tools/make_sounds.py          # regenerate assets/sounds
```
Add `-Dsave.dir=/some/folder` to `:desktop:run` to use a separate save.

## Layout
All game code is in `core/src/main/kotlin/com/splashpatrol/game/`.

| File | What it holds |
|---|---|
| `SplashGame.kt` | screens, touch input, HUD, saving, sound cues |
| `Adventure.kt` | 3D world rules: walking, bullseyes, crates, walls, worlds, power |
| `Scene3D.kt` | 3D camera, scenery and the character |
| `BossFight.kt`, `BossArt.kt` | eight boss battles and their drawings |
| `World.kt` | Garden Defense rules, shared `Sfx` |
| `Blaster.kt`, `Skins.kt` | 2D bottle drawing and the nine skins |
| `Wallet.kt`, `Mentos.kt` | pretend money and the cola power-up |
| `Audio.kt` | effects and music |

Rule classes have no drawing code and are tested in `core/src/test/`.
`android/` and `desktop/` are only launchers. Assets are in `assets/`.

## What the game has now
- **3D World:** third-person character; drag lower left to walk, drag right to look, hold Spray.
  Training yard with near, middle and far bullseyes, then 12 areas in four worlds
  (Sunny Backyard, Frost Peak, Ember Caves, Star Harbor), each closed by a wall that needs power
  (200 up to 350,000).
- **Boss Battles** (2D): eight bosses, three hearts. Beating one unlocks the next.
- **Garden Defense** (2D): fire imps and a gold bubble super soak.
- **Bottle Skins:** bought with pretend money ($200 to $5,000). Coca-Cola is last: double damage
  and a Mentos eruption after 100 hits.
- Synthesized sound effects and music, with a mute button.
- Saved in preferences `splash-patrol`: power, opened, beaten, owned, skin, cash, best, muted.

## Not checked
- Never run on a real phone: touch walking and aiming, multi-touch and frame rate are untested.
- Nobody has listened to the sounds.
- Boss difficulty was tuned with a bot only.

## Worth knowing
- Bosses and Garden Defense are still 2D; making the bosses 3D was offered, not requested.
- Coca-Cola and Mentos are real trademarks: rename or get permission before publishing.
- `Shadow/` and `shadow/` in the same repo are a different, older game.
