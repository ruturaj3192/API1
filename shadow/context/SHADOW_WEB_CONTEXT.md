# SHADOW (web) — development context

Paste this file (plus `index.snapshot.html` if the assistant needs the full source) at the start of any new session about the **web** version of Shadow.

## What it is
A 3D ninja fighting game in a **single file**: `shadow/index.html` (~2000 lines, no build step).
- Rendering: three.js r128 (CDN cdnjs; offline fallback `shadow/vendor/three.min.js`).
- HUD/menus: one 2D `<canvas id="hud">` drawn every frame in a **900x600 design space** (`W`,`H`), scaled/centred by `scale`,`offX`,`offY`.
- Audio: WebAudio, fully procedural (`sfx`, music sequencer) — no asset files.
- Saves: `localStorage` through `store`; objects `settings` and `profile` (`saveSettings()`, `saveProfile()`).
- Live copy (private artifact, owner only): https://claude.ai/artifact/Smvwwf5DvyTU4FKWppmBX7 (slug `d0ba7046-59e6-4660-b6a4-884c42cfb1aa`).
- Repo: `ruturaj3192/API1`, folder `shadow/`. Dev branch `claude/exciting-bohr-llfew9`; merged into `master` after each feature (only when the user says so).
- Other files: `fighter2d.html` (2D prototype), `stealth.html` (stealth prototype), `manifest.webmanifest`, `sw.js`, `icons/` (PWA), `README.md`.
- The native Android port (Kotlin + libGDX) lives in `/Shadow` — separate codebase; web features are ported by hand.

## File map of `index.html` (search for the `// ----------` headers)
audio · music · settings/profile · input (`mkInput`, `in1`/`in2`, `TITLE_KEYS`) · three.js setup · map definitions (`MAPS`, `MAP_ORDER`: bamboo, mountain, castle, reeds) · ninja model (`makeNinja`, `animateNinja`) · particles/projectiles · game state · helpers · perks (`PERKS`) · weapons (`WEAPONS`) · flow (`titleAction`, `newGame`, `gameOver`, `goTitle`) · tutorial (`TUT`, `tutEvent`, `tutTick`) · training ground · players · gems & `UPGRADES` · waves/enemy types (`TYPES`, `BOSS_ORDER`, 8 bosses) · props · combat (`playerStrike`, `killEnemy`) · update · boss abilities · enemy AI · sword ribbons · visuals sync + camera (`syncVisuals`) · HUD + menus (`drawHUD`, `drawTitle`, `drawStory`, `drawProfile`, `drawTutorial`…) · backstory (`STORY`) · loop (`frame`).

## Features present
Waves with scaling difficulty; 8 bosses with themes + intro; 4 maps; perks, weapons, props, stealth; modes: Fight, Co-op (2P), Boss Rush, Survival, Daily, Training Ground, Tutorial; WASD+J specials; energy bar; gems + Gem Shop upgrades; **ranks/XP** (`RANKS`, `addXp`, `drawRankBar`); **tutorial** (9 steps); backstory screens (hero Ren Tsukikage); profile/skins/achievements/local leaderboards; settings; gamepad; touch controls + performance mode; PWA; **juice** (dash afterimages `spawnGhost`, glows/speed lines/letterbox/combo callouts in `drawFx`, FOV punches `fovKick`, parry slow-mo).
Not in web: stealth step of the tutorial, boss lore tags, gem/projectile glows.

## Conventions
- Keep it one file. Edit with small, assert-guarded patches (Python `s.count(old)==1` then replace), then syntax-check: `node -e "new Function(<script text>)"`.
- HUD buttons: `uiBtn(x,y,w,h,label,fn,opts)` / `uiHit(...)` rebuild the click registry each frame; draw text with `text(t,x,y,size,color,align)`.
- Edge anchors for touch layouts: `EL/ER/ET/EB`, `hudK`, `CX`.
- Timers decay in the update/`syncVisuals` loop; hit-stop and slow-mo go through `hitStop`, `slowT`, `tScale`.
- Commits end with the session trailers the harness provides; no PRs unless asked.

## Testing recipe (headless, in the cloud container)
Playwright + Chromium are preinstalled. Route the CDN to a local three.js build and open the file:
```js
await page.route('https://cdnjs.cloudflare.com/**', r => r.fulfill({body: fs.readFileSync('<path>/three/package/build/three.min.js'), contentType:'application/javascript'}));
await page.goto('file:///home/user/API1/shadow/index.html');
```
Launch args: `--use-gl=swiftshader --enable-unsafe-swiftshader --ignore-gpu-blocklist`. Globals are reachable via `page.evaluate` (e.g. `profile`, `player`, `enemies`, `titleAction('tutorial')`, `addXp(n)`, `spawnEnemy(type,x,z,true)`, `killEnemy(e,0,0)`). Keys: `Enter` fight, `R` tutorial, `J` slash, `K` dash, `L` star, `B` block, `U` shadow strike, `I` skill, `H` sneak, `Q/E` camera.

## Publish
`publish_files` with slug `d0ba7046-59e6-4660-b6a4-884c42cfb1aa`, `base_version` = latest version (use `get_artifact`), file `index.html`. Artifact is private; no `shared_live`.

## Known rough edges
- Toasts overlap the DEFEATED title on the game-over screen.
- Tutorial SKIP STEP button sits just outside the panel edge.
- Audio/fullscreen unverified inside the claude.ai artifact viewer; nothing verified on a real phone.

## Snapshot
`context/index.snapshot.html` is a copy of `index.html` taken at the commit that added ranks + tutorial (`5442350`). `shadow/index.html` is always the source of truth; refresh the snapshot with `cp shadow/index.html shadow/context/index.snapshot.html`.
