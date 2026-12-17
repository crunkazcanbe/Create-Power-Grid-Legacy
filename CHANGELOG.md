# Changelog

## 0.2.0 - 2026-12-16

**Create: Power Grid Legacy 0.2.0 (PREVIEW)** — adds a port of Create: Power Components.

- **Create: Power Components 1.3.0** (MIT, upstream art and buzzer sound) as a third mod id `moregrid`: Circuit Transformer (up to 30 turns), Cartridge Fuse (I²t trip, blown marker, right-click with a fresh fuse to replace), SCR Thyristor (gate-latched), Zinc-Carbon Dry Cell, Buzzer, DIP switch and Rotary Switch for circuit boards.
- Demo boards for a triode amplifier, an SCR latch, a fuse and a transformer (`/pgcircuit demo`).
- Fixed a client logger crash.

**Requirements:** Create Legacy+ 26w51a or newer, plus its MelonLib / CTM / MixinBooter.

PREVIEW — expect bugs, please report them in Issues (attach `logs/latest.log`).

**Credits:** Create: Power Grid by patryk3211 (Apache-2.0). Create: Power Chip by AmeliaCute (MIT). Create: Power Components by W00PKER and the MoreGrid contributors (MIT, `LICENSE-MIT-PowerComponents.md`). Made with AI (Claude Opus 5.5), directed by Josie.

### Screenshots
![circuit transformer](https://raw.githubusercontent.com/crunkazcanbe/Create-Power-Grid-Legacy/main/docs/images/circuit_transformer.png)
![rotary switch](https://raw.githubusercontent.com/crunkazcanbe/Create-Power-Grid-Legacy/main/docs/images/rotary_switch.png)
![triode amplifier board](https://raw.githubusercontent.com/crunkazcanbe/Create-Power-Grid-Legacy/main/docs/images/triode_amplifier_board.png)

## 0.1.0 - 2026-12-09

First public **PREVIEW** of **Create: Power Grid Legacy 0.1.0**: unofficial 1.12.2 port of Create: Power Grid + Power Chip (real circuits for Create) for Create Legacy+.

- **Real electricity for Create**: the upstream circuit solver (Ohm's law, voltage, current, resistance) is ported as is.
- Generators driven by rotation, electric motors, wires and connectors, switches, resistors, gauges, voltage dividers and clutches
- Battery multiblocks, solar panels, and display support (batteries and clutches on Display Links)
- **Power Chip**: circuit boards you program in an editor, and chips nested inside chips
- Ponder scenes and goggle tooltips like upstream

**Requirements:** Minecraft 1.12.2 (Forge or Cleanroom). **[Create Legacy+](https://github.com/crunkazcanbe/Create-Legacy-Plus/releases)** 26w50a or newer, plus its MelonLib / CTM / MixinBooter

**PREVIEW — expect bugs.** Please report them in Issues (attach `logs/latest.log`).

**Credits:** **Create: Power Grid** by patryk3211, Apache License 2.0 (code and art, see `LICENSE`). Modified files carry a "Modified 2026 for Minecraft 1.12.2" note, and the changes are listed in `NOTICE.md`. **Create: Power Chip** by AmeliaCute, MIT (`LICENSE-MIT-PowerChip.md`). **EJML** 0.40 by Peter Abeles (Apache-2.0), shaded. A few textures from **Create** (simibubi & the Creators of Create, MIT). Made with AI (Claude Opus 5.5), directed by Josie.

