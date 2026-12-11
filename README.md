# AeroRuins

A native Kotlin world-generation plugin for Paper 1.21.11 that creates a large
liminal survival world inspired by Frutiger Aero, abandoned cities, underground
ruins and The Veil.

Developed by **notapossibilityofafuture**.

## Features

| System | Description |
|---|---|
| Custom World Gen | Native terrain generation with warped continents, mountain chains, foothills, rivers, lakes and custom climates. |
| Liminal Zones | Backrooms, malls, quarries, flooded subway areas and abandoned urban spaces. |
| The Veil | Three extra dimensions: Dermis, Hypodermis and Muscle, generated from the same world seed. |
| Cave Field | Large caves, tunnels, canyons, underground lakes, lava, geodes and themed cave biomes. |
| Ruins and Cities | Abandoned towns, villages, roads, towers, apartments, suburbs, domes and industrial ruins. |
| Biome Datapack | 179 custom biomes with lightly colorful pastel palettes, dreamcore fog, particles, mob spawns and cave themes. |
| Loot | Custom loot tables with equipment, enchanted books, rare items and themed supplies. |
| Portals | Tears and portal platforms connect the surface with The Veil dimensions. |
| Protection and Balance | Configurable mob rates, fauna density, chest rarity and structure spawning. |
| World Border | Optional automatic world border configured per server. |
| Automatic Datapack | Optional HTTPS download and installation before a new AeroRuins world is created. |
| Worldgen Editor | Optional Tkinter editor for configuration, JSON files, regeneration and builds. |

## Requirements

- Paper 1.21.11
- Java 21

The plugin still works without the custom datapack, but custom biome colors,
particles, mob spawns and datapack loot require it.

## Installation

1. Download the latest `AeroRuins.jar`.
2. Put it in the server `plugins` folder.
3. Start the server once to create `plugins/AeroRuins/config.yml`.
4. Configure the plugin if needed.
5. Restart the server.
6. Create a new world with `/aeroworld <name>`.

World generation changes only affect new chunks. For reliable results, create a
new world after replacing or regenerating the datapack.

## Commands

```text
/aeroworld [name] [seed|random]
/aerostudio <open|close> [seed|random]
/aerotest [seed]
/aerotp <town|city|village|tear|dome|garden|flowers|neighborhood|stronghold|...>
/aeroveil <surface|dermis|hypodermis|muscle>
```

`/aeroworld` creates or loads an AeroRuins world and, when enabled, its three
The Veil dimensions.

Seeds can be a signed 64-bit number, `random`/`auto`, or a text token. Text
tokens are converted deterministically to a 64-bit seed and the resolved seed
is shown in chat and saved in `plugins/AeroRuins/worlds.yml`.
`/aerostudio open [seed]` creates a temporary preview world for testing a
generator; `/aerostudio close` unloads and removes it. Studio worlds are not
registered as production worlds.
`/aerotest [seed]` runs an operator-only runtime diagnostic across Surface,
Dermis, Hypodermis and Muscle. It samples nine chunks in forward and reverse
order in isolated temporary worlds, compares seeded block/biome fingerprints,
checks bedrock and floor samples, then removes only its marked temporary worlds.
The HTML report is saved under `plugins/AeroRuins/reports/`; obtain it through
the server host's file manager or file-transfer access. The command defaults to
a random seed; provide a number to reproduce a report. A run measures 72 chunks
across the four layers and may take several minutes; generation is spread over
server ticks to avoid one long synchronous command.

Use a unique base name such as `aeroworld` or `dream_world`. Names reserved for
Veil layers (`dermis`, `hypodermis`, `muscle`, and names ending in
`_dermis`, `_hypodermis` or `_muscle`) are rejected so the generated dimension
folders cannot become ambiguous, such as `hypodermis_hypodermis`.

## Automatic Datapack Download

Minecraft datapacks cannot download files by themselves. AeroRuins can
optionally download the datapack through the plugin before creating a world.

Set these values in `plugins/AeroRuins/config.yml`:

```yaml
datapack-auto-download: true
datapack-url: "https://github.com/notapossibilityofafuture/AeroRuins/releases/download/v2.3.4/AeroRuins-datapack-v2.3.4.zip"
datapack-file-name: aeroruins-datapack.zip
datapack-timeout-seconds: 30
datapack-max-size-mb: 64
```

The URL must use HTTPS and point directly to a ZIP file. GitHub Release assets
are recommended. The plugin validates `pack.mcmeta`, limits the download size,
keeps a local cache and installs the ZIP into the world's `datapacks` folder
before world creation.

## Configuration

Important settings include:

```yaml
caves: true
chests: true
chest-rarity: 1.0
mobs: true
liminal-chance: 12
world-size: 20000
dome-spacing: 7000
village-chance: 1
town-chance: 1
road-spacing: 3200
vanilla-structures: true
vanilla-mix-chance: 50
mob-spawn-rate: 0.25
structure-mob-rate: 0.4
fauna-density: 1.0
veil-dimensions: true
```

`vanilla-structures` delegates structure placement to Minecraft, including
desert pyramids, pillager outposts, igloos, jungle temples, strongholds,
monuments, ancient cities and trial chambers. Their vanilla templates,
placement rules, loot and spacing are preserved; AeroRuins no longer places
hand-built substitutes for those structures.

Villages use the official 1.21.11 NBT house pieces bundled in
`src/main/resources/vanilla`, selecting the matching plains, desert, savanna,
taiga, snowy, cherry or swamp palette for each climate while retaining the
plugin's deterministic roads, farms, villagers and village variants.

See `src/main/resources/config.yml` for every available option.

The default world profile uses a 50/50 mix: half of the exterior regions keep
vanilla biome identities and half of cave regions use a restrained
stone/deepslate palette. Native structure placement is enabled independently;
Minecraft applies its normal spacing and biome rules. The remaining regions use
AeroRuins terrain, themed caves and custom structures. `vanilla-mix-chance`
controls the biome and cave palette mix, not vanilla height generation or
structure placement.

The same value also controls the cave palette mix, so changing it to `0` keeps
all cave styles custom and changing it to `100` uses the restrained vanilla
stone/tuff profile everywhere caves are carved.

Surface vegetation is generated per climate with denser grass, flowers, ferns,
shrubs and trees. Terrain intentionally avoids the former extreme mountain
peaks so settlements and vanilla-style structures can sit naturally on the
landscape.

The first level of The Veil (Dermis) contains deterministic adventure dungeons:
a central hub, side chambers, a lava bridge room, branching corridors, loot,
lights and hostile spawners. The second level (Hypodermis) has a separate,
seeded dungeon network with connected wings, a key chamber, an optional archive
and a final arena; its orientation and room spacing vary between sites. The same
seed always recreates the same layouts.

Surface terrain combines warped continental shapes, ridged mountain chains,
foothills, river valleys and lake basins. The warping is sampled from world
coordinates (not chunk coordinates), keeping terrain and waterways continuous
across chunk borders.

## Worldgen Editor

The project includes a dependency-free Python editor based on Tkinter:

```powershell
python tools\worldgen_editor.py
```

The editor can:

- edit every `config.yml` world-generation setting;
- edit and validate datapack JSON files;
- create automatic backups;
- regenerate the biome datapack;
- regenerate loot tables;
- build the plugin.

The generator scripts can also be executed directly:

```powershell
python tools\gen_world.py <datapack-folder> <Climate.kt-output>
python tools\gen_loot.py <datapack-folder>
python tools\package_datapack.py <datapack-folder> aeroruins-datapack.zip
```

Sube `aeroruins-datapack.zip` como asset de una GitHub Release. La URL configurada
descarga automáticamente el asset de la última Release; debe existir una Release
antes de crear mundos con la descarga automática activada.

## Build From Source

Requirements: Java 21 and the included Gradle wrapper.

```powershell
.\gradlew.bat build
```

The compiled plugin is created at:

```text
build\libs\AeroRuins-2.3.4.jar
```

## Automated Tests

Run the complete local verification, including unit tests and checks against the
packaged plugin JAR, with:

```powershell
.\gradlew.bat clean build
```

For a quick unit-test-only run:

```powershell
.\gradlew.bat test
```

Test results are written to `build\reports\tests\test\index.html`. The test suite
covers deterministic coordinate and terrain sampling, region and dome behavior,
and Hypodermis dungeon layout and connectivity. The build also verifies that the
plugin JAR contains its descriptor, configuration and bundled structure files.
These checks do not replace Paper-server or in-game testing. See
[`TESTING.md`](TESTING.md) for the repeatable server, visual and performance
checklists and the test report template.

## Architecture

The plugin is organized into focused Kotlin systems:

```text
AeroRuins
├── World Generator
├── Biome Provider
├── Cave Field
├── Climate and Terrain
├── Cities and Roads
├── Ruins and Structures
├── The Veil Dimensions
├── Portals
├── Loot
└── Configuration
```

The custom biome and loot datapack is generated from the Python tools so that
the Kotlin biome registry, biome JSON and loot tables stay synchronized.

## Support and Contact

For support, licensing, custom branding or development requests:

- Discord: `notapossibilityofafuture`
- Email: `napoaf@icloud.com`

## License

Copyright belongs to the developer. Contact the developer before redistributing,
modifying or licensing this plugin.
