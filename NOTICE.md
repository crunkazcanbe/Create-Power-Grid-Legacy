# Create: Power Grid Legacy - NOTICE

This is a Minecraft 1.12.2 (Cleanroom / Forge) port of:

* **Create: Power Grid** by **patryk3211** (https://github.com/patryk3211/PowerGrid, branch architectury-1.20.1/dev,
  commit f2f987d) - **Apache License 2.0** for the whole repository, code and art ("Copyright 2025-2026 patryk3211",
  see LICENSE). The electrical solver (electricity/sim/**) is upstream code, mechanically adapted to Java 8 syntax and
  the 1.12 API; the rest is upstream code rewritten for 1.12 (modified files carry a "Modified 2026 for Minecraft 1.12.2"
  note). Upstream textures, models, sounds, language files and Ponder structures are used as they are (1.20 models are
  baked at load time by our own model loader). Translations: the upstream Crowdin contributors.
* **Create: Power Chip** by **AmeliaCute** (https://github.com/AmeliaCute/Create-Power-Chip, commit 300a910) -
  **MIT** (declared in the project's mod metadata, mod_license=MIT; see LICENSE-MIT-PowerChip.md). Ported and adapted to
  this port's circuit API.

It is an add-on for **Create Legacy+** (Pride's 1.12.2 Create port, based on Siepert123's Create Legacy, MIT); a few
textures in assets/powergrid/textures/block/_create come from **Create** (simibubi & the Creators of Create, MIT).
Bundled library: **EJML** 0.40 (Peter Abeles, Apache License 2.0), shaded under org.patryk3211.powergrid.shadow.

Port changes (Apache 2.0 section 4b - "prominent notices"): 1.12 block/tile/behaviour framework, wires stored as world
data instead of entities (no transmission-line merging), 1.12 networking/sync, model baking, Create Legacy+ kinetics and
recipe integration, Ponder on Create Legacy+'s Ponder. Port by crunkazcanbe.
Made with AI (Claude Opus 5.5), directed by Josie.
