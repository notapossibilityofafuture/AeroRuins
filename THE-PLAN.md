# AeroRuins 2.0 — Development Roadmap

## Project Direction

AeroRuins 2.0 is an evolution of the existing AeroRuins world-generation framework.

The project already contains substantial implementations for terrain generation, hydrology, climate distribution, biome systems, structures, caves, exploration and additional dimensions.

The objective is not to replace these systems or rebuild them independently.

The objective is to improve their integration, expand their capabilities and establish a coherent relationship between all generated environments.

AeroRuins should generate worlds where geography influences ecosystems, water shapes the landscape, settlements adapt to their surroundings, structures have regional identities and underground environments feel connected to the surface.

**The goal is to generate worlds that feel like they existed long before the player arrived.**

---

# 1. Current Development Status

This section describes the existing foundation. These systems must be inspected before any new implementation is proposed.

| System | Current Status |
|---|---|
| Generation Foundation | Seed handling, coordinate hashing, deterministic sampling and generation diagnostics exist. Configuration and global state still need improvement. |
| Terrain | Warped terrain, mountains, foothills, ocean basins, lake depressions and geological stratification exist. More geological formations are needed. |
| Hydrology | `DrainagePlanner`, priority-flood depression filling, D8 routing and flow accumulation exist. Advanced river and lake integration remains incomplete. |
| Biomes | 53 Kotlin climate types and 179 custom datapack biome definitions exist. Geographic climate integration needs improvement. |
| Regions | Natural regions, urban environments, liminal zones, roads and settlements exist. Larger regional relationships remain incomplete. |
| Structures | Placement, NBT schematics, interiors, decay and multiple custom structures exist. A unified registry and global validation are still needed. |
| Exploration | Loot, cave environments, geodes and underground locations exist. Deeper exploration systems remain incomplete. |
| Caves | Approximately 95 cave styles and multiple underground features exist. Mineral configuration and environmental integration need review. |
| The Veil | Dermis, Hypodermis and Muscle have generation foundations. Their systems and exploration features are not equally complete. |
| Environmental Systems | Continuous regional weather, seasonal behavior and ambient environmental systems are not implemented. |
| AeroStudio | A Python/Tkinter editor and generation scripts exist. Advanced visualization and inspection features are still missing. |
| Testing | JUnit tests, determinism diagnostics and packaged-JAR checks exist. Coverage and runtime validation need expansion. |

---

# 2. Development Priorities

## Phase 1 — Stabilization and Determinism

**Priority: Critical**

Improve the existing generation foundation without replacing its architecture.

### Existing implementation

- Seed parsing and resolution.
- Coordinate hashing.
- Deterministic terrain sampling.
- Chunk-order comparison tests.
- Centralized configuration definitions.
- Datapack installation and caching.
- `/aerotest` runtime diagnostics.

### Remaining work

- [ ] Investigate mutable global state in `Settings`.
- [ ] Improve world-specific configuration handling.
- [ ] Implement or improve configuration reload behavior.
- [ ] Resolve inconsistencies between configured and actual values.
- [ ] Fix datapack cache invalidation when the URL changes.
- [ ] Improve persistence of registered studio worlds where applicable.
- [ ] Expand determinism tests to remote and negative coordinates.
- [ ] Investigate remaining surface generation mismatches.
- [ ] Review synchronous operations that could affect server performance.

### Current validation issue

The latest surface generation diagnostic reported only 2 of 9 chunks matching between forward and reverse generation orders.

The first reported mismatch involved `oxeye_daisy` versus air.

This must be investigated before treating surface generation as fully order-independent.

### Expected result

A reliable generation foundation where the same seed, settings and coordinates produce consistent results regardless of chunk generation order.

---

## Phase 2 — Terrain and Hydrology Integration

**Priority: High**

Improve the relationship between the existing terrain generator and drainage system.

### Existing implementation

- Warped continental terrain.
- Ridged mountain chains.
- Foothills.
- Ocean basins.
- Lake depressions.
- River valleys.
- `DrainagePlanner`.
- Priority-flood depression filling.
- D8 downhill flow routing.
- Flow accumulation.
- River channel generation.
- Regional sampling grids and overlapping halos.

### Remaining work

- [ ] Improve the relationship between river networks and generated terrain.
- [ ] Introduce stream ordering and more meaningful river sources.
- [ ] Connect lakes to actual drainage basins.
- [ ] Improve river and lake bed materials.
- [ ] Add waterfalls and plunge pools.
- [ ] Introduce deltas and estuaries.
- [ ] Improve coastal and river transitions.
- [ ] Add plateaus and terraces.
- [ ] Improve cliffs and geological transitions.
- [ ] Investigate more advanced erosion and terrain shaping.
- [ ] Ensure neighboring drainage regions remain consistent.

### Expected result

A geographical system where terrain determines how water flows, collects and interacts with the surrounding landscape.

---

## Phase 3 — Climate and Ecosystem Integration

**Priority: High**

Connect the existing climate and biome systems to actual geographical conditions.

### Existing implementation

- 53 Kotlin climate types.
- 179 custom datapack biome definitions.
- Macroregions and realm identities.
- Custom flora and vegetation.
- Trees and shrubs.
- Fauna and marine life.
- Cave biome environments.
- Climate-based biome selection.

### Remaining work

- [ ] Connect climate distribution to terrain elevation.
- [ ] Account for slope and water proximity.
- [ ] Improve humidity and temperature distribution.
- [ ] Introduce elevation-based ecological bands.
- [ ] Improve biome transition smoothing.
- [ ] Investigate geographical rain-shadow effects.
- [ ] Review incomplete biome profiles.
- [ ] Review cave mineral configuration, including the styles not yet covered by the existing mineral definitions.
- [ ] Improve the relationship between vegetation, climate and terrain.
- [ ] Keep Kotlin climate definitions and datapack biome definitions synchronized.

### Expected result

A connected ecosystem where biome identity, vegetation and environmental conditions reflect the geography around them.

---

## Phase 4 — Regional Generation and World History

**Priority: High**

Improve the existing regional systems so that settlements, infrastructure and liminal environments form coherent areas.

### Existing implementation

- Natural regions.
- Cities and suburbs.
- Neighborhoods and villages.
- Roads.
- Domes.
- Cathedrals and apartments.
- Towers and ruins.
- Backrooms, malls and quarries.
- Other liminal environments.

### Remaining work

- [ ] Improve regional identity and boundaries.
- [ ] Connect settlements through regional road networks.
- [ ] Add bridges and tunnels where appropriate.
- [ ] Improve industrial and abandoned environment integration.
- [ ] Connect structures to surrounding regional systems.
- [ ] Introduce a lightweight world-history model.
- [ ] Use regional identity to influence structure placement and decay.
- [ ] Improve transitions between natural, urban and liminal environments.

### Expected result

Regions that feel like parts of a larger world rather than independent structure-generation locations.

---

## Phase 5 — Structure Framework

**Priority: High**

Improve the existing structure architecture and make placement rules more consistent.

### Existing implementation

- `Place.kt`.
- `Sites.kt`.
- Flat terrain placement.
- NBT schematic support.
- Interior generation.
- Structure decay.
- Custom cities, villages and ruins.
- Existing structure dispatch and population logic.

### Remaining work

- [ ] Introduce a centralized structure registry.
- [ ] Replace hardcoded dispatch where appropriate.
- [ ] Review existing but unused structure definitions.
- [ ] Implement generalized rotation support.
- [ ] Add global structure spacing validation.
- [ ] Prevent overlaps across chunk boundaries.
- [ ] Introduce biome and climate compatibility rules.
- [ ] Improve terrain adaptation.
- [ ] Connect structures through roads and points of interest.

### Expected result

A reusable structure framework where existing and future structures share consistent placement, compatibility and validation rules.

---

## Phase 6 — Exploration and Cave Systems

**Priority: Medium**

Expand existing underground and exploration systems without duplicating the cave generation foundation.

### Existing implementation

- Approximately 95 cave styles.
- Cave fields and underground environments.
- Canyons and tunnels.
- Underground lakes and lava.
- Geodes and mineral deposits.
- Custom loot tables.
- Structure-specific exploration.
- Existing dungeon networks.

### Remaining work

- [ ] Review mineral definitions across all cave styles.
- [ ] Improve cave biome and geological integration.
- [ ] Add hidden chambers and rare discoveries.
- [ ] Introduce archaeology and environmental storytelling.
- [ ] Expand underground anomalies.
- [ ] Improve the connection between cave locations and surface points of interest.
- [ ] Expand loot relationships with location and structure identity.
- [ ] Introduce a connected points-of-interest system.
- [ ] Improve exploration variety without requiring linear progression.

### Expected result

An underground world that feels like a continuation of the surface rather than a separate collection of cave generators.

---

## Phase 7 — The Veil Integration

**Priority: High**

Complete and connect the existing three Veil layers.

### Dermis

Existing:
- Cave environments.
- Deterministic dungeon layout.
- Central hub.
- Side chambers.
- Branching corridors.
- Lava bridge room.
- Loot and hostile spawners.

Remaining:
- [ ] Improve dungeon rotation support.
- [ ] Expand modular room generation.
- [ ] Improve corridor and room connectivity.

### Hypodermis

Existing:
- Modular dungeon generation.
- Connected wings.
- Key chamber.
- Optional archive.
- Final arena.
- Variable orientation and room spacing.

Remaining:
- [ ] Improve dungeon variety.
- [ ] Expand layout validation.
- [ ] Improve integration with surrounding layer generation.

### Muscle

Existing:
- Generation foundation.
- Five organic and urban districts.

Remaining:
- [ ] Introduce dedicated dungeon and structure generation.
- [ ] Improve district connectivity.
- [ ] Expand exploration opportunities.
- [ ] Improve integration with the other Veil layers.

### Shared work

- [ ] Review `VeilBiomeProvider` integration with `VeilGenerator`.
- [ ] Improve portal and access-tunnel connectivity.
- [ ] Ensure consistent seed behavior across layers.
- [ ] Validate all three dimensions independently and together.

### Expected result

Three distinct dimensions with complete generation identities, connected exploration systems and consistent behavior.

---

## Phase 8 — Environmental Systems

**Priority: Medium**

Introduce environmental behavior beyond static chunk generation.

### Planned work

- [ ] Regional weather.
- [ ] Climate-dependent visual profiles.
- [ ] Seasonal environmental profiles.
- [ ] Ambient sounds.
- [ ] Atmospheric particles.
- [ ] Regional fog.
- [ ] Environmental effects.

### Expected result

Environments that communicate their climate, location and identity through more than terrain and biome selection.

---

## Phase 9 — AeroStudio

**Priority: Medium**

Expand the existing Python/Tkinter editor.

### Existing implementation

- Configuration editor.
- Datapack JSON editing.
- Automatic backups.
- Biome generation.
- Loot generation.
- Datapack packaging.
- Plugin build integration.

### Remaining work

- [ ] Terrain previews.
- [ ] Biome and climate visualization.
- [ ] Regional boundary visualization.
- [ ] Structure inspection.
- [ ] Configuration profiles.
- [ ] Seed comparison.
- [ ] Semantic validation.
- [ ] Better error reporting.

### Expected result

A development environment that allows AeroRuins worlds and generation settings to be inspected without depending entirely on Minecraft server launches.

---

## Phase 10 — Testing, Performance and Release

**Priority: Critical**

Expand the existing verification process.

### Existing implementation

- JUnit 5 tests.
- Deterministic coordinate and terrain tests.
- Region and dome tests.
- Hypodermis dungeon layout and connectivity tests.
- Packaged-JAR verification.
- `/aerotest` runtime diagnostics.
- HTML diagnostic reports.

### Remaining work

- [ ] Add tests for `AeroGenerator`.
- [ ] Add tests for `VeilGenerator`.
- [ ] Add tests for `AeroBiomeProvider`.
- [ ] Add tests for `AeroPopulator`.
- [ ] Add tests for `Settings.load`.
- [ ] Add tests for `DatapackInstaller`.
- [ ] Expand `/aerotest` coordinate coverage.
- [ ] Validate structure spacing and overlap.
- [ ] Validate portal connectivity.
- [ ] Measure generation performance and memory usage.
- [ ] Perform fresh-world testing on Paper 1.21.11.
- [ ] Inspect generated worlds visually.
- [ ] Synchronize plugin and documentation versions.
- [ ] Document known limitations and release changes.

### Expected result

A generation framework that can be validated, reproduced and released with clearly documented limitations.

---

# 3. Contributor Guidelines

AeroRuins already has an established architecture and a substantial amount of original development work.

Contributions should extend the existing project rather than independently recreate its systems.

1. Inspect existing code before proposing new implementations.
2. Identify whether a feature already exists, is incomplete or is genuinely missing.
3. Preserve working behavior unless a technical reason justifies changing it.
4. Avoid unnecessary architecture rewrites.
5. Keep generation deterministic.
6. Avoid unnecessary mutable global state.
7. Respect existing Kotlin and Paper conventions.
8. Add tests for meaningful changes.
9. Do not claim tests passed unless they were actually executed.
10. Document changes and remaining limitations.
11. Keep commits focused and reviewable.
12. Maintain accurate authorship and contribution attribution.

## Required Development Workflow

Every task should follow this process:

1. Inspect the relevant implementation and its dependencies.
2. Explain what already exists.
3. Identify the actual missing functionality.
4. Propose a focused implementation plan.
5. Identify affected files and possible regressions.
6. Implement the approved changes.
7. Add or update tests.
8. Run available Gradle verification.
9. Report modified files, test results and unresolved issues.
10. Submit changes for review before merging into the main branch.

Claude must inspect the actual repository before proposing modifications. The roadmap is a development direction, not proof that a feature is missing or already complete.

---

# 4. Final Direction

AeroRuins 2.0 is primarily an integration project.

The existing terrain, hydrology, climate, biome, structure, cave and dimension systems provide the foundation.

The next stage is to make them understand and influence one another.

The project should evolve from generating individual features into generating complete environments with geographical consistency, environmental identity and implied history.

**AeroRuins should not simply generate a world. It should generate a place.**