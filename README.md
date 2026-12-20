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

Whimsy is built as a MargyT plugin (`.mtp` package containing `manifest.json`,
`classes.dex` and `icon.png`) with the Margy Code toolchain on the phone
(ECJ + d8, Java 8 syntax only). The `.mtp` artifact is not kept in this
repository; it is rebuilt from sources on every release.

## Layout

```
manifest.json          id, name, version, author, description, entry, min_api
icon.png               plugin icon (256x256)
java/jdk17/whimsy/     plugin sources (Plugin, SnowView, Config, L10n, Presets, ...)
sounds/                bundled sound samples
history.txt            version changelog, newest first
AI_NOTES.md            design/developer notes for humans and AIs modifying the plugin
Изменения.txt          summary of the latest version's changes (Russian)
```

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE). Same license as
MargyT itself: the code may be used and modified freely, but distributed
modified versions must remain open under GPL-3.0.
