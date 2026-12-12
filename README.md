# AeroRuins

**A procedural world-generation plugin for Paper 1.21.11.**

AeroRuins creates large liminal survival worlds inspired by Frutiger Aero, abandoned cities, underground ruins, surreal environments and The Veil.

Built with Kotlin and Java 21, AeroRuins combines custom terrain generation, climate systems, biomes, structures, underground environments and additional dimensions into a single procedural world-generation experience.

Developed by **notapossibilityofafuture**.

---

## Vision — AeroRuins 2.0

AeroRuins is evolving from a procedural terrain generator into a connected world-generation system.

The goal is not simply to generate interesting landscapes, but to create worlds that feel like actual places: environments with geography, ecosystems, settlements, infrastructure and implied history.

Every system should have a reason to exist and a relationship with its surroundings.

- Rivers should follow the geography.
- Forests should belong to their climates.
- Cities should adapt to the terrain.
- Ruins should feel like remnants of an older world.
- Underground environments should connect naturally with the surface and their surrounding regions.

AeroRuins 2.0 focuses on making these systems work together rather than treating them as independent generation features.

This vision is still under development. Some systems already have substantial implementations, while others are being expanded or have not yet been implemented.

## Features

| System | Description |
|---|---|
| Custom World Generation | Warped continents, mountain chains, foothills, river valleys, lakes and custom climates. |
| Biome Ecosystems | 179 custom datapack biomes, climate-based vegetation, cave environments and regional identities. |
| Hydrology | Regional drainage planning, depression filling, flow routing and river channel generation. |
| Liminal Zones | Backrooms, malls, quarries, flooded subway areas and abandoned urban environments. |
| The Veil | Three additional dimensions: Dermis, Hypodermis and Muscle. |
| Cave Field | Large caves, tunnels, canyons, underground lakes, lava, geodes and themed cave biomes. |
| Ruins and Cities | Abandoned towns, villages, roads, towers, apartments, suburbs, domes and industrial ruins. |
| Structure Framework | Custom structures, schematics, interiors, decay and procedural placement. |
| Exploration | Custom loot, underground structures, geodes and deterministic dungeon networks. |
| Portals | Tears and portal platforms connect the surface with The Veil. |
| World Configuration | Configurable mob rates, fauna density, chest rarity, structure spawning and world borders. |
| Automatic Datapack | Optional HTTPS download and installation before world creation. |
| Worldgen Editor | Python/Tkinter editor for configuration, datapack JSON, regeneration and builds. |

## Requirements

- Paper 1.21.11
- Java 21

The plugin works without the custom datapack. However, custom biome colors, particles, mob spawns and datapack loot require it.

## Installation

1. Download the latest `AeroRuins.jar` from GitHub Releases.
2. Place it inside the server's `plugins` folder.
3. Start the server once to generate `plugins/AeroRuins/config.yml`.
4. Configure the plugin if needed.
5. Restart the server.
6. Create a new world using `/aeroworld <name>`.

World-generation changes only affect newly generated chunks. For reliable results after replacing or regenerating the datapack, create a new world.

## Commands

```text
/aeroworld [name] [seed|random]
/aerotest [seed]
/aerotp <ocean|town|city|village|tear|dome|garden|flowers|neighborhood|stronghold|...>
/aeroveil <surface|dermis|hypodermis|muscle>
```

### World Creation

`/aeroworld` creates or loads only the AeroRuins surface.

The Veil dimensions are created the first time they are accessed through `/aeroveil` or a portal.

`/aerotp ocean` searches for the nearest ocean without generating chunks during the search, then loads the destination asynchronously.

### Seeds

Seeds can be:

- A signed 64-bit number.
- `random` or `auto`.
- A text token.

Text tokens are converted deterministically into a 64-bit seed. The resolved seed is displayed in chat and saved in `plugins/AeroRuins/worlds.yml`.

Use a unique base world name, such as `aeroworld` or `dream_world`.

Names reserved for Veil layers (`dermis`, `hypodermis`, `muscle`, and names ending in `_dermis`, `_hypodermis` or `_muscle`) are rejected to prevent ambiguous dimension folders.

### Generation Diagnostics

`/aerotest [seed]` runs an operator-only runtime diagnostic across:

- Surface
- Dermis
- Hypodermis
- Muscle

The diagnostic samples nine chunks in forward and reverse order in isolated temporary worlds, then compares fingerprints after each complete pass.

Fingerprints include sampled blocks, surface heights and biomes. Mismatch reports identify the first differing column.

It also checks bedrock and floor samples, then removes only its marked temporary worlds.

The command uses a random seed by default. Provide a numeric seed to reproduce a report.

A complete run measures 72 chunks across the four layers and may take several minutes. Generation is distributed across server ticks to avoid one long synchronous operation.

HTML reports are saved under:

```text
plugins/AeroRuins/reports/
```

Retrieve them through the server host's file manager or file-transfer access.

## Generation Systems

### Terrain Generation

AeroRuins uses custom terrain generation built around warped continental shapes and regional geological features.

Current capabilities include:

- Warped continental shapes.
- Ridged mountain chains.
- Foothills and mountain transitions.
- Ocean basins and coastlines.
- River valleys and lake depressions.
- Domain warping and terrain smoothing.
- Base geological stratification.

The terrain system is being expanded with additional landforms, including plateaus, terraces, cliffs, overhangs and more advanced geological shaping.

### Hydrology

Water generation uses deterministic regional drainage plans instead of relying entirely on isolated random placement.

The current `DrainagePlanner` implements:

- Regional height sampling.
- Depression filling and spill surfaces.
- D8 downhill flow routing.
- Flow accumulation.
- River channel generation.
- Ocean and coast classification.
- Overlapping regional halos.
- A bounded regional cache.

Plans use a 32-block sampling grid.

Future development includes stream ordering, waterfalls, plunge pools, connected lake basins, deltas, estuaries and more detailed riverbed materials.

### Biome Ecosystems

AeroRuins includes a custom climate and biome system.

The datapack contains 179 custom biome definitions, while the Kotlin climate system defines 53 climate types.

Current environments include GRID, GLOOM, GARDEN, FLOWERS, HOOD, OPAL_MIST and additional regional and cave environments.

Biomes influence:

- Vegetation and trees.
- Flora and fauna.
- Marine life.
- Cave environments.
- Fog and particles.
- Mob spawning.
- Environmental identity.

Future development focuses on geographical climate distribution, using elevation, slope, water proximity, humidity and regional temperature to improve ecosystem consistency.

### Regions and Liminal Environments

AeroRuins generates environments beyond traditional Minecraft biomes.

Current regional identities include natural landscapes, urban neighborhoods, settlements and liminal environments such as:

- AERO.
- Backrooms.
- Malls.
- Quarries.
- Flooded underground spaces.

Structures include towers, apartments, suburbs, domes, cathedrals, ruins, roads and other abandoned infrastructure.

Future development aims to connect these environments through larger regional road networks, bridges, tunnels and a coherent world-history system.

### Structure Framework

Structures are generated using custom placement logic, terrain sampling, schematics and procedural layouts.

Current systems include:

- Structure placement and site selection.
- Schematic NBT support.
- Interior generation.
- Structure decay.
- Custom cities, villages and underground structures.

Vanilla structures can also use Minecraft's native placement system, preserving their original templates, loot and placement rules.

AeroRuins 2.0 aims to introduce a centralized structure registry, generalized rotations, global spacing validation, terrain compatibility and connected points of interest.

### Exploration

Exploration combines surface locations, underground environments, structures, dungeons and loot.

Current features include:

- Custom loot tables.
- Underground cave environments.
- Geodes and mineral deposits.
- Structure-specific loot.
- Dermis and Hypodermis dungeon networks.

Future development includes archaeology, hidden chambers, rare anomalies, connected points of interest and more meaningful exploration progression.

## The Veil

The Veil consists of three additional dimensions generated using the same world seed as the surface.

Each layer has its own environment, generation identity and exploration possibilities.

### Dermis

The first layer of The Veil.

Dermis features underground environments, cave systems, strange structures and a deterministic adventure dungeon.

The current dungeon includes:

- A central hub.
- Side chambers.
- Branching corridors.
- A lava bridge room.
- Loot.
- Lights and hostile spawners.

Further modular improvements and rotation support are planned.

### Hypodermis

The second layer.

Hypodermis contains a separate dungeon network with connected wings and modular exploration areas.

Current dungeon features include:

- Connected wings.
- A key chamber.
- An optional archive.
- A final arena.
- Variable orientation and room spacing.

Dungeon layouts are deterministic and recreated from the same seed.

### Muscle

The third layer.

Muscle focuses on large organic and urban environments divided into five districts.

Its generation foundation exists, but dungeon networks, additional structures and complete integration with the other Veil layers remain under development.

## Environmental Systems

AeroRuins 2.0 aims to extend environmental behavior beyond the initial generation of chunks.

Planned systems include:

- Regional weather.
- Seasonal visual profiles.
- Ambient sounds.
- Atmospheric particles.
- Regional fog.
- Climate-dependent effects.

These systems are intended to operate independently from the main chunk-generation process.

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

See `src/main/resources/config.yml` for every available option.

### Vanilla Structure Integration

`vanilla-structures` delegates supported structure placement to Minecraft, including:

- Desert pyramids.
- Pillager outposts.
- Igloos.
- Jungle temples.
- Strongholds.
- Monuments.
- Ancient cities.
- Trial chambers.

Their vanilla templates, placement rules, loot and spacing are preserved. AeroRuins no longer places hand-built substitutes for these structures.

Villages use official 1.21.11 NBT house pieces bundled in `src/main/resources/vanilla`.

The generator selects matching plains, desert, savanna, taiga, snowy, cherry or swamp palettes according to the local climate, while retaining deterministic roads, farms, villagers and village variants.

### Vanilla Biome and Cave Mix

The default world profile uses a 50/50 mix of exterior biome identities and cave palettes.

`vanilla-mix-chance` controls this mix:

- `0`: All cave styles remain custom.
- `50`: A balanced mix of custom and restrained vanilla-style environments.
- `100`: All carved cave regions use the restrained vanilla stone/tuff profile.

The setting also controls the exterior biome mix. It does not control vanilla terrain height generation or native structure placement.

Custom climate and realm fields are sampled at wider scales so neighboring biomes form larger, clearer subregions.

Surface vegetation is generated per climate with grass, flowers, ferns, shrubs and trees.

Terrain intentionally avoids the former extreme mountain peaks so settlements and vanilla-style structures can sit more naturally on the landscape.

### Shared Terrain Sampling

Terrain and biome selection share a deterministic column sample containing:

- Natural height.
- Surface water.
- Coast classification.
- River classification.
- Lake classification.
- Ocean classification.
- Mountain classification.
- Final generated height when requested.

This shared sample provides a foundation for connecting terrain, hydrology, biome selection and future structure placement.

## Automatic Datapack Download

Minecraft datapacks cannot download external files by themselves.

AeroRuins can optionally download the datapack through the plugin before creating a world.

Set these values in `plugins/AeroRuins/config.yml`:

```yaml
datapack-auto-download: true
datapack-url: "https://github.com/notapossibilityofafuture/AeroRuins/releases/download/v2.3.4/AeroRuins-datapack-v2.3.4.zip"
datapack-file-name: aeroruins-datapack.zip
datapack-timeout-seconds: 30
datapack-max-size-mb: 64
```

The URL must use HTTPS and point directly to a ZIP file. GitHub Release assets are recommended.

The plugin validates `pack.mcmeta`, limits the download size, maintains a local cache and installs the ZIP into the world's `datapacks` folder before world creation.

A GitHub Release containing the datapack asset must exist before automatic downloading can work.

## Worldgen Editor

The project includes a dependency-free Python editor based on Tkinter.

Run it with:

```powershell
python tools\worldgen_editor.py
```

The editor currently supports:

- Editing world-generation configuration.
- Editing and validating datapack JSON files.
- Creating automatic backups.
- Regenerating the biome datapack.
- Regenerating loot tables.
- Building the plugin.

The broader AeroStudio vision includes terrain previews, biome and region visualization, structure inspection, configuration profiles and seed comparisons. These advanced capabilities are not yet fully implemented.

### Generator Scripts

The generator scripts can also be executed directly:

```powershell
python tools\gen_world.py <datapack-folder> <Climate.kt-output>
python tools\gen_loot.py <datapack-folder>
python tools\package_datapack.py <datapack-folder> aeroruins-datapack.zip
```

Upload `aeroruins-datapack.zip` as an asset in a GitHub Release.

## Build From Source

Requirements: Java 21 and the included Gradle wrapper.

Build the plugin:

```powershell
.\gradlew.bat build
```

The compiled plugin is generated under:

```text
build\libs\
```

The exact JAR filename depends on the current project version.

## Automated Tests

Run the complete local verification, including unit tests and checks against the packaged plugin JAR:

```powershell
.\gradlew.bat clean build
```

For a quick unit-test-only run:

```powershell
.\gradlew.bat test
```

Test results are written to:

```text
build\reports\tests\test\index.html
```

The current test suite covers deterministic coordinate and terrain sampling, region and dome behavior, and Hypodermis dungeon layout and connectivity.

The build also verifies that the plugin JAR contains its descriptor, configuration and bundled structure files.

These checks do not replace Paper-server testing, fresh-world generation, visual inspection or performance measurements.

See `TESTING.md` for repeatable server, visual and performance checklists and the test report template.

### Determinism

Generation order independence is an active validation target.

The runtime diagnostic compares forward and reverse chunk generation in isolated temporary worlds. It checks sampled blocks, surface heights and biome identities.

Vegetation placement and other population systems are also part of the determinism validation process. A successful build or unit-test run alone does not guarantee that every generated chunk is identical across different generation orders.

## Architecture

The plugin is organized into focused Kotlin systems:

```text
AeroRuins
├── AeroPlugin.kt
├── worldgen/       Generador, biomas, clima, terreno, zonas y carreteras
├── caves/          Cuevas, cavernas, geodas y sumideros
├── population/     Pobladores, flora, fauna, botín y recursos
├── dimensions/     The Veil, capas y portales
├── structures/     Ciudades, aldeas, ruinas y piezas estructurales
├── config/         Configuración, listeners y datapack
└── testing/        Ejecutor e informes de diagnóstico
```

Tests are organized separately under:

```text
tests/
├── generation/
└── reporting/
```

The custom biome and loot datapack is generated from the Python tools so that the Kotlin biome registry, biome JSON and loot tables stay synchronized.

## AeroRuins 2.0 Roadmap

The next development phase focuses on improving how existing systems interact.

| Area | Development Goal |
|---|---|
| Generation Foundation | Stronger determinism, configuration management, performance and testing. |
| Terrain | More geological variety, plateaus, terraces, cliffs and improved terrain shaping. |
| Hydrology | Connected drainage networks, waterfalls, deltas and realistic water distribution. |
| Ecosystems | Geography-driven climates, smoother biome transitions and ecological profiles. |
| Regions | Connected settlements, regional infrastructure and implied world history. |
| Structures | Centralized registry, global spacing, rotations and terrain-aware placement. |
| Exploration | Archaeology, hidden locations, anomalies and connected points of interest. |
| The Veil | Modular dungeons, connected structures and improved layer integration. |
| Environment | Regional weather, atmospheric effects and ambient systems. |
| AeroStudio | Terrain previews, biome visualization, structure inspection and seed comparison. |
| Validation | Broader automated tests, fresh-world checks and performance benchmarks. |
| Release | Improved documentation, demo worlds, screenshots and release notes. |

AeroRuins 2.0 is not about generating more objects. It is about making the world generation system more coherent, deterministic and interconnected.

**The goal is to generate worlds that seem to have existed long before the player arrived.**

## Support and Contact

For support, licensing, custom branding or development requests:

- Discord: `notapossibilityofafuture`
- Email: `napoaf@icloud.com`

## License and Attribution

Copyright belongs to the developer.

Contact the developer before redistributing, modifying or licensing this plugin.

