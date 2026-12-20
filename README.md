# Whimsy

Copyright © 2026 sil0kf

A [MargyT](https://git.narez.xyz/narezany/MargyT) plugin (`jdk17.whimsy`) that adds
customizable weather and particle effects on top of TikTok:

- Weather overlays: snow, rain, thunderstorm, fog, aurora and more, with
  per-mode settings (size, density, speed, wind) and separate frame-rate control.
- Tap bursts and a finger trail: particles, lightning, fog, rings and
  explosions that react to touch, with optional synthesized/custom sounds.
- User presets with per-mode/per-effect snapshots, and a UI localized in
  Russian, English and Ukrainian.

Current version: **0.8.55** (see `manifest.json` and `history.txt`).

## Building

Editing the sources needs no copying anywhere — just change the code in
your clone. Building is a separate step, and the reference build happens
on an Android device:

1. You need the MargyT host app ("Margy Code") on an Android device with
   TikTok. Copy the whole plugin folder there — any path works — and use
   that device path below.
2. Build with `margyt_plugin_build(folder="<folder-on-device>")`. This
   compiles the Java 8 sources (ECJ + d8) and produces `jdk17.whimsy.mtp`
   next to the sources — a package of exactly `manifest.json`,
   `classes.dex` and `icon.png`.
3. Installing is optional and separate: `margyt_plugin_install(...)`
   builds and loads the plugin into the running TikTok, after which
   TikTok must be restarted (`margyt_restart`) for the new classes to
   take effect.

No device handy? An AI assistant can compile-check or even assemble an
`.mtp` locally with its own ECJ/d8/Android SDK toolchain, but treat that
as a sanity check only: a home-built package may be assembled
differently from the Margy Code build and may not load correctly in
MargyT.

Built `.mtp` files are not kept in this repository; they are rebuilt
from sources and published as GitHub Release assets for tagged versions.

## Layout

```
manifest.json          id, name, version, author, description, entry, min_api
icon.png               plugin icon (256x256)
java/jdk17/whimsy/     plugin sources (Plugin, SnowView, Config, L10n, Presets, ...)
sounds/                bundled sound samples
history.txt            version changelog, newest first
AI_NOTES.md            design/developer notes for humans and AIs modifying the plugin
AI/                    reference docs (MargyT plugin format, see AI/plugins.md)
```

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE). Same license as
MargyT itself: the code may be used and modified freely, but distributed
modified versions must remain open under GPL-3.0.
