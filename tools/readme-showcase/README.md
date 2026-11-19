# README filming

This source set runs an isolated NeoForge 1.21.1 client. It creates a peaceful void world, builds a quartz-and-cyan dojo, and records fifteen movement sequences in three views. The game receives actual key states; NFP's normal prediction, packets, server authority, collision and animation code perform the actions. No animation-preview commands or recorded-frame position overrides are used.

The skin source is `docs/assets-for-readme/delphinium-alex.png`: **Delphinium (Alex)**, an original slim-model skin by **Yagen**. The recording source set replaces the local skin supplier, rather than changing an account skin. Its cinematic camera follows the real player with a short dolly arc. The two NFP columns use the shipping camera implementations, a 4.5-block camera distance and zero vertical offset to keep the full body visible.

## Record

Use Java 21 for Gradle and make Java 17 available for common compilation. Reuse the same Gradle user home for compilation and launch; mixing cached absolute classpaths from different homes can cause duplicate launcher modules.

From the repository root:

```powershell
.\gradlew.bat -p platforms/neoforge-1.21.1 --init-script ../../tools/readme-showcase/showcase.gradle --no-configuration-cache -PshowcaseRun=take-01 runClient
```

Choose a fresh run name. Add `-PshowcaseFilter=combo-flow` to select a sequence, or `'-PshowcaseViews=auto,fixed'` to select views. Runs default to all sequences and all three views. The client exits normally after capture. `SHOWCASE_FINISHED` and a complete `takes.json` establish completion; Gradle exit zero alone is insufficient because the client can also stop after a capture failure.

Worlds and configuration stay in `platforms/neoforge-1.21.1/build/tmp/readme-showcase-instance`. Each world is named `NFP-Filming-<run>`. Raw PNGs and observed state records are written to `build/readme-showcase/<run>`. Position, inventory and movement resources are reset between takes on the integrated server, before recording starts. Flight assistance and movement-attribute boosts are not used. The void spawn is constructed before admitting the player.

The main camera replacement and skin supplier access are deliberately tied to Minecraft 1.21.1 field names. They apply only when the initialization script adds this source set to the client run. These classes and recording assets are excluded from ordinary mod JARs.

## Export

Install Pillow in the Python environment used for exporting. Then:

```powershell
python -B -m unittest discover -s tools/readme-showcase -p 'test_*.py' -v
python tools/readme-showcase/export.py --capture build/readme-showcase/take-01 --output docs/assets-for-readme
python tools/readme-showcase/export.py --output docs/assets-for-readme --verify-gallery README.md
```

The exporter rejects missing action states, incomplete frame sets, invalid frame timing and flying-kick takes without a damaged target. It exports GIFs at 512×288 with at most 15 samples per simulation second. The original game-tick intervals determine GIF durations; frame dropping does not accelerate playback. A shared 96-colour palette, transparent frame differences and a six-level temporal colour tolerance reduce file size. Temporal comparison uses the previous displayed frame to bound accumulated error. Original 960×540 frames remain available for higher-quality video editing.

`captures.json` records per-take actions, frame ticks, travel, target health, encoded dimensions, timing and SHA-256 values. Inspect representative action and transition frames in every view before publishing. Required action states alone do not establish good framing. Prefer rerecording with more map clearance or an adjusted recording camera over altering player animation, movement attributes or collision behavior for a shot.
