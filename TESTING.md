# AeroRuins testing guide

This guide separates automated checks from tests that require a Paper server and
visual inspection. A successful build is not evidence that world generation
works correctly in-game.

## 1. Requirements and safety

- Java 21.
- Paper 1.21.11 for server testing.
- A separate disposable test-server directory. Do not use a production world.
- A fresh world for each generation run; already-generated chunks are not
  regenerated when the plugin changes.

Record the AeroRuins commit or source revision, Paper build, Java version, seed,
relevant `plugins/AeroRuins/config.yml` values, and whether the datapack is
enabled. Keep screenshots and logs with the test notes.

## 2. Automated checks

From the repository root, run:

```powershell
.\gradlew.bat clean build
```

This compiles the plugin, executes JUnit tests, builds the distributable JAR and
runs `verifyPluginArtifact`, which checks the JAR's plugin descriptor,
configuration and bundled structure resources. A non-zero exit code is a
failure. The HTML test report is at:

```text
build\reports\tests\test\index.html
```

For only the unit tests:

```powershell
.\gradlew.bat test
```

To run the artifact check independently:

```powershell
.\gradlew.bat verifyPluginArtifact
```

The GitHub Actions workflow runs `clean build` for pushes, pull requests and
manual dispatches. Download its `AeroRuins-test-build` artifact when a packaged
JAR is needed for server testing.

## 3. Isolated Paper smoke test

The plugin also includes `/aerotest [seed]`, restricted to operators by the
`aeroruins.test` permission. It creates eight isolated worlds (forward and
reverse chunk orders for each of the four layers), samples a 3x3 chunk area,
compares deterministic block/biome fingerprints, checks bedrock/floor sampling,
and removes only world folders carrying its run-specific ownership marker. The
HTML report is written to `plugins/AeroRuins/reports/` with a unique run code,
check results, chunk-request timings and sampled block/biome statistics. It uses
the MOON Landing System layout, with searchable/filterable checks, layer
telemetry, copyable report text and exception details when available. The run
processes at most one chunk request per server tick. Fetch the report through
the server host's file manager or file-transfer access; the plugin does not
open an HTTP port.

The automated unit suite also checks that the biome variant indices fit each
configured per-layer biome list. A mismatch here can fail asynchronous
chunk-biome generation at the server level, so run `/aerotest` only on a
disposable test server and review the crash/server log if generation fails.
Terrain regression tests also sample neighboring-block height deltas across
multiple seeds, road networks and actual dome edges, and check river-bank
heights against a recorded narrow-channel regression point. The sampled
maximum step is bounded to 12 blocks per horizontal block; this is a targeted
continuity guard, not a guarantee for every world coordinate.
Mountain tests check the continuity and bounded footprint of highland belts,
and verify that towns and their local streets stay out of alpine terrain.
Urban road generation is confined to configured settlement footprints instead
of drawing a world-wide grid through wilderness. Alpine biomes use the native
snowy-slope and jagged-peak biomes, so snowfall follows the world's weather;
inspect them during a storm in a fresh world. Goats are added to alpine
population, while the city-lot and landmark-structure rates are reduced to
avoid repetitive built-up areas.
Ground-cover density is now sampled as a deterministic, smoothly fading
probability at each candidate position rather than selecting flower-field
density once at the chunk center. Unit tests check its bounds, repeatability,
and neighboring-position change across several seeds.
Surface hydrology no longer floods every terrain column below a global sea
level. Land elevation is kept above that baseline, while selected river
channels and lake basins have independent deterministic water surfaces; a
sampled regression test bounds their coverage and checks that dry terrain is
not classified as water. Existing chunks retain their old terrain, so assess
this change in a newly generated world or unexplored chunks.
Natural cave sinkholes are selected per 48-block cell, reduced from 12% of
cells to 2%, and shaped as a broad surface funnel narrowing to a 1.5-block
shaft with a deterministic 18-30 block depth cap. Their selection rate,
funnel and depth are covered by a generation regression test.

On a successful run, the forward-order world for each layer is retained for
manual inspection; reverse-order worlds are still removed. The chat and HTML
report list the available commands:

```text
/aerotest tp surface
/aerotest tp dermis
/aerotest tp hypodermis
/aerotest tp muscle
```

Each command teleports the player near the sampled chunks around block
coordinates `0,0` in that run's isolated world. These worlds are saved across
server restarts. When finished, leave any retained review world and run
`/aerotest cleanup`; if a world is still occupied, the command preserves it and
the manifest so cleanup can be retried after everyone leaves. A new test is
blocked while review worlds remain registered, preventing accidental overlap
with previous inspections.

1. Copy `build\libs\AeroRuins-2.3.2.jar` into the `plugins` directory of the
   disposable Paper 1.21.11 server.
2. For an offline generation test, set `datapack-auto-download: false` in
   `plugins/AeroRuins/config.yml`. Test automatic download separately with a
   reachable, valid datapack URL; do not make the baseline test depend on a
   network request.
3. Start the server and confirm AeroRuins loads, the expected commands are
   registered, and the log contains no plugin errors or generation exceptions.
4. As an operator, run `/aerostudio open 77123`. Confirm a preview world opens,
   chunks generate, and the server remains responsive. Use
   `/aerostudio close` to remove the preview before repeating the run.
5. Test `/aeroveil surface`, `/aeroveil dermis`, `/aeroveil hypodermis` and
   `/aeroveil muscle`; confirm each target world loads and generates its
   respective layer. Also verify portal travel if portals are enabled.
6. Run `/aerotest 77123`, wait for the completion message and retrieve the
   generated HTML file. Repeat with the same seed; the per-layer
   forward/reverse fingerprints should match. Inspect the report for failed
   checks before treating the run as successful. Use the listed `/aerotest tp
   <layer>` commands for visual review, then leave the review worlds and run
   `/aerotest cleanup`.

If a command or world fails, retain the complete server log and note the exact
command, seed and configuration. Do not label this smoke test as a complete
integration test unless all applicable checks below were exercised.

## 4. Repeatable world-generation checks

Use the same numeric seed and the same config for each comparison. Create a
fresh preview/world each run.

- **Seed set:** reuse `77123`, `-128734`, `0` and `449021` as a small regression
  set. Include both positive and negative world coordinates in each run.
- **Repeatability:** generate the same sample areas in two fresh runs with the
  same seed. Compare screenshots and block/biome observations. Then use a
  different seed and confirm that the world changes.
- **Chunk boundaries:** inspect terrain and water at both positive and negative
  chunk coordinates. Useful boundary samples include `(-16, 0)`, `(-1, -1)`,
  `(15, 31)`, `(16, 31)`, `(223, 112)` and `(224, 113)`; use creative mode and
  fly above the terrain while moving across each boundary. Look for height,
  river, lake, biome or structure discontinuities at chunk edges.
- **Regions and transitions:** walk across natural and liminal regions. Check
  that their identities remain spatially coherent and their borders do not
  create abrupt terrain or decoration changes.
- **Structures:** inspect spacing, terrain fit, overlap, entrances and
  accessibility. Revisit the same seed after generating chunks in a different
  travel order to look for order-dependent placement.
- **Caves and The Veil:** inspect openings, underground transitions and
  representative areas in Dermis, Hypodermis and Muscle. For dungeons, record
  whether rooms and corridors connect, the entrance is accessible, and loot or
  spawners appear in the intended rooms.
- **Datapack:** separately test with the custom datapack enabled and disabled.
  Record custom biome, visual-effect and loot behavior, plus any server warnings.
- **Compatibility:** verify world creation, preview cleanup, commands, portals
  and existing configuration on the target Paper build.

Screenshots are evidence for visual checks; they do not prove determinism by
themselves. Record the seed, coordinates and generation order for every
comparison.

## 5. Performance check

Do not claim generation performance based on a successful startup or a single
walk through a world. Use a fresh world and a repeatable workload, for example
generating the same fixed-size area with the same seed, Paper build, Java
runtime, plugin set and config. Run the workload more than once, excluding
first-run setup from the measured runs. Record elapsed time, generated chunk
count, server tick impact, memory use and the profiling tool/output. Compare
before and after builds under the same conditions. No performance threshold is
currently defined by this project, so report measurements rather than
pass/fail claims.

## 6. Test report template

```text
Revision:
Paper build:
Java:
Seed:
Config changes:
Datapack: enabled / disabled
Test type: automated / server smoke / visual / performance

Checks performed:
PASS:
FAIL:
NOT RUN:

Coordinates and generation order:
Log or report path:
Screenshots:
Performance workload and measurements (if applicable):
```

## Verification boundaries

- **Build and unit tests:** automated locally and in GitHub Actions.
- **Packaged resources:** checked in the generated JAR by `verifyPluginArtifact`.
- **Paper integration, in-game visuals and performance:** require a real
  disposable Paper server and must be recorded separately; they are not claimed
  by the automated build.
