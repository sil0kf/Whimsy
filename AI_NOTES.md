# Whimsy (jdk17.whimsy) — notes for AIs that will build or modify this plugin

A MargyT plugin: weather overlay on top of TikTok (snow/rain/thunderstorm/fog/aurora/drones)
+ tap bursts and a finger trail (particles/lightning/fog/ring/explosion effects).
This file lives in the plugin (repository) root folder. There is no single
canonical absolute path: anyone can clone/download this project anywhere
(PC, laptop, phone), and the build works from whatever folder holds these
files — below it is called **`<plugin-folder>`**. Editing the code never
requires copying anything anywhere (see "Editing vs. building" below);
copying the folder to an Android device is only a step of the on-device
build, and then any path works (e.g. shared storage). Do not look for
sources inside the MargyT app's private workspace.
Line numbers below (`~nnn`) are approximate anchors from older revisions — locate code
by method/field name when they disagree.

## Rules for AIs modifying this plugin

1. **Do NOT pack this file (`AI_NOTES.md`) into the finished `.mtp` package.**
   It is a source-folder-only document for humans and AIs. The MargyT builder only
   packs `manifest.json`, `classes.dex` and `icon.png` anyway — never try to include
   this file (or any other extra file, including `history.txt`) in the package.
2. **Maintain `history.txt` (in this folder) on every change.**
   It is the version changelog: newest entry first, one block per version bump or
   notable change, with the date and only the most important additions/fixes.
   Add the entry in the same change that introduces the feature/fix.
   Every entry MUST also include the name of the AI model that made the change,
   as a bullet like `- Model: Muse Ember 1.1 Free` (your own model name;
   provider/model id if you have one is welcome too).
   (History was restarted at 0.4.3 on 2026-12-10 by owner request; all earlier
   entries were intentionally discarded — do not reconstruct them. Entries
   0.4.3–0.4.7 predate the Model rule and have no Model bullet; do not invent
   one retroactively. Every entry from 0.4.8 onward has one.)
3. **Whenever you change functionality, update THIS file in the same change.**
   Add the important new information here: new settings keys, new files, how the new
   feature works internally, and how to modify it further. Keep this file accurate
   and written in English, so the next AI understands what to do with the new feature
   without reverse-engineering the code.
4. Keep this file in English only.
5. **Comment your code so the next AI understands it without guessing.**
   Every non-obvious block, formula, magic number and workaround gets a
   concise comment: WHAT the lines do and WHY (the bug/feature/history
   behind them, with the version, e.g. `// since 0.8.42: ...`). Future
   AIs (and humans) must be able to tell what a piece of code does and
   why it must not be "simplified" away from the surrounding lines
   alone. Keep comments short and factual — no chain-of-thought dumps.

## Editing vs. building — always ask about the build environment

- **Editing code needs no copying.** When asked to add/change something,
  just edit the sources in this folder (the checkout you are working in)
  and update `history.txt` + this file in the same change. Do not mirror,
  sync or copy the project anywhere by default.
- **Building is a separate, optional step.** Before building/testing,
  ask the user which setup they have:
  1. *Android device with ADB + Margy Code* — the reference route. Copy
     the folder to the device (any path), build/install with the Margy
     Code tools below. Only this route produces the `.mtp` exactly as
     the MargyT host expects it.
  2. *No device / no ADB* — the AI may still compile-check (and even try
     to assemble an `.mtp`) locally with its own ECJ/d8/Android SDK
     toolchain, but warn the user: a home-built package may be assembled
     differently from the Margy Code build and may not load or behave
     correctly in MargyT. Treat a local build as a syntax/packaging
     sanity check, not a substitute for the Margy Code build, unless it
     was verified on a real device.
- Never install into TikTok or publish a release unless the user asks
  for that step specifically.

## GitHub and releases (since 0.8.55)

- Upstream source: https://github.com/sil0kf/Whimsy (GPL-3.0), branch `main`.
  A local checkout is a plain git clone of it, wherever it lives on disk —
  no path is special. (This upstream repo uses the SHA-256 object format;
  if you rebuild `.git` from scratch for it, use
  `git init --object-format=sha256`.)
- Local-only files are not tracked: `.gitignore` excludes built artifacts
  (`*.mtp`, `*.dex`) and the maintainer's `Изменения.txt` summary. Never
  commit those; keep your own local notes out of the repo too.
- Published `.mtp` builds are distributed as GitHub Release assets on the
  tagged release, not as files in the tree.
- **Releases are made only on the maintainer's explicit request**: then
  sync sources to the build device, build the `.mtp`, tag `v<version>`,
  push, and create/update the GitHub Release for that tag with the `.mtp`
  attached. Never publish a release unprompted. Forks may release their
  own way.

## 0. Quick start: build / install / verify

0. Starting from a fresh clone: work in the clone folder; no copying is
   needed to edit code. Only for the on-device build route (see "Editing
   vs. building" above) copy the whole plugin folder to the Android
   device (any path) and use that device path as `<plugin-folder>` below.
1. Build (ECJ + d8 compiler on the Margy Code host): `margyt_plugin_build(folder="<plugin-folder-on-device>")`
   → file `jdk17.whimsy.mtp` next to the sources. An `.mtp` always contains exactly
   3 entries: `manifest.json`, `classes.dex`, `icon.png`.
2. Install: `margyt_plugin_install(folder="<plugin-folder-on-device>")` — builds, puts
   the plugin into the running TikTok and switches it on.
3. **After installing changed code, almost always run `margyt_restart`** — classes of the
   already loaded plugin stay stale until the TikTok process restarts (a "Restart needed"
   bar in the UI is the tell). Restart takes ~10 s; then check `margyt_status`
   (list shows `jdk17.whimsy <version>: running`).
4. UI check: `margyt_settings_open` → Plugins tile → Whimsy card → the host settings
   sheet slides up from the bottom.
5. Syntax: **Java 8 only** (lambdas and method references are OK; `var`, switch
   expressions, sealed types are not). The compiler is ECJ on the Android device; errors come back as text.

## 1. Files

```
<plugin-folder>/            (repository root; any name/path on any machine)
  manifest.json          id, name, version, author, description, entry, min_api
  icon.png               PNG RGBA 256x256 (MargyT limit: icon <= 1 MiB!)
  jdk17.whimsy.mtp       built artifact (not a source; rebuilt by the builder)
  AI_NOTES.md            this file (NOT packed into .mtp — see Rules above)
  history.txt            version changelog, newest first (NOT packed into .mtp; maintain on every change)
  java/jdk17/whimsy/
    Plugin.java          entry point, settings registration, lifecycle, user presets UI, service dialog
    SnowView.java        all rendering and physics of snow/rain/bursts
    Config.java          all setting fields + defaults + colour palette
    L10n.java            ALL UI strings RU/EN/UK + localized option arrays
    Presets.java         user preset storage/encoding/snapshot/apply logic
```

Local dated snapshot folders next to the plugin folder are a maintainer-local
backup habit, not part of the project layout — recreate any you need locally;
stale snapshots must never be trusted as current sources.

## 2. Manifest (manifest.json)

- `id`: **`jdk17.whimsy`** — key for settings and updates. Do not change without migrating settings.
- `entry`: `jdk17.whimsy.Plugin` (class `Plugin extends MargyPlugin`, public, no-arg constructor).
- `version`: string shown in the plugin list. **Duplicated by the `Plugin.VERSION` constant** —
  bump the version in BOTH places (the version row in settings reads the constant, the plugin
  list reads the manifest).
- `description`: exactly one English line (the owner asked for it that way; `description_ru`
  was deliberately removed so this text shows in every locale).
- `min_api`: 5.

## 3. Plugin.java — structure

- `onStart` (~47): `load()` → load user presets from prefs → register ALL settings rows via
  `margyt().addSettings*`. Registration order = order in the sheet. Inside each
  section rows are sorted by control type: toggles first, then sliders, then
  choices (My presets holds action rows only). Layout, top to
  bottom: My presets section FIRST (save row, one row per user preset, delete row,
  copy row, import row), Weather section (twinkle toggle; transparency, density,
  particle size, wind sliders; Snow Shape, Rain Shape, Weather Type, colour,
  twinkle colour, lightning colour choices — several hidden per §4 rules),
  Tap particles section (burst toggles; count, size, speed, alpha, force sliders;
  effect, shape, colour, behaviour choices), Tweaks section (snowflake button + action +
  hold-restart, Hide TikTok AI button, shake-to-shatter + force, transparent comments +
  alpha, Keep video full-size), Panel tweaks section (since 0.8.8, between Tweaks and
  Tweaks for TikTok: Hide + button, + under search, Hide Shop tab, Hide Inbox badge,
  Hide Following/For You, Hide Friends tab, own-avatar tab, Hide panel labels,
  Rename tabs + 6 name rows), Tweaks for TikTok <version> section (unfollow button +
  interval), Tilkayo / Video filters / Quick button / Screen logs sections (hidden by
  default, see §4), Language section (language row), **version row**,
  and the credit section `by DeepSeek & @openjdk17` LAST.
  - The version row (`addSettingsRow(VERSION, "", () -> onVersionTapped())`, ~118) sits
    directly above the credit section and opens the service dialog after 7 quick taps (see §8).
  - Config section (0.8.5) also holds Copy config / Import config rows
    above Reset settings: copy puts `Presets.encode` of a one-item
    snapshot("config", cfg) on the clipboard; import parses the first
    preset line, `Presets.apply` + `load()` + `broadcast()`.
  - Name marks (★/+ via `onName`, added 0.8.5) were REMOVED in 0.8.6:
    buggy in practice and not worth the name-drawing hot path.
    Preset slots 43/44 and L10n keys 258-261 stay as unused slots —
    do not renumber.
- `load()` (~289): the ONLY place settings are read. Reads prefs via `margyt().getInt/getBoolean`
  into `Config` fields, everything clamped. Defaults live in TWO source places that must
  match: field initializers in `Config.java` and the default arguments in `load()`.
  Registration calls in `onStart` pass `cfg.*` values (already loaded), never literals.
  (`Presets.parse()` additionally has tail defaults for missing preset slots — §7.)
- `onSettingsChanged(key)` (~128): `load()` + `broadcast()` (refresh all live SnowViews).
  For key `lang` it also logs that the settings language applies after a plugin restart
  (rows are registered only in `onStart`).
- Lifecycle: `onActivityResumed` → `attach()` adds a `SnowView` into `android.R.id.content`
  tagged `margyt.whimsy.overlay` (if one already exists — only `refresh()`); `onActivityPaused`
  → `detach()`; `onStop` → remove all layers. Static list `LIVE` + `track/untrack`:
  SnowView registers/unregisters itself in `onAttachedToWindow/onDetachedFromWindow`;
  the plugin broadcasts refreshes through that list.
- User preset UI: `registerPresetRow` (~169; note the host APPENDS dynamically registered
  rows at the very end of the sheet in the current session — after a plugin restart they
  appear in the My presets section, which is now the FIRST section of the sheet, in
  registration order), `applyUserPreset` (~179),
  `openDeletePreset` (~188; host chooser via `margyt().choose(...)`, `Selected.selected(int)`;
  NOTE: deleting only drops the preset + its `registeredPresets` marker — the host has no
  remove-row API, so the stale row stays in this session's sheet and tapping it silently
  does nothing (`applyUserPreset` finds nothing); full cleanup needs a restart),
  `openSavePresetDialog` (~221; dark-styled dialog with a name field — typing is via the
  system keyboard; window background, title and button colours are forced dark because the
  default AlertDialog in this theme is white and clashes with the host sheet).
- Service dialog: `onVersionTapped` (~329), `openDebugMenu` (~384), `debugInfo()` (~340),
  `findTextByContent` (finds a TextView by its text — `android.R.id.alertTitle/button1`
  do not exist in the public API stub).

## 4. SnowView.java — rendering and physics

One full-screen `View` over the app. Its own `dispatchTouchEvent` always returns `false`
(it never consumes touches).

- **Touches and the finger trail — important**: a plain `View` only ever sees `ACTION_DOWN`;
  once another child accepts the touch, `ACTION_MOVE` events go straight to that child and
  never reach this view. Therefore `installWindowWatch()` (~401) wraps the window's
  `Window.Callback`: callback `dispatchTouchEvent` first records the event
  (`trackFromEvent(event, true)`, converting window coordinates to local ones with the
  `getLocationOnScreen` delta against the decor view), then forwards EVERYTHING to the
  original callback. The wrapper must delegate ALL `Window.Callback` methods to the
  original (panels/menus break otherwise). Installed in `onAttachedToWindow`, removed in
  `onDetachedFromWindow` (`removeWindowWatch` restores the original callback only if the
  current one is still ours). If `getCallback()` returns `null` (bare PhoneWindow), no
  wrapper is installed and only the DOWN fallback via our own `dispatchTouchEvent` works.
- `trackTouch(action, x, y, id, spawnBurst)` (~343 area): DOWN → `tapPending` + trail anchor;
  MOVE while `pointerDown` → `dragX/dragY` + `dragPending`; UP/CANCEL → reset.
  It is called twice per event (window callback + own dispatch): the window
  path feeds MOVEs (dispatch sees only DOWN once a child accepts), the
  dispatch path overwrites Pt with exact local coords and is the ONLY one
  allowed to spawn DOWN bursts (`spawnBurst=!windowCoords`, 0.8.47 — the
  window path used to double-spawn at stale-offset coords, seen as bursts
  in the top-left corner after a reset). The window->local offset is NOT
  cached (0.8.48, restored per-event sampling as in 0.7.31/0.8.1): the
  0.8.4 cache could sample once during a startup animation and poison
  every window-path drag coord until the next layout change. 0.8.49:
  offset is now this view's SCREEN location and window-path coords come
  from MotionEvent raw coords (local = raw - viewLoc) — decor-relative
  deltas proved wrong on device (decor loc is not the window origin
  there, trail particles still went top-left). `stars` dump prints
  tOff=/trail=/down=/drag= for touch-coord diagnosis. NOTE (0.8.50):
  the actual top-left burst bug was `drawSprite`'s matrix order —
  post* ops prepend (M' = Op*M), so T(cx,cy) ended up innermost
  and the sprite centre landed at scale*(cx,cy): burst sprites
  at scale~0.3 were pulled toward the origin (top-left), weather
  at scale~1 looked fine, confetti (direct canvas.translate)
  fine. drawSprite now uses pre* ops (T*R*S*T(-o)). Do not
  "restore" post* there.
- **Finger trail** (in `onDraw`): while the finger is held and `burstTrail` is on, every
  `14dp` of travel along the segment from the anchor spawns `trail()`, interpolated along
  the segment, max 8 steps per frame. Per-effect counts come from the separate
  `trailCount` slider (since 0.5.5; full table in the Burst effect bullet below):
  particles/fog use `trailCount`, lightning `max(1, trailCount/2)`, ring one small ring.
  Particle trail speed ×0.35 of burst speed, life ×0.7.
- **Tap burst**: only if `burst && burstTap` and (`burstAnywhere` or the tap hit a clickable
  element — `clickableAt` walks the decor tree recursively, skipping this view).
- `spawnBurst` (~729): pool `BURST=260`. Per particle: random angle, speed
  `d*(90+rnd*320)*speedScale`, upward kick `-60dp*speedScale` (except spray mode),
  life 0.45–0.9 s × lifeScale, `bkind` from `kindForShape(burstShape)`, `btint` from
  `assignTint(burstColour)`, radius
  `d*(1.8..4.8) * (speedScale < 1f ? 0.8f : 1f) * burstSize/100` (note: keyed on
  `speedScale`, not on tap-vs-trail — tap speedScale = burstSpeed%×burstForce%,
  trail = 0.35×burstSpeed%, so a slow tap also gets the 0.8 factor), spin `bvr`.
  (All `*dp` values are already multiplied by display density `d`.)
- **Burst behaviour** (`burstBehaviour`): 0 = down (gravity `900dp/s²` down — the historical
  behaviour); 1 = spray (NO gravity and no upward kick; velocity damped
  `v *= max(0, 1-1.6*dt)` so the spray decelerates); 2 = gyroscope (below).
  Behaviour applies to tap bursts and to the trail alike (same spawn/draw path,
  for particles; lightning/fog ignore gravity modes).
- **Burst effect** (`burstEffect`, since 0.5.0): 0 = particles (default path above);
  1 = lightning — `spawnBolts` writes jagged 6-point polylines from the tap point
  (`BOLTS=28` round-robin slots, step length scaled by `burstForce`, life 0.28–0.46 s),
  drawn as coloured stroke + thin white core, count = `burstCount`
  (trail: `trailCount/2`); 2 = fog — `spawnFog` puffs (`FOGS=80`) that expand
  ~3.2× and fade with a sine envelope at 35% of `burstAlpha`, radius from
  `burstSize` (trail: ×0.6 scale, `trailCount` puffs); 3 = ring (since 0.5.5) —
  expanding shockwave circles (`RINGS=28`, radius from `burstSize`×`burstForce`,
  life 0.5 s, one per tap/step regardless of counts);
  4 = explosion (since 0.5.18) — `spawnExplosion`: flash + layered fireball +
  shockwave ring + rising smoke (`EXPLOSIONS=20`, radius from size×force,
  life 0.5 s) plus flying embers (`EMBERS=180`, gravity, fire palette,
  count = `burstCount` tap / `trailCount`×2 trail at 0.5 scale; plain taps/drags in this effect draw only a dot/line
  since 0.7.12 moved that behaviour to its own effect 5 (Dot line: tap =
  one dot, drag = fading path segments + a solid strip from the start
  dot to the finger dot); with `pinDraw` (0.8.5) effect-5 taps/drags
  also append to persistent pinDots/pinSegs (caps 200/600), drawn by
  `drawPinMarks` after the fading marks, cleared by a double-tap or
  when the toggle goes off. The chain is continuous end to end since
  0.8.15: the first trail segment starts at the DOWN point itself
  (not one step away), and pointer UP closes the stroke with a final
  segment + end dot at the release point — so start dot → segments →
  end dot stay joined after the solid drag strip vanishes;
  6 = glass (since 0.7.13) — `spawnGlass`:
  jagged crack web (`CRACKS=24`, 7-11 rays of 4 points, revealed over
  0.12 s, fade 0.55 s, white strokes scaled by `burstAlpha` plus a
  faint ring joining neighbouring mid points) plus triangular shards
  (`SHARDS=140`, gravity 900dp/s², bounce floor 0.7 / walls+ceiling
  0.45, light blue-white shades, life 0.7-1.4 s; tap: `burstCount`
  shards at `burstSize` scale, trail: `trailCount/2` at 0.45 scale,
  typing at 0.5x typing size);
  7 = confetti (since 0.8.7) — `spawnConfetti` reuses the burst pool
  with spawnShape override CONFETTI_KIND=12 and random-palette
  colour; drawn as fluttering coloured rectangles (own draw branch),
  physics = drag + gentle terminal fall + sine flutter (the
  burstBehaviour setting does not apply and its row hides);
  8 = bubbles (since 0.8.7) — `spawnBubbles` overrides shape to kind 7
  and colour to palette 1, flips velocities upward after spawn, and
  the burst physics gives kind-7 particles buoyancy (-300dp/s²) with
  wobble INSTEAD of the gravity modes (also applies to bubble-shaped
  particles from the plain particles effect);
  main bursts
  also schedule 2 delayed secondary explosions, fireball flickers, a dust
  ring and second smoke puff draw, embers have trails and some are dark
  rotating debris; speed slider stays visible for effect 4, shape/behaviour
  stay particles-only. Main colour choice is hidden for aurora/drones/matrix
  (changes nothing there). Rain direction (`rainDir`, rain/thunderstorm
  only) rotates spawn edge, motion, streaks and sprite stretch.
  Trail counts use the separate `trailCount` slider (1..30, since 0.5.5; was
  burstCount/6 particles/fog, /10 lightning). Touch tracking is
  per-pointer (own down/drag/trail/dot-line state per finger; burst
  fires on each finger's down; touchPush follows the lead/first
  pointer) — multi-touch no longer teleports trails between fingers.
  Tap-burst initial velocity
  also multiplies by `burstForce` (20..300%) in particle mode.
  Main and burst size sliders go to 400% since 0.5.0.
- **Sounds** (`Sounds.java`, since 0.5.9): synthesized PCM via `AudioTrack`
  (no assets): pop = 900→300 Hz sine chirp 80 ms; ding = 1318 Hz + partials
  decay 0.4 s; whoosh = low-passed noise 0.25 s. Triggers in
  `SnowView.trackTouch` (DOWN once via the `!pointerDown` guard): tap pop on
  any DOWN (70 ms throttle, suppressed when a like fires), like ding on
  double-tap (≤320 ms, <40dp) or tap in the right rail heart zone
  (x>82%, y 42–88%), swipe whoosh once per drag past 120dp vertical.
  Volume slider hidden unless at least one sound toggle is on.
- **Custom sound files** (since 0.5.10): users drop short `.wav/.ogg/.mp3`
  files into `sounds/` next to the plugin source (safe names only:
  `[A-Za-z0-9._-]`). The `.mtp` format forbids extra entries, so files are
  NOT packed as files: run `python3 gen_sounds.py` in the plugin folder
  BEFORE every build — it regenerates `SoundBank.java` (Base64 strings,
  alphabetical order) which the build then compiles into the dex. At
  runtime `Sounds.playCustom` decodes to `<cache>/whimsy_sounds/` and plays
  via `SoundPool`. Cache writes are atomic (0.8.55, borrowed from
  GiftBubbles' store): `Sounds.writeAtomic` writes a uniquely named
  `.tmp.` file in the same dir, renames over the target, and deletes
  stale `.tmp.` files opportunistically — a mid-write process death
  can no longer leave a truncated file that the length check in
  `bankFileIfReady` would keep rejecting/serving. URL-sound downloads
  in Plugin use the same helper. Removing/adding files shifts choice indices ≥3 — warn
  the user. Keep files short (<512 KB each; dex limit 16 MiB).
  Since 0.8.4 the bundled WAVs are stored as .ogg (same stems, same
  alphabetical order — wav masters remain in the canonical folder's
  sounds/): SoundBank.java 2.4 MB -> 365 KB. Materialization (Base64
  decode + file write) runs on a worker thread; an already-materialized
  file is detected by expected decoded length (from the Base64 padding)
  and loaded directly. Synthesized pop/ding/whoosh PCM16 buffers are
  also cached once; volume is applied via AudioTrack.setVolume.
  Since 0.8.5 there is a 4th synth kind, thunder (1.4 s darkening
  low-passed noise + short crack, cached like the others); SnowView
  schedules it 250-900 ms after a committed storm bolt when
  `thunderSound` is on (one pending at a time, cancelled on detach).
  Each toggle
  has its own sound-choice row right under it (visible only when the toggle
  is on): indices 0=Pop, 1=Ding, 2=Whoosh, 3+=SoundBank files, then URL sounds (since 0.6.21: "Add sound from URL" row fetches via
  margyt().fetch into cache/whimsy_sounds, listed in prefs `urlsounds`
  as name\tfile lines; choices rebuild on restart).
- **Ease / overlay ring** (since 0.6.14): `Ease.java` curves shape burst/
  ring/explosion/splash visuals (physics untouched). Ring-effect tap bursts
  first try `attachOverlayRing` (ring clipped to the tapped clickable view
  via its `ViewOverlay`, animated from `onDraw`); any failure falls back to
  the canvas `spawnRing`. Trail rings always use the canvas path.
- **Conditional row visibility (hiding useless settings)** (since 0.5.3, Plugin):
  the host API has no per-row visibility and the sheet is a Dialog in a separate
  window, so ALL rows stay registered and `applySheetVisibility()` toggles row
  containers in the live sheet. Recipe for adding a new hidden row:
  1. Register the row normally (never skip registration based on cfg — the
     sheet is built once from the registered rows).
  2. Add ONE rule in `rowVisible(lang, section, title, secSnow, secBurst)`:
     match the row by its LOCALIZED title (`L10n.t(lang, <KEY>_TITLE)`) inside
     its section, return `Boolean` visible/hidden, or `null` to leave alone.
     The title must be unique in the sheet (first TextView descendant of the
     row container is taken as its title; section comes from header TextViews).
  3. Done — `load()` (called every ~500 ms by SnowView and on every settings
     change) schedules `applySheetVisibility()` throttled to 350 ms,
     `onSettingsChanged` forces it immediately. Sheet window is found via
     `WindowInspector.getGlobalWindowViews()` (public API, reflection fallback to
     `WindowManagerGlobal.mViews`; marker = Burst-on-tap title;
     only while `SettingsActivity` is current; `columnOf` picks the ancestor
     with most direct children because the sheet nests an inner column with
     all headers+rows inside the ScrollView's child — do not "simplify" this).
     Any failure silently leaves all rows visible — never crash the sheet.
  Current rules: twinkle (+colour) needs weather snow/rain/storm (hidden for
  fog/aurora/drones); Snow Shape needs weather=snow,
  Rain Shape needs rain/thunderstorm, Lightning colour + Lightning flash need
  thunderstorm, Drone Shape needs drones, main colour hidden for aurora/drones;
  burstTap/burstTrail need
  the master burst toggle; burstAnywhere also needs burstTap; alpha/colour/
  effect need master && (tap||trail); burst count hidden for ring effect;
  trail density needs master && trail && effect!=ring; size hidden for
  lightning effect (bolts ignore it); speed/burst-shape/behaviour need
  particles effect; force hidden for fog and for trail-only particles
  (trail velocity ignores force), shown for lightning/ring whenever active.
  Verify live: toggle the PARENT setting inside the open sheet and watch the
  child appear/disappear without reopening; check all three languages'
  titles still match (a renamed title silently disables its rule).
  The same sheet pass attaches optional "?" help marks (`HELP_SECTION_KEYS`/
  `HELP_ROW_KEYS` + per-language texts in Plugin): badges are the generated
  round "?" icon as a compound drawable right after the title text
  (`wrapHelpHeader` for sections, `attachHelp` for rows — both tagged
  `HELP_TAG`, click opens `showWindow`). Inserting a separate badge view
  into host rows broke the switch (0.6.26) — never do that.
  Since 0.8.9 the five service-dialog categories (Sounds, Video filters,
  Tilkayo, Quick button, Screen logs — `BANG_SECTION_KEYS` in Plugin)
  ALSO get a "!" badge describing that category itself (sounds/filters/
  pets/quick button/screen log; texts intentionally do not mention the
  service dialog or the 7-tap gesture, since 0.8.15);
  where a "?" already exists the two glyphs are ONE combined
  compound bitmap ("!" left of "?"), still tagged HELP_TAG, tap
  shows bang text then help text in one window.
  (currently: Sounds + Video filters sections, Keep video full-size row). The
Sounds/Video filters/Tilkayo/Quick button/Screen logs sections are hidden from the
sheet by default (`showSounds`/`showVideoFilters`/`showTilkayo`/
`showQuickButton`/`showDebugLogs` prefs, default off; toggled in
the service dialog) — headers hide with their rows and ? badges stay attached.
Rows whose rule returns null are restored by the pass (`sheetHiddenRows`)
if we hid them earlier in the same sheet session, else re-showing a
category would leave its null-rule rows GONE until the sheet reopens.
The pass also detects the sheet's OWN language from the marker title
(tried in cfg language first, then the other two): the registered sheet
language can diverge from `cfg.effectiveLang()` after a Language choice
change or a settings reset (langPref cleared to auto), which used to
miss the marker, exit the pass and leave every conditional row visible
(fixed in 0.7.16).
Turning a category off in the service dialog also resets its prefs to defaults
(`resetCategoryPrefs` — add a case there for future hidden categories), so
re-enabling starts from scratch. Title-keyed
rules must be section-scoped when two sections share a title text: "Tap sound"
is both the Sounds toggle and the pet tap-sound choice, and an unscoped petOn
rule hid the Sounds row whenever the pet was off (fixed in 0.7.1). Section/row matching strips the suffix first (do not remove
  that strip or visibility rules break). Only add marks the owner asks for.
- **Gyroscope**: `ensureGyro` (~511) registers `TYPE_GRAVITY` (fallback
  `TYPE_ACCELEROMETER`) ONLY while behaviour==2, at `SENSOR_DELAY_UI`
  since 0.8.4 (the shake listener keeps `SENSOR_DELAY_GAME`); unregisters on detach or when leaving
  the mode. The listener low-passes the vector (0.18) and converts "fall direction in
  device coordinates" to screen coordinates by display rotation:
  0 → `(-ax, ay)`, 90 → `(ay, ax)`, 180 → `(ax, -ay)`, 270 → `(-ay, -ax)`, then normalizes
  (dead zone below magnitude 1.0). Effective gravity = normalize(`0.65*down + 0.65*tiltFall`)
  × 900dp/s², so upright phone = straight down, tilted = down+sideways, flat = down
  (fallback). If no sensor exists, gyro mode silently behaves like "down".
- **FPS cap**: the pre-0.4.6 timer gate flickered and stays removed; since
  0.6.12 an optional vsync-skip exists (`fpsrate` choice: full/30/15) — on
  skipped vsyncs the frame is redrawn with `dt = 0` (returning without
  drawing clears the view — that WAS the old flicker mechanism), physics `dt`
  is measured between stepped frames (clamp 0.05*(skip+1) s since
  0.8.53, was fixed 0.1 s — slow-motion at low refresh rates).
  Since 0.8.52 the row is "Weather FPS" (renamed from Frame rate),
  hides with the Weather section when Weather is off, and burst/
  typing particles stepped by their own choices (`burstfps` /
  `typingfps`, same 0/1/2 scale, not in presets): burst-pool
  particles carry a `btyping` origin flag and the burst loop
  updates each with `burstDt`/`typingDt` from separate counters;
  typing effects using other systems (bolts/fog/rings/explosions/
  glass) keep the weather cadence. Steppers wrap counters modulo
  skip+1, reset their clocks while frozen (no unfreeze jump,
  0.8.53 arena fixes). Battery
  saver freeze (`saverfreeze`, default on): while `PowerManager.isPowerSaveMode()`
  frames redraw with `dt = 0` and the loop halts (re-checks every 2 s).
  Since 0.8.2 the loop also sleeps when nothing animates (`needsFrame()`:
  no live weather/bursts/shards/pets/pointers/filter/unfollow badge) —
  instead of `postInvalidateOnAnimation()` every vsync it re-wakes every
  100 ms, which is also the cadence the loader (500 ms since 0.8.4) and
  typing polls run at. NOTE (0.8.4 fix): the weather term of needsFrame()
  is `!weatherSuppressed() && !allParticlesSuppressed()` — cfg.snowOn is
  only the snowflake BUTTON, never gate weather on it (that made fresh
  installs animate weather at the 10 Hz wake cadence in half-speed).
  needsFrame() must also stay true for every other life array (boltLife,
  fogLife, stormLife, splashLife, ringLife, expLife/expDelay, emLife,
  flashLife) and idleWake is cancelled in onDetachedFromWindow.
  `applyTweaks` only runs the TikTok-AI (resource-name + label)
  detection while `hideTako` is on (entry names cached by id), and the
  rename pass restores from `renamedOriginals` without a tree walk when
  `renameTabs` is off. The dev dump shows `fpsDraw` (measured onDraw
  fps over the last 120 frames — idle should read ~10, full weather
  60/120, saver-frozen near 0) and `tweakFails`/`lastPassError`
  (per-pass counters from the runTweaks catches, in pass order).
  Dev command `presetcheck` round-trips the current snapshot
  (apply -> reload -> snapshot -> compare -> restore) and replies
  with the mismatch count.
  Tilt wind (`tiltwind`, default off) reuses the gravity sensor
  (`gyroFallX` added to the wind term).
- **Tweaks hiding** (`applyTweaks` in SnowView, run from an `OnPreDraw`
  listener on the decor view, layout-driven since 0.6.13 — an
  `OnGlobalLayout` listener sets a dirty flag and `OnPreDraw` runs the passes
  only when it is set (no timer); forced on touch DOWN/UP and on `refresh()`;
  the frame draws after the passes, so no one-frame flash; 8 consecutive
  pass failures mute the passes until `refresh()`):
  one recursive decor walk applies three toggles (all default off since 0.6.17):
  `hideCreate` — view whose content description is Create (or RU/UK equivalents)
  in the bottom 20% (`GONE`;tab bar is a LinearLayout so remaining tabs
  redistribute evenly, no gap); `searchPlus` (row visible only with
  hideCreate on) draws a small "+" under the top-right Search icon
  (`drawSearchPlus`, icon found by contentDescription Search/Поиск/Пошук
  in the top-right zone) and the window-callback consumes taps on it to
  `performClick()` the remembered native create view (`createBtnView`
  captured in `applyTweaks`), opening video creation (small ringed
  plus close under the magnifier, no fill); `snowOn` — draws a
  snowflake button under the top-left eye icon (`findEyeIcon` finds
  TikTok's dimming toggle by its "Dimming…" content description
  (RU/UK Затемнение…) or eye resource name, shown views only, in the
  very top strip (the Friends tab has the same eye lower down — the
  0.11h top bound keeps the button feed-only; a LIVE badge ImageView
  hugging the top-left corner anchors it when LIVE replaces the eye,
  and a top search field suppresses it on search screens); no
  fallback spot) and
  consumes taps on it to flip
  `Plugin.snowDisabled` (runtime only): snowAction=1 suppresses only
  background weather (main loop, splashes, fog/aurora/drones/matrix
  scenery, storm timer/flash/bolts), snowAction=2 suppresses those
  too plus all particle draws+spawns (bursts/trail/typing/explosions/
  glass); snowAction=3 (registered only when the Debug logs section
  is enabled, labelled "(Hidden)") toggles screenLogOn instead, with
  load() syncing snowDisabled=!screenLogOn; holding the snowflake
  ≥600 ms restarts TikTok when the separate snowHoldRestart toggle
  is on (any action mode; restartTikTokSoon). The option list is
  fixed at registration (host has no dynamic options API): without
  the section it is [0,1,2] (a stored 3 then acts as Nothing until
  the section is enabled and TikTok restarted; stored 4 from the
  removed Restart option maps to 2 in load()) —
  tweaks, pet, video filter, unfollow button and screen log stay;
  the snowflake is drawn crossed-out while disabled (plain when
  snowAction=0, taps then pass through; drawn only while the anchor
  eye/LIVE view is shown, alpha≥0.25 (relaxed so pager crossfades
  do not blink it out) and on screen AND no other-tab signs are shown
  (own-profile marks, profile stats row, Friends/Inbox titles, top
  search field — the same slot exists on Profile, whose header eye
  anchored it there before; classification matches require
  on-screen boxes, since retained pager fragments stay "shown"
  off-screen and otherwise poison the feed classification
  permanently), so it never leaks onto other tabs;
  during feed pager crossfades the last good box is reused for up
  to 2.5 s while the screen still classifies as feed (non-feed needs
  two passes in a row to clear it), so the button does not blink
  out mid-swipe; an open comments panel (shown+on-screen header —
  the retained closed panel still matches the raw header search)
  clears it immediately instead); `hideShop` — view whose content description is
  Shop (or localized equivalents) in the top 20%; `hideTako` — view with resource
  entry name `z1s` (TikTok AI floating button in the current build, bottom 20% —
  obfuscated ids change per TikTok release; since 0.6.12 a multi-signal fallback
  also matches `looksLikeAiButton`: content description or a direct child label
  "TikTok AI"/"AI"/"Tako" in the bottom-right zone).
  Turning a toggle off sets the same view back to `VISIBLE` on the next pass.
  Label/id miss = nothing happens, never crash.
  Two more Tweaks (both default OFF, separate passes, also from `OnPreDraw`):
  `renameTabs` — `applyRenamePass` rewrites tab TextViews matched by source
  OR default-renamed names (all RU/EN/UK, `L10n.TABNAMES`/`TAB_RENAMED`) in
  zones only (bottom panel y>80% for Home/Friends/Inbox/Profile; top-centre
  y<15%, x 18–82% for Following/For You), replacements from `cfg.tabNames`
  (user-editable, prefs `tabname0..5`, defaults = `TABNAMES[effectiveLang]` (no playful defaults: labels
  stay original until the user writes their own names),
  NOT part of presets; edited via 6 action rows under the toggle, visible
  only when renameTabs is on — see conditional-visibility rules),
  originals remembered per-view in `renamedOriginals` and restored when off
  (restore check runs before name matching, since custom names may not
  match any default list);
  `hidePanelLabels` (toggle directly above the rename toggle, since
  0.7.18) — `applyPanelLabelsPass` hides the bottom panel's tab labels
  (tabs 0–3 only, same zone/matching as rename; top Following/For You
  labels stay), restored when off; while on, the four bottom
  rename rows hide (Following/For You stay — top labels are not
  hidden by this toggle). Icon
  centering: hiding a label also shifts its tab icon down by 75% of
  the label height (original translation restored when off), and the
  Friends-tab story avatar container is aligned to the other icons'
  center (TikTok raises it above the row; alignStoryAvatar).
  `myAvatarTab` (toggle above Hide panel labels) — `applyMyAvatarPass`
  replaces the Profile tab icon (tab 3 label's icon via `findTabIcon`)
  with `Plugin.ownAvatarBitmap` (192px, in-memory only; superseded
  bitmaps are deliberately not recycled — other instances may still
  reference them), captured by
  `captureOwnAvatar` from the own-profile header (own-profile marks:
  Edit profile in text/content description, or the TikTok Studio entry;
  largest
  square-ish ImageView in the top half) — so it only appears
  after the user visits their own profile once; original drawable/scale
  restored when off. Recapture runs on every entry to the own profile
  (wasOwnProfile transition, latched only when the attempt actually
  refreshed the timestamp, so still-loading images retry on later
  passes) and at most every
  120 s while staying there, so avatar/account changes are picked up; `myAvatarShape` choice was removed in 0.7.32 — the tab avatar is
  always the plain captured square picture, static (no circle crop,
  no rotation). Capture picks the smallest
  photo-like candidate so the decorative wavy frame is not baked in.
  Marks and candidates require VISIBLE+shown views: MainActivity keeps
  hidden tab fragments in the tree, which otherwise recaptured a feed
  author's avatar (fixed in 0.7.33).
  `hideInboxBadge` — `applyBadgePass` finds the Inbox tab container
  (content description Inbox/Входящие/Вхідні, bottom zone), then within 2
  ancestors up hides small (≤30dp) overlapping candidates: numeric/dot
  TextViews, non-main-icon ImageViews (main icon = largest ImageView in the
  tab), badge-text groups, or small plain views in the icon's top-right
  quadrant; hidden views tracked in `hiddenBadges`, restored when off.
- **Shake to shatter**: REMOVED in 0.5.0 (it only worked on MargyT's Silly
  things page, the telemetry went with it, preset bool slot 8 is now unused).
- **Main snow/rain**: `MAX=240` particles in parallel arrays. `spawn` (~271):
  snow — radius from `2.5 + rnd^2.1 * 9.5` dp × `mainSize%` (0.8.42;
  was `1.5 + rnd^2.1 * 6.5` — read as tiny specks even at max size),
  fall speed COUPLED to size again since 0.8.45 (0.8.1 physics:
  `vy = (9 + size*4.2) * (0.85+rnd*0.3) * weatherSpeed%` — small
  flakes drift ~15dp/s, big ones ~50dp/s; the 0.8.29 decoupling
  was reverted for snow only at owner request, leaves/stars keep
  size-independent speeds), sway `sin(t*freq*2π+ph)*amp + wind`.
  Snow ALWAYS falls straight down since 0.8.42: the rain-direction
  setting applies to rain/thunderstorm only (snow ignores rainDir
  in movement, exit test and respawn edge; its row hides in mode 0). Rendering keys off `activeMode`
  (== `mode`; `seenMode` tracks `activeMode`; random weather was removed in
  0.6.0 — old stored mode 6 (drones) remaps to 5, and stored 5 now always
  means drones, consistent with the host's own option list):
  rain/thunderstorm (1/2) — fast streaks (620–1520 dp/s), length derived from
  speed × `mainSize%`, slight tilt, OR drops (`rainShape`==1: filled circles
  radius×1.6, short `len`, landing drops spawn expanding splash rings outside
  the picture); thunderstorm (2) additionally spawns forked ambient bolts
  (`spawnStormBolt` main + branch slot, every 1.1–3.5 s, retried off the
  picture rect) plus a brief flash clipped OUTSIDE the picture (EVEN_ODD clip,
  gated by `stormFlash`), tinted by `lightningColour`; fog (3) — main particles
  skipped, 26 big soft puffs drift with wind and wrap (`WEATHER_FOGS`, alpha
  16% of main alpha, main colour), drawn only OUTSIDE the picture
  (EVEN_ODD clip, since 0.5.17); aurora (4) — main particles skipped, three
  thick sine ribbons (green/teal/purple) clipped outside the picture;
  drones (choice/active 5) — main particles skipped,
  7 drones drift with bobbing, clipped outside the picture, opacity follows
  the main alpha slider directly (no floor, since 0.6.2); shape from
  `droneShape` (visible only for choice drones): 0 regular quadcopter
  (`drawDrone`), 1 Shahed delta wing (long nose overlapping the spine),
  2 quadcopter with slung cone bomb,
  3 blue/yellow barrel plane with front propeller (`drawShahed`/
  `drawBombDrone`/`drawBarrelDrone`). With Explosion effect, Shahed/bomb shapes and the Drone
  shoot-down toggle on (default off since 0.6.37), finger contact
  (tap/trail via `checkDroneHit`) shoots a drone
  down: big chained explosion at the drone, then it falls spinning with
  ember smoke (`droneState` 1) and respawns from the edge after a delay
  (state 2).
  Unfollow button (`unfollowBtn`, in the dynamic "Tweaks for TikTok <version>"
  category): accent round minus centred on the top edge of the active feed
  avatar (`user_avatar`, mirror of the native + badge) when following it.
  Position is recomputed every frame from the cached avatar (state re-resolves at `unfollowInterval` ticks), so it sticks to the avatar while paging.
  Video filters (`videoFilter`, category below Tilkayo; Sounds sits above
  Tweaks at its 0.6.37 place): overlay simulation clipped to the picture rect — Noise (tiled
  random tiles stepped by `t`), CRT (pre-rendered scanlines+vignette bitmap),
  VHS (lighter noise+CRT plus a rolling tracking band); strength scales
  alphas. Deterministic in `t`, so frozen frames stay frozen. Not real
  frame processing (the player surface is unreachable from a plugin).
  Noise/CRT bitmaps are recycled when the filter is turned off.
  Matrix weather (`mode==6`): glyph columns (halfwidth katakana/digits)
  with a bright head and fading trail, clipped outside the picture
  like fog/aurora/drones; per-column speed/trail/rainbow hue, glyph
  index from a deterministic hash of (column, glyph, flicker tick).
  Leaves (`mode==7`, since 0.8.7): main particles with slow flutter
  fall, wide sway and fast tumble (`vr` ±110°/s); sprite is forced to
  kind 6 (leaf) always (Snow Shape row is snow-only and hidden here, since 0.8.9). Fireflies
  (`mode==8`, since 0.8.7): main particles wander on a Lissajous path
  (no fall/rise of their own, exited = leaving any edge, respawned
  anywhere), drawn as pulsing glow dots (kind 0, alpha × sine pulse,
  scale ×3) tinted by the colour choice. Modes 7/8 draw through the
  main-particle path (the mode>=3 scenery skip whitelists them) and
  keep touch-push/twinkle support. Star weathers (since 0.8.11/0.8.13,
  from the two StarsEffect reference videos — keep them separate):
  Rainbow stars (`mode==9`) = sparse filled pastel five-pointed stars
  (kind 13); measured from the `Rainbow_stars.mp4` reference video in 0.8.28:
  ALL stars fall at a uniform ~79% of screen height/s regardless of
  size (`vy` is set from the view height at spawn — the pre-0.8.28
  size-based slow drift was ~20x slower than the video), diameter
  ~6% of screen width, colour a continuous hue function of screen
  height (305° magenta holding at the top, smoothstep easing over
  frac 0.12..0.92 to ~45° yellow at the bottom, `pastelHue` with a
  small per-particle offset); the video's angle from vertical is
  0.1° (perfectly vertical — no conflict with the owner's rule).
  Star rain (`mode==10`) = dense fast fall of mostly outlined stars
  (kind 14, filled 13 every fourth), measured from
  the `Star_rain.mp4` reference video in 0.8.28: sizes skewed small
  (median ~3.5% of screen width, largest ~9%), fall speed a random
  13–22% of screen height/s for every star since 0.8.29 (the video's
  size→speed correlation was deliberately dropped: Size purely visual),
  count is 1.6x the density slider (`wantedCount()`, capped MAX).
  Star modes lock Particle size, Density is adjustable
  (owner requests over time; stored cfg values untouched in all
  variants, dev dump shows `effDensity`/`effMainSize`):
  0.8.31 Star rain size fixed 120 + density fixed 150, both rows
  hidden; 0.8.32 Rainbow stars same lock with size 86; 0.8.43
  size TEMPORARILY unlocked (slider) in both; 0.8.44 size locked
  again at **240 (Star rain) / 100 (Rainbow stars)** and Density
  UNLOCKED (slider, 1.6x count in mode 10 as before). Currently
  hidden in modes 9/10 (`rowVisible` in Plugin): Particle size,
  Wind gusts, Wind from phone tilt. Gusts/tilt never applied to
  stars anyway (pure vertical branch ignores `wind`); the tilt
  gyro is not even enabled in modes 9/10 (`ensureGyro` excludes
  them). Stars
  leaking over the video (0.8.32): `findCommentsHeader` now
  requires `reallyShown` — TikTok's retained closed comments
  panel was false-positiving the header search, clamping
  `picture` mid-video and setting `pictureClamped`, which made
  `overPicture` skip the player-box zone entirely (leaks below
  mid-video + at zone edges). The `stars` dump now prints
  `pic=`/`pb=`/`clamped=` rects for leak diagnosis. Remaining
  edge leaks (0.8.33) came from TikTok player ANIMATIONS
  (swipes/slide transitions shrink/shift the instantaneous
  picture/player rects for a few hundred ms — measured pic
  bottom 2020->1797->1474): zones are now the 2-second temporal
  UNION of recent detections (`unionPictureRect` + pb union in
  `look()`; comments clamp still cuts after union, 3 s expiry
  unchanged). Also 0.8.33: only the FRONT activity's SnowView
  Per-mode/per-effect snapshots (0.8.46, `applyPerModeSnapshots`
  at the end of `load()`): each weather mode remembers alpha/
  count/mainsize/wind/weatherspeed/colour/twinkle/gusts/tiltwind/
  touchpush/overvideo under `wm{mode}_*` prefs, each burst effect
  its count/size/speed/alpha/force/gravity/colour/shape/behaviour
  (`wb{effect}_*`), each typing effect size/speed/count/colour
  (`wt{effect}_*`). Global keys always mirror the ACTIVE
  mode/effect; on a switch the outgoing snapshot is saved from
  cfg, then the incoming one (or Config factory defaults if never
  configured) is loaded into globals + cfg. First run seeds the
  current mode/effects from current globals; applying a user
  preset (flag `presetJustApplied`) adopts preset values as the
  current snapshots instead of loading stored ones over them.
  Since 0.8.53 snapshots also sync continuously change-only
  (sync*IfChanged each load poll) so tweaks survive a preset
  applied before the next mode switch; dedicated `_init`
  marker keys (legacy sentinels still recognized); snapshot
  errors log throttled instead of being swallowed.
  draws (`Plugin.frontActivity` gate in `onDraw`, background
  layers CLEAR-draw) — translucent activities don't pause the
  one beneath, which double-drew weather (worst in the exposed
  strip of the profile drawer) and could leak with stale
  zones. Measured repeatedly: particle positions are uniform
  (no spawn bias to any corner; perceived corner pile-ups are
  the feed's margin-only visibility + this double-draw).
  0.8.34: strict `findPlayer` (alpha>=0.99) was measured
  failing for up to 20 s on some videos (picAge huge, zones
  expired, stars everywhere) — `look()` now falls back to
  `findPlayerRelaxed` (reallyShown + alpha>=0.4 + active page
  + mostly on-screen) and `largestMedia` accepts alpha>=0.4;
  strict tier still primary. `dbgRA=` in the stars dump shows
  the last relaxed player's alpha. 0.8.38 (root cause of the
  remaining edge leaks, incl. the left strip on photo slides):
  the old union REPLACED the envelope with the instantaneous
  box after any >=2 s detection gap; a mid-animation shifted
  box then uncovered a whole strip until the next looks
  re-expanded it. Zones are now a PER-EDGE envelope with
  2.5 s decay (`picEnvAt`/`pbEnvAt`): edges keep their most
  extreme recent value, relaxing to the settled box only
  after 2.5 s without a more extreme detection. Fresh
  instances fail CLOSED (`zoneLookDone` gate in overPicture)
  instead of drawing everything with zeroed zones. Measured
  innocent along the way: zone expiry on the feed (maxGap
  554 ms steady-state), comments clamp (0 clamped frames).
  Draw counters in the stars dump: drawsMax, lastDrawn ring,
  clampF/frames, unionR (edge relaxations). 0.8.42: the
  player-box zone/clip hole applies ONLY when no frame was
  detected (as a second zone it blocked letterbox bars and the
  comments panel — owner screenshots); the effective frame is
  picture ∪ fresh adapted-wrapper box, bottom still clamp-cut;
  clamp guard lowered to 15% of height (real panels start ~30%
  down; the 0.8.37 35% guard rejected them); `findContentLeaf`
  prefers a surface/texture leaf over a full-size poster
  ImageView (shrunk comments-open surface now detected); zones
  CLEAR on the first look with no player, no media and no
  really-shown player_view (finger up) instead of waiting out
  the 3 s expiry (feed→profile lag fix; mid-playback hiccups
  keep zones because the playing player_view is shown).
  0.8.51 (arena.ai/Gemini review): the player size gate also
  accepts shrunk players (≥85% width, ≥20% height, ≥40%
  on-screen — comments-open players are ~30% height and the old
  50% gate dropped every such look, freezing stale zones);
  `pictureGoodAt` is bumped only on validated content
  detections (the player box has its own `pbGoodAt` freshness
  and is the fallback whenever the frame is stale, in both
  overPicture and the clip); envelope snap-resets on >30%
  area shrink and rejects NaN/inverted boxes; overPicture
  reads a per-frame cached clock (`frameNowMs`).
  0.8.39: some
  videos still leaked ~5-15 weather stars/frame over the
  video despite fresh full-coverage zones (mechanism not
  fully isolated; logic suppression + envelope + relaxed
  detection all verified working in snapshots), so the
  weather loop now ALSO runs under an even-odd canvas clip
  hole (effective frame rect + 4dp margin since 0.8.45, was 24dp —
  the wide margin left black bands around the video; envelope +
  clip cover the lag it was for, player-box hole
  only as no-frame fallback since 0.8.42, 3 s freshness gate,
  restored before the burst loop) — a hard paint-level
  guarantee independent of per-particle logic.
  0.8.40: the clip must be TWO sequential clipPath calls —
  one even-odd path with two overlapping holes counts the
  overlap as filled (odd) and does not exclude it (caught
  on device; matrix mode's single-hole clip was always fine). A
  top-right star pile-up report (2026-12-15) was measured benign:
  dev `stars` snapshots (settings screen, letterbox feed,
  portrait feed) show uniform positions/drawn flags with no
  top-right bias — on the feed the over-video suppression hides
  ~85% of stars, leaving only the thin top/bottom margins where
  the respawn stream feeds in, which reads as a dense top band;
  on translucent MargyT screens TWO SnowViews used to draw at
  once (480 stars) — the 0.8.33 front-activity gate prevents
  that now (only the front activity's layer draws).,
  hue CYCLES forward ~300°/s per star from a random base
  (`neonHue`, quantized to 4° steps so `filterFor` cache stays
  bounded — do not feed it unquantized hues), brightness pulses
  0.32..1.0x at a per-star rate derived from `tintIdx`, and each
  star draws a faint 1.55x halo sprite under it (neon bloom fake).
  Colour row hides in both modes and twinkle is skipped in-draw (its
  row hides too). Both star modes fall purely vertically — no sideways
  motion by ANY path since 0.8.25 (owner request): Fall direction and
  Wind rows hide for modes 9/10 and never apply (since 0.8.16), spawn
  sets `amp`/`freq`/`vr` to zero for both modes, the draw branch only
  advances `y += vy*dt` (no spin), and touch-push is EXEMPT for 9/10.
  Orientation is also locked upright since 0.8.27 (`rot = 0` at spawn
  and forced in the star draw branch; sprite points up at rot 0) —
  random static orientations read as tumbling on device even with
  dx = 0. The running plugin's `stars` dev dump is the ground truth
  for any future sideways-motion report: check amp/freq/vr/push/rot
  there before theorizing.
  (push offsets zeroed every frame in the star branch) — before
  0.8.25 a finger shove during a feed scroll was the last remaining
  sideways motion, and before 0.8.23 the residual sway/spin read as
  sideways flight on device. Do not reintroduce sway/spin/touch-push
  for stars without the owner asking again; leaves always drift
  randomly down. `overPicture()` tests the
  drawn footprint (push offsets + the 1.35x/2.4x/3x draw bumps, capped
at 30dp radius since 0.8.30 so huge particles are not all suppressed
by zones near screen edges, plus a
  4dp safety margin for non-rain modes (24dp until 0.8.45 — left
  black bands around the video; envelope + clip cover the lag),
  and `look()` refreshes at most
  100 ms stale while the finger is down; zones persist across failed
  looks and expire after 3 s without detection — `look()` must NOT
  reset hasPicture/lastPlayerBox at pass start, that was the 0.8.16
  leaves/stars slip-through) against
  BOTH the adapted frame rect and the whole player_view box
  (`lastPlayerBox`, skipped while the picture is clamped by the
  comments panel so particles still cover the panel) — the frame-only
  test let leaves/stars fly over the player whenever the frame rect
  was smaller than the rendered video or undetected.
  Tilkayo pets (`petOn` etc., category below Tweaks-TT, above Video
  filters): up to `petCount` servals (11 skins baked Base64 into
  `PetBank.java` by `gen_pet.py` from `../tilkayo/*.png`, downscaled to
  200px tall; order must match `L10n.PETSKINS`). With petCount>1 each pet keeps its
  own skin (spawn offset from the chosen base skin); a single pet
  follows the skin choice live. In rain/thunderstorm weather pets
  draw a small umbrella. With `petChaseFinger` (0.8.5) idle/walking
  pets run after the lead dragging finger instead of their anchors;
  `petPoke` counts taps per pet (1.5 s window) and 3 taps burst pink
  hearts via the spawnShape/spawnColour overrides when
  `petTapHearts` is on. Each pet roams
  clickable-view anchors (tree walk ~0.9s, stands on their top edge,
  hops between distant ones; `petNoVideo` clamps it out of the picture
  rect). Steal = snapshot the button view at natural size, `INVISIBLE`
  the real one, then RACE (fast laps between anchors) carrying the
  bitmap; drop restores it (early restore if the view jumps >160dp).
  Grabbing a racing pet/element switches to chase: the element follows
  the finger, the pet chases and re-catches it; releasing restores the
  button and the pet may re-steal soon. Dragging the pet itself throws
  it (AIR state: gravity + edge bounces, squash on bounce). Optional
  self-actions on feed: flip to next video (synthetic swipe) and like
  (synthetic tap on the like view found right of/below the avatar). The decoded sprite is recycled when the pet is toggled off.
  Sprite Base64/PNG decode runs on a worker thread since 0.8.4
  (`ensurePetBitmap` returns null until ready; generation-guarded
  against releasePetBitmap races).
  Per-action sounds (`petSpawnChoice`/`petStealChoice`/`petTapChoice`:
  0=off, else `Sounds.playPetChoice` = playChoice(idx-1) over synth +
  SoundBank + URL sounds; spawn defaults to fiji-meow). Speech bubbles
  from `L10n.PET_PHRASES` when `petPhrases`. Never steals
  switches/seekbars/avatar or in SettingsActivity. State comes from `Plugin.onFeed` author capture (only while `unfollowBtn`
  is on; the hook returns posts untouched otherwise) (nickname/
  uid/secUid; followStatus re-read live from the stored author object in
  `authorForDesc`, because the app mutates it on (un)follow), with a pixel
  badge check as fallback. The button only resolves on feed-pager
  avatars (`hasFeedPagerAncestor`); search/profile avatars reuse the
  `user_avatar` entry name but have no follow badge, so the pixel
  fallback misread them as following (fixed in 0.7.8). The pixel fallback itself now also requires the badge's white core
  at the avatar bottom centre (0.7.9). Since 0.7.10 the pixel check is one-sided (badge found = definitely
  not following; not found = unknown, stays hidden) and author matching is
  tiered exact>prefix>contains — a loose contains() let a short nickname
  hijack another author's follow state. Tap is hit-tested in the window watch and calls
  `IFollowService.sendRequest(uid, secUid, 0, callback)` on a fresh
  `FollowService()` (verified on TikTok 47.9.3: badge returns at once; the
  `X.169W` callback may fire synchronously during invoke, so set the result
  note before invoking; failure retries once with swapped uid/secUid).
  Wind vector: `d*(14*sin(0.11t) + 6*sin(0.29t)) * wind%`, optionally modulated
  by gusts (`gusts` toggle: ×~0.9–1.5 slow swell, floored at 0.15).
- **Touch push** (`touchPush`, since 0.7.15): while the finger is down, main
  weather particles (snow/rain/storm; NOT star modes 9/10 since 0.8.25 —
  stars fall purely vertically) and weather-fog puffs within reach get
  pushed away from the finger (plus a share of finger velocity, so swipes
  shove them sideways). Implemented as per-particle spring offsets
  (`pushOX/OY/OVX/OVY`, fog `wFogOX/...`) around the base path — base
  spawn/recycle/despawn untouched, offsets spring home after release and
  are zeroed on (re)spawn. Picture suppression still keys off base
  positions, so pushed sprites can peek a little past the picture edge.
  Particles leaving the bottom respawn at the top immediately (there is
  intentionally NO settle/accumulate setting anymore).
- **Video/picture avoidance**: `look()` (~540, throttled to every `lookinterval` ms (default 700) and forced
  on touch DOWN/UP for tab switches) finds the
  `player_view` (by resource entry name; candidate must span ≥85% of screen width and
  ≥50% of height and be ≥50% on-screen, and since 0.6.13 pass `isOnActivePage()`
  — a vertical `viewpager` ancestor whose nearest tall visible page is a
  different child rejects mid-swipe neighbours; ambiguous cases pass),
  preferring the largest media leaf
  inside `player_view` (the actual surface — `X.08Yq` extends `SurfaceView`;
  the `video_adapted_wrapper_container` next to `player_view` inside
  `video_visible_area_container` is an EMPTY measurement container, since
  0.6.11 the surface is searched in the player and its rect comes from
  `transformedBox()` which applies ancestor scale/pivot/translation —
  TikTok shrinks the player with scale transforms when comments open, so
  layout bounds are wider than the rendered frame; ≥8% of screen), else its
  own `video_adapted_wrapper_container` rect (actual frame; since 0.6.5 — the whole
  player_view also covers letterbox areas where particles belong; a root-wide
  adapted search in 0.6.7 could pick a neighbouring pager page and was
  reverted in 0.6.8), else the
  largest leaf covering ≥20% of the screen (fallback: the
  player itself); otherwise the largest `SurfaceView/TextureView/ImageView` (with a
  drawable) whose own area is ≥20% of the screen (best chosen by on-screen overlap).
  `setPicture` re-checks the chosen rect's area is ≥20% before caching. Candidates must
  pass `reallyShown()` (`isShown()` + effective alpha ≥ 0.05 through the
  parent chain + non-empty `getGlobalVisibleRect`; ImageView candidates also
  need a drawable whose bitmap is not mostly transparent): TikTok's tab
  ViewPager keeps off-tab feed pages laid out, and their full-screen `player_view` used to
  suppress weather on Inbox/Search/Profile entirely (fixed in 0.5.6 — do not drop the
  shown check). The rect is cached in `picture[4]` + `hasPicture` (see `debugPicture()`
  in the service dialog). Main snow is NEVER drawn over it: `overPicture(i)` (~689)
  tests strict sprite-vs-rect intersection (for rain, including line length), not just the
  centre point. When the comments panel is open the rect is clamped to the
  panel top (`clampPictureBelowPanel`), so particles cover the panel area.
  Bursts/trail are NOT filtered by the picture. The old "feed strip" and
  "on video veil" settings were removed on purpose — do not reintroduce them unasked.
- **Twinkle**: per-particle phase from the existing sway phase. The target is
  `0.5+0.5*sin(t*1.1 + ph*5)` (slow), but the value actually used is exponentially
  smoothed per particle (`twSmooth[i] += (target-twSmooth[i]) * min(1, dt*3.5)`,
  initialised at spawn from the same sine) so the blink never steps.
  Colour lerps base→twinkle colour by the smoothed value quantized to
  1/31 steps (`blendColour`, keeps the filter cache small), alpha ×(0.72..1.0).
  Works for snow (via `filterFor(pc)`) and rain (`setColor(pc)`). Per-particle twinkle
  tint index `twIdx` is assigned at spawn like the main tint.
- **Random/rainbow colours**: colour choice 6 = random palette colour per particle,
  7 = rainbow (12 hues). `assignTint(choice)` picks the index at spawn; `tintColour(choice, idx)`
  resolves it (`paletteValue` for palette/rainbow via cached `rainbowCache` from `Color.HSVToColor`);
  `PorterDuffColorFilter`s are cached in a `HashMap` (`filterFor`). For choices 0..5 the fast
  path is unchanged (one shared tint for snow, one for bursts). Burst particles use `btint[]`
  the same way.
- **Shapes (sprites)**: `sprite(kind)` (~958) pre-renders 64×64 white bitmaps into a static
  cache (shared across views); tint is applied at draw time. Kind indices: 0 dot, 1 snowflake,
  2 star, 3 diamond, 4 sparkle, 5 heart, 6 leaf, 7 bubble, 8 ring, 9 triangle, 10 plus
  (`KINDS=11`).
  SETTING indices differ: 0..4 same, **5 = mix** (random of all kinds), 6→kind5, 7→kind6,
  8→kind7, 9→kind8, 10→kind9, 11→kind10 — see `kindForShape` (~215). This preserves old
  saved "mix" values.
- `refresh()` only resets particles when shape/mode/density/rainShape changed (tracked via `seen*`);
  mainSize changes instead rescale live `rad`/`len` by ratio
  (`rescaleForMainSize`, also called per-frame in onDraw) — it is baked
  at spawn, and snow respawn cycles take tens of seconds. Rain sprites
  (rainShape>=2) draw at 2.4×rad (their spawn rad is streak-based and
  tiny); non-dot snow shapes draw at 1.35× (thin strokes vanish small);
  everything else applies live because SnowView re-reads settings every 500 ms through the
  `loader` runnable (the host does not always deliver `onSettingsChanged`).

## 5. Config.java

All fields are plain `int`/`boolean` with defaults. `effectiveLang()`: langPref
0=Auto (`L10n.deviceLang()`), 1=RU, 2=EN, 3=UK. `paletteValue(idx)`: 0 white
`0xFFFFFFFF`, 1 light blue `0xFFA8D8FF`, 2 pink `0xFFFF9CCE`, 3 gold `0xFFFFD24A`,
4 green `0xFF9BF0A0`, 5 theme accent (`cfg.accent`, refreshed in `Plugin.load()` from
`margyt().accentColour()`), default white. Colour choices 6/7 (random/rainbow) have no
single value — `colourValue()/burstColourValue()` fall back to white and are only used
on the 0..5 path.

## 6. L10n.java

Separate file for ALL user-visible strings. Table `S[key][lang]`, column order always
RU, EN, UK; key constants at the top of the file, row order in the table MUST match the
constant numbering. Prefer appending new keys at the end over inserting in the middle.
Localized option arrays: `FORMS`, `FALL`, `RAINFORMS`, `COLOURS`, `BEHAVIOUR`, `EFFECTS` (per language);
`LANG_OPTIONS` are native language names, identical in every UI language.
`deviceLang()`: Locale language `uk`/`ua` → UK, `en` → EN, anything else → RU.
New language = new column in every array + branch in `deviceLang()` + mapping in
`Config.effectiveLang()` + an entry in `LANG_OPTIONS` (+ bump clamp in `Plugin.load()`).

## 7. Presets.java (user presets only — built-in presets were removed)

- Storage: one string in prefs under key `userpresets` (via `ctx.getString/putString`).
  Format: one preset per line; fields separated by TAB: `name`, comma-separated ints,
  bool bits as a `0`/`1` string. Names are sanitized (TAB/CR/LF → space, max 40 chars)
  in the save dialog in Plugin.
- Int order (INT_COUNT=38): shape, fall(mode), alpha, density, mainSize, wind,
  UNUSED slot 6 (was fps, removed in 0.4.6 — keep the slot so old saved preset
  strings still parse to the same positions), colour, burstShape, burstColour,
  burstBehaviour, burstCount, burstSize, burstSpeed, burstAlpha, twinkleColour,
  burstForce, burstEffect (appended in 0.5.0; missing tail int parses as the
  default 100 for burstForce via a length check in `parse()`),
  rainShape, lightningColour (appended in 0.5.4; missing tail parses as
  rainShape=0 stripes, lightningColour=1),
  UNUSED slot 20 (was weatherCycle, removed in 0.6.0), trailCount (appended in 0.5.5; missing tail parses as 4),
  soundVolume (appended in 0.5.9; missing tail parses as 70),
  tapSoundChoice, likeSoundChoice, swipeSoundChoice (appended in 0.5.10;
  missing tail parses as 0/1/2; indices clamp to available sounds in load()),
  droneShape (appended in 0.5.17, slot 26), fpsChoice (appended in 0.6.12, slot 27),
  shakeForce (appended in 0.6.20, slot 28; missing tail parses as 265),
  quickButton, commentsAlpha (appended in 0.6.21, slots 29/30; missing tail
  parses 0/60), UNUSED slot 31 (was feedEffect, removed in 0.6.32), typingEffect/Size/Speed/Count/Colour (appended in 0.6.30, slots 32-36),
  lookInterval (appended in 0.6.36, slot 37; slider lived in Weather until
  0.8.8 moved it to Config, moved BACK to Weather in 0.8.41 — owner
  thought it had vanished), unfollowInterval (appended in
  0.6.40, slot 38), videoFilter/videoFilterStrength (appended in 0.7.0,
  slots 39/40), petSpeed/petSize/petSkin (appended in 0.8.0, slots 41-43),
  petCount/petStealInterval/pet*Choice (appended in 0.9.0, slots 44-48),
  matrixColour/Size/Speed/Density (appended in 0.7.2, slots 49-52),
  rainDir (appended in 0.7.7, slot 53; INT_COUNT=54), myAvatarShape
  (appended in 0.7.28, slot 54; INT_COUNT=55; slot unused since 0.7.32),
  snowAction (appended in 0.7.36, slot 55; INT_COUNT=56),
  nightWeather (appended in 0.8.5, slot 56; INT_COUNT=57; missing tail
  parses as 4 aurora).
  Bool order (BOOL_COUNT=34): burst, burstTap, burstTrail, burstAnywhere, twinkle,
  hideCreate, hideShop, hideTako, UNUSED slot 8 (was shakeShatter, removed in 0.5.0),
  gusts, stormFlash (appended in 0.5.5; missing tail bit parses stormFlash=on),
  renameTabs, hideInboxBadge (appended in 0.5.7; missing tail parses as off),
  tapSound, likeSound, swipeSound (appended in 0.5.9; missing tail parses as off),
  saverFreeze, tiltWind (appended in 0.6.12, slots 16/17; missing tail parses
  saverFreeze=true, tiltWind=false), hideTopTabs (appended in 0.6.16, slot 18), overVideo (appended in 0.6.17, slot 19), hideFriends (appended in 0.6.18, slot 20), shakeShatter (appended
  in 0.6.19, slot 21), transparentComments (slot 22), keepVideoFull (slot 23),
  typingBurst (slot 24), droneShootdown (appended in 0.6.37, slot 25), unfollowBtn (appended in
  0.6.38, slot 26), petOn/petSteal/petSound (appended in 0.8.0,
  slots 27-29), petPhrases/petNoVideo/petFlip/petLike (appended in 0.9.0,
  slots 30-33), matrixFlicker (appended in 0.7.2, slot 34; BOOL_COUNT=35;
  missing tail parses as off), touchPush (appended in 0.7.15, slot 35;
  BOOL_COUNT=36), hidePanelLabels (appended in 0.7.18, slot 36;
  BOOL_COUNT=37; missing tail parses as off), myAvatarTab (appended in
  0.7.19, slot 37; BOOL_COUNT=38), searchPlus (appended in 0.7.34,
  slot 38; BOOL_COUNT=39), snowOn (appended in 0.7.36, slot 39;
  BOOL_COUNT=40), snowHoldRestart (appended in 0.7.52, slot 40;
  BOOL_COUNT=41), haptics (appended in 0.8.3, slot 41; BOOL_COUNT=42),
  thunderSound/eraseBurst/petChaseFinger/petTapHearts/autoWeather/
  pinDraw (appended in 0.8.5, slots 42-49; BOOL_COUNT=50; missing tail
  parses as off; slots 43/44 were markSelf/markFollowing, UNUSED since
  0.8.6 — the onName marks were removed, keep the slots), weatherOn
  (appended in 0.8.14, slot 50; BOOL_COUNT=51; missing tail parses as ON).
  (Bool slots 16/17 previously held transparentComments/fullCommentVideo in
  0.5.13–0.5.15, removed in 0.5.16 — ancient 18-bit strings' bits now read as
  saverFreeze/tiltWind, harmless.)
  `snapshot()` fills in this order, `apply()` writes prefs in this order — keep them in sync.
  New snapshot fields must be APPENDED at the end (old saved strings parse with zeroes
  in missing tail positions).
- `load()` parses defensively (bad lines/numbers are skipped, never crash).
  Language and the preset list itself are NOT part of a snapshot.
- Export/import (Plugin rows "Copy presets" / "Import presets", added 0.4.4):
  export copies `Presets.encode(list)` to the clipboard; import parses pasted
  text with `Presets.parse` (same parser as `load`, lines/tokens trimmed,
  missing bool bits default burst/tap/trail to on) and merges by name
  (same name replaces). Imported names are registered as rows dynamically.

## 8. Hidden service dialog

The version is plain section text directly BELOW the credit section at the very
bottom of the sheet; the visibility pass attaches the tap counter to that text
(no settings row). The credit line above it gets a clickable
@openjdk17 span in the same pass (CREDIT_TAG + touch hit-test;
ClickableSpan clicks do not fire reliably inside the host sheet)
opening https://t.me/WhimsyMTP. `onVersionTapped()`: counts taps, resets the
counter if the gap between taps exceeds 1200 ms; on the 7th tap `openDebugMenu()` runs:
a dark dialog (same forced-dark styling as the preset dialog) showing `debugInfo()` —
version, effective/configured language, all main-snow values, twinkle state, all burst
values, preset names, live view count, last screen name (from the `onScreen`
hook), gravity/accelerometer presence — with buttons
"Test burst" (fires `SnowView.debugBurst()` at screen centre of every live view),
"Copy log" (`margyt().copyText(debugInfo())`) and Cancel. The content sits in a ScrollView and hosts switches: show/hide the
Sounds/Video filters/Tilkayo/Quick button/Debug logs sheet sections plus nothing else: function toggles live in the sheet sections themselves
(the earlier duplicate Functions switches were removed in 0.9.3).
Since 0.8.42 the dialog also hosts a "Show all settings" switch
(`showallsettings` pref, not in presets): while on, `rowVisible`
returns true for every row below the secret-category gates, so
all conditionally hidden rows show (categories themselves stay
gated by their own switches above; when one is enabled, its
inner hidden rows show too).
Version counter was reset to 0.7.0 in the build after the old 0.9.3
entries; patch increments from there until a substantial feature lands. All five
category toggles default off (fresh installs start with those sections
hidden). The Debug logs switch only reveals the secret Screen logs
category (after Quick button); the overlay itself is configured there
(screenlogon/screenloglevel/screenlogpos/screenloglines, not in presets). Developer mode (debug switch, off by default): while on,
`load()` polls `<external cache>/whimsy_dev/dev_commands.txt`; each line
is executed once (file deleted first) and the reply goes to the diary
(`dev> ...`, readable via margyt_logs) and `dev_log.txt`. Commands:
`ping`, `dump`/`state`, `burst`, `shake`, `petstate`, `stars` (since
0.8.26: per-particle `i:x,y,amp,freq*100,vr,pushOX,pushOY,rot,vy` snapshot
from `SnowView.debugStars()` — two snapshots seconds apart measure
sideways drift exactly; verified on device 2026-12-15: modes 9 and 10
both have amp/freq/vr/push all zero and dx=0 for every non-respawned
particle over ~9-10 s, even with touchPush on + wind 100 + a finger
swipe), `weather <0-6>`,
`set <key> <value>` (bool/int/string auto-typed, then `load()`),
`get <key>`. AI tooling writes the file atomically (tmp + rename). The same
protocol also listens on loopback TCP 127.0.0.1:27183 while dev mode is on
(in-app AI shells cannot write TikTok external cache; file channel remains
for humans/PC).
Diagnostics are computed on demand (`debugInfo()`), but since 0.7.14 every
diary line also lands in a capped in-memory screen-log buffer (300 lines,
`Plugin.screenLog`, levels INFO/WARN/ERROR; `plog`/`wlog`/`elog` mirror the
diary): the Screen logs category overlay draws recent lines over the video
when `screenLogOn` — newest at the bottom stacking upward (pos 0) or at the
top stacking downward (pos 1), level filter full/errors/warnings/both,
3..20 lines, consecutive duplicates merged with a (×N) counter. SnowView
adds two non-diary sources: throttled `load()` reload errors (ERROR) and the
tweaks-pass 8-failure mute (WARN).
Reset settings (Config category) clears ALL prefs (presets, devmode,
show* toggles included) and then GUARANTEES a TikTok restart
(`restartTikTokSoon`: relaunch intent + alarm fallback + killProcess
after 700 ms): the host never re-syncs already-built switch/slider
views after an external prefs clear, so without a fresh process the
sheet keeps showing stale checked states/labels even though cfg is at
defaults. Service-dialog category resets (`resetCategoryPrefs`) do NOT
restart.

## 9. Settings keys reference (prefs)

| Key | Type | Default | Range / options | Used where |
|---|---|---|---|---|
| shape | int | 1 | 0..12 forms (5=mix, 12=emoji from `emojisnow` pref) | Snow Shape row (snow only), SnowView kind/spawn |
| emojisnow | String | ❄ | max 5 grapheme clusters | emoji glyphs for shape 12 / rainshape 5 / burst emoji (random per particle; not in presets) |
| rainshape | int | 0 | 0 stripes, 1 drops, 2 stars, 3 hearts, 4 snowflakes, 5 emoji | Rain Shape row (rain/thunderstorm only) |
| raindir | int | 0 | 0 down, 1 up, 2 right, 3 left, 4 down-right, 5 down-left | Fall Direction row (snow/rain/thunderstorm only, hidden when tiltWind on; leaves random, stars straight down), preset slot 53 |
| fall | int | 0 | 0 snow, 1 rain, 2 thunderstorm, 3 fog, 4 aurora, 5 drones, 6 matrix, 7 leaves, 8 fireflies, 9 rainbow stars, 10 star rain | Weather Type row, spawn/onDraw (SnowView renders activeMode == mode) |
| weatheron | bool | true | master switch for ALL background weather (main particles + scenery); bursts/pets/filters/logs unaffected | first row of Weather section; when off, the rest of the section hides except FPS (slot 50; parse tail default on) |
| droneshape | int | 0 | 0 regular, 1 Shahed, 2 bomb, 3 barrel | Drone Shape row (drones only), preset slot 26 |
| droneshootdown | bool | false | Explosion + Drones + Shahed/Bomb only | Weather toggle (visible only in shoot-down combo), preset slot 25 |
| unfollowbutton | bool | false | direct unfollow, TikTok-version-locked | 'Tweaks for TikTok <version>' category toggle, preset slot 26 |
| unfollowinterval | int | 700 | 100..2000 ms | follow-state recheck cadence (shown only with unfollowBtn), preset slot 38 |
| videofilter | int | 0 | 0 off, 1 noise, 2 CRT, 3 VHS | Video filters category choice, preset slot 39 |
| videofilterstrength | int | 100 | 20..200 % | filter alpha scale (shown only with filter on), preset slot 40 |
| matrixcolour | int | 0 | 0 green, 1 amber, 2 cyan, 3 magenta, 4 white, 5 rainbow | Matrix only, preset slot 49 |
| matrixsize/matrixspeed/matrixdensity | int | 100 | 60..200 / 40..250 / 20..150 % | glyph size / fall speed / column density (Matrix only), preset slots 50-52 |
| matrixflicker | bool | false | — | glyphs mutate as they fall (Matrix only), preset slot 34 |
| peton/petsteal/petsound | bool | false | — | Tilkayo master / steal / sound toggles, preset slots 27-29 |
| petphrases/petnovideo/petflip/petlike | bool | false | — | speech bubbles / stay off video / self-flip / self-like, preset slots 30-33 |
| petspeed/petsize | int | 100 | 40..250 / 40..200 % | pet walk speed / sprite height scale, preset slots 41/42 |
| petcount/petstealinterval | int | 1/15 | 1..5 / 5..60 s | simultaneous pets / steal cooldown nominal, preset slots 44/45 |
| petsoundspawn/steal/tap | int | by name | 0=off, 1+ = playChoice(idx-1) | per-action pet sound choices, preset slots 46-48 |
| showsounds/showvideofilters/showtilkayo/showquickbutton | bool | false | — | sheet section visibility (service-dialog toggles; not in presets) |
| devmode | bool | false | — | file-command polling for AI tooling (service-dialog toggle; not in presets) |
| companionapi | bool | false | — | service-dialog toggle: loopback socket API (127.0.0.1:27183, execDevCommand protocol) for a companion app; file channel stays devmode-only (0.8.55; not in presets) |
| showdebuglogs | bool | false | — | secret Screen logs category visible in sheet (service-dialog toggle; not in presets) |
| screenlogon | bool | false | — | on-screen log overlay master switch (Screen logs toggle; not in presets) |
| screenloglevel | int | 0 | 0 full, 1 errors only, 2 warnings only, 3 errors+warnings | Screen logs choice (shown only with screenlogon) |
| screenlogpos | int | 0 | 0 bottom-up, 1 top-down | Screen logs position choice (shown only with screenlogon) |
| screenloglines | int | 8 | 3..20 | Screen logs slider (shown only with screenlogon) |
| petskin | int | 0 | 0..10 (PetBank order) | pet outfit choice, preset slot 43 |
| alpha | int | 50 | 10..100 | main snow alpha |
| count | int | 85 | 20..150 | main particle count |
| mainsize | int | 100 | 40..400 % | main particle size |
| wind | int | 100 | 0..200 % | wind multiplier |
| weatherspeed | int | 100 | 30..250 % | fall-speed multiplier (snow/rain/storm/leaves/stars; live vy rescale like mainSize); visible in particle modes only, preset slot 57 |
| boltfreq | int | 100 | 25..400 % | storm bolt interval multiplier (100/this); thunderstorm only, slot 58 |
| thundervolume | int | 70 | 0..100 % | thunder volume (separate from soundvolume); thunderstorm only, slot 65 |
| fogdensity | int | 100 | 10..100 % | visible weather-fog puffs of 26; fog only, slot 59 |
| fogopacity | int | 100 | 10..300 % | weather-fog alpha multiplier over the fixed 16% base; fog only, slot 60 |
| auroraspeed | int | 100 | 10..300 % | aurora ribbon/pulse time multiplier; aurora only, slot 62 |
| dronecount | int | 7 | 1..7 | simultaneous drones; drones only, slot 61 |
| lookinterval | int | 700 | 100..2000 ms | picture-detection throttle (lower = snappier tab transitions); Weather section (Config 0.8.8–0.8.40, back in Weather since 0.8.41) |
| showallsettings | bool | false | — | service-dialog toggle: show every conditionally hidden settings row (not in presets) |
| hidecreate | bool | false | — | hide centre + tab button |
| hideshop | bool | false | — | hide Shop tab (top) |
| tapclick | bool | false | — | synthesized pop on tap (Sounds section) |
| likesound | bool | false | — | chime on double-tap like / heart zone tap |
| swipesound | bool | false | — | whoosh on vertical swipe past 120dp |
| soundvolume | int | 70 | 10..100 % | sound volume (hidden when all three sounds off) |
| tapsoundchoice | int | 0 | 0..2+custom | tap sound index (0 Pop, 1 Ding, 2 Whoosh, 3+ files in sounds/) |
| likesoundchoice | int | 1 | 0..2+custom | like sound index |
| swipesoundchoice | int | 2 | 0..2+custom | swipe sound index |
| hidetako | bool | false | — | hide TikTok AI button (bottom right, id z1s + label fallback) |
| overvideo | bool | false | — | main particles also draw over the video frame (fog/aurora/drones stay clipped) |
| hidetoptabs | bool | false | — | hide Following/For You top-strip tabs (text-based, works with renames; hides their rename rows) |
| hidefriendstab | bool | false | — | hide Friends/Music bottom tab cell (hides its rename row too) |
| shakeshatter | bool | false | — | shake toggles MargyT Rubble via reflection (armed field + resumed/stop) |
| shakeforce | int | 265 | 150..400 (% of g) | shake spike threshold (row visible only with shakeshatter on) |
| transparentcomments | bool | false | — | comments panel background alpha (see tweaks pass) |
| keepvideofull | bool | false | — | pin player chain transforms to closed-comments baseline while comments open (no shrink/lift); pinning runs per-frame in tickKeepVideoPin (OnPreDraw, not layout-dirty passes — TikTok's shrink animation is transform-only and fired no layout events, which caused the old ~1 s jerk); baseline recapture only after >1 s continuously closed and >1.2 s after last open; capture attempts throttled to 500 ms (own patch: videoChain walks the player tree); pin window extends 1.5 s past last open sighting; open = cached comments header actually shown |
| commentsalpha | int | 60 | 0..100 | panel opacity % (row visible only with transparentcomments on) |
| quickbutton | int | 0 | 0 off, 1 copy link, 2 shatter, 3 test burst | floating offer() button; choice row in the hidden-by-default Quick
  button category (service-dialog toggle) |
| feedeffect | int | — | removed in 0.6.32 (never worked reliably; preset slot 31 now unused) |
| typingburst | bool | false | — | caret spark per new letter in focused EditText (100 ms poll); own section §Typing with effect/size/speed/count/colour (per-spawn colour via spawnColourChoice + choice arrays) |
| fpsrate | int | 0 | 0 full, 1 = 30 fps, 2 = 15 fps | Weather FPS: vsync frame-skip in onDraw (hidden when Weather off since 0.8.52), preset slot 27 |
| burstfps/typingfps | int | 0 | 0 full, 1 = 30 fps, 2 = 15 fps | Tap/typing particles cadence (0.8.52; not in presets) |
| haptics | bool | false | vibrate on explosions/likes | Tap particles toggle since 0.8.8 (was Sounds) (preset bool slot 41) |
| thundersound | bool | false | delayed thunder rumble after storm bolts | Weather toggle, visible only mode=thunderstorm (slot 42) |
| markself/markfollowing | — | — | REMOVED in 0.8.6 (onName marks were buggy/low-value) | preset slots 43/44 kept unused; L10n keys 258-261 kept unused |
| eraseburst | bool | false | burst at the caret whenever text in a focused EditText shrinks (any deletion; also fires when sending clears the field) | Typing toggle (slot 45; pref key was commentburst pre-0.8.8, still read as fallback); uses typing effect if typingBurst on, else tap-burst settings |
| petchasefinger | bool | false | idle/walking pets run after the dragging finger | Tilkayo toggle, visible only petOn (slot 46) |
| pettaphearts | bool | false | 3 quick taps on a pet burst pink hearts | Tilkayo toggle, visible only petOn (slot 47) |
| autoweather | bool | false | 22:00-06:00 activeMode = nightWeather | Weather toggle (slot 48); hour cached 60 s in load() |
| nightweather | int | 4 | 0..6 weather modes | Weather choice (slot 56), visible only autoweather |
| pindraw | bool | false | Dot-line strokes persist until double-tap clears | Tap particles toggle (slot 49), visible only effect=5 active |
| saverfreeze | bool | true | — | freeze last frame while battery saver is on |
| tiltwind | bool | false | — | phone tilt adds side wind (gravity sensor) |
| touchpush | bool | false | — | finger (while down/dragging) pushes weather particles + weather fog aside, spring return; preset slot 35 |
| renametabs | bool | false | — | playful/custom tab names (Home/Friends/Inbox/Profile + Following/For You) |
| hidepanellabels | bool | false | — | hide bottom panel tab labels (icons only, icons centered); hides the four bottom rename rows while on, preset slot 36 |
| myavatartab | bool | false | — | Profile tab icon becomes own avatar (captured on own profile visit, recaptured per visit); preset slot 37 |
| profileswitch | — | — | REMOVED in 0.8.54 (feature cut by owner request; preset slot 51 kept unused; L10n keys 301-302 kept unused) | — |
| myavatarshape | int | — | removed in 0.7.32 (preset slot 54 unused) | was tab avatar shape choice |
| searchplus | bool | false | — | small "+" under search opens creation (only with hideCreate on), preset slot 38 |
| snowbtn | bool | false | — | snowflake button under the eye icon (tap toggles snowDisabled), preset slot 39 |
| snowaction | int | 1 | 0 nothing, 1 weather only, 2 all particles, 3 screen logs (Hidden; only registered when showDebugLogs on) | Snowflake action choice (shown only with snowbtn), preset slot 55 |
| snowholdrestart | bool | false | — | hold snowflake ≥600ms restarts TikTok (shown only with snowbtn), preset slot 40 |
| tabname0..5 | String | per-language defaults | max 16 chars in UI | custom tab names, NOT in presets |
| hideinboxbadge | bool | false | — | hide Inbox message-count badge/dot |
| colour | int | 0 | 0..8 (0..5 palette, 6 random, 7 rainbow, 8 accent mix variants) | main tint |
| twinkle | bool | false | — | twinkle blend on/off |
| twinklecolour | int | 5 | 0..8 | twinkle tint |
| lightningcolour | int | 1 | 0..8 | thunderstorm bolt tint (thunderstorm only) |
| gusts | bool | false | — | slow wind swell modulation |
| stormflash | bool | true | — | flash on thunderstorm strike (thunderstorm only) |
| trailcount | int | 4 | 1..30 | finger-trail spawn count per step (master+trail, not ring) |
| trailspacing | int | 14 | 4..40 dp | finger-trail step distance (master+trail), preset slot 64 |
| burstgravity | int | 100 | 10..300 % | gravity multiplier (burst particles incl. gyro mode, glass shards, explosion embers); visible for effects 0/4/6, preset slot 63 |
| burst | bool | true | master switch | tap/trail gates |
| bursttap | bool | true | — | tap burst |
| bursttrail | bool | true | — | finger trail |
| burstanywhere | bool | false | — | tap burst without clickable hit |
| burstshape | int | 1 | 0..11 forms | spawnBurst kind |
| burstcolour | int | 0 | 0..8 | burst tint |
| burstbehaviour | int | 0 | 0 down, 1 spray, 2 gyroscope | burst gravity |
| burstcount | int | 26 | 5..80 | tap burst count (hidden for ring effect) |
| burstsize | int | 100 | 40..400 % | burst particle radius |
| burstspeed | int | 100 | 30..250 % | burst speeds |
| burstalpha | int | 100 | 10..100 | burst alpha (independent of main) |
| burstforce | int | 100 | 20..300 % | tap burst initial velocity multiplier |
| bursteffect | int | 0 | 0 particles, 1 lightning, 2 fog, 3 ring, 4 explosion, 5 dot line, 6 glass, 7 confetti, 8 bubbles | tap/trail effect mode |
| lang | int | 0 | 0 auto, 1 RU, 2 EN, 3 UK | effectiveLang (applies on plugin restart) |
| userpresets | String | "" | encoded presets (§7) | Presets.load/persist |

## 10. How to change typical things

- **New setting**: field in Config → read with clamp in `Plugin.load()` → row in
  `Plugin.onStart` (same key!) → use `cfg.<field>` in SnowView (it re-reads settings
  every 500 ms, no extra wiring) → optionally append to Presets snapshot (end only).
- **New particle form**: new case in `SnowView.sprite()` + bump `KINDS` + mapping in
  `kindForShape()` (mind the mix=5 reservation) + names in all `L10n.FORMS` rows.
- **New colour/mode**: new index mapping in `Config.paletteValue` /
  `SnowView.assignTint+tintColour` + names in all `L10n.COLOURS` rows
  (+ clamp range in `Plugin.load()`).
- **New UI string**: append key to L10n constants + row to the `S` table (RU/EN/UK) +
  use via `L10n.t(lang, KEY)`.
- **New language**: §6.
- **Version bump**: `manifest.json` version AND `Plugin.VERSION` — always together.
- **Icon**: PNG RGBA, ≤1 MiB (MargyT rejects larger icons at install: "over the size
  limit"; the dex limit is separate). 256×256 since 0.8.4 is plenty for the
  plugin list. In this environment python3 +
  Pillow are installed in the proot (`apk add python3 py3-pillow` if gone) — resize with
  PIL `Image.resize((256,256), Image.LANCZOS)`, save `optimize=True`, verify alpha at
  corner pixels if transparency matters.

## 11. Gotchas

- After any code change, reinstall AND restart TikTok (`margyt_restart`) — otherwise the
  old dex keeps running and your changes "don't work".
- The host settings sheet shows values captured when it was opened; labels inside an
  already-open sheet can lag behind the real prefs. Close/reopen the sheet to verify.
- For touch tests use `phone_swipe`/`phone_tap` (real input-system gestures).
  `margyt_swipe` injects events directly into the decor view and BYPASSES
  `Window.Callback` — the finger trail will not trigger through it.
- `margyt_screenshot` does not show dialog windows (settings sheet, choosers, dialogs);
  use `phone_screenshot` / `phone_ui` for those. Coordinates in `phone_ui` dumps for
  dialog windows can be offset when the keyboard is open — tap by what the screenshot shows.
- Dynamically registered settings rows (saved presets) appear at the END of the sheet in
  the current session, and in their proper section after a plugin restart.
- Renaming a prefs key resets that user setting (keys are the stored contract).
- Changing a default requires touching both places in §3 (Config initializer + `load()`
  default; plus the `Presets.parse()` tail default if the setting is preset-backed).
- The plugin folder may contain extra files (this notes file, `history.txt`, the dated
  snapshot folder). The builder ignores them — the `.mtp` still gets exactly 3 entries.
  Never put `AI_NOTES.md` or `history.txt` into the `.mtp` (see Rules at the top).
- Current USER values live in TikTok's private prefs for this plugin, not in the sources;
  code defaults only apply to fresh installs. Don't "restore" user values from memory —
  read them from the settings sheet if you need to.
