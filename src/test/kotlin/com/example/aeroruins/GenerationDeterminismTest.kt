package com.example.aeroruins

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GenerationDeterminismTest {
    @Test
    fun surfaceOrderFingerprintIsStableAcrossSeedsAndChunkOrders() {
        val seeds = listOf(-77123L, 0L, 77123L, 449021L, Long.MAX_VALUE)
        val chunks = (-1..1).flatMap { cx -> (-1..1).map { cz -> cx to cz } }

        for (seed in seeds) {
            val forward = chunks.associateWith { (cx, cz) ->
                surfaceFingerprint(seed, cx * 16 + 8, cz * 16 + 8)
            }
            chunks.asReversed().forEach { (cx, cz) ->
                val x = cx * 16 + 8
                val z = cz * 16 + 8
                assertEquals(forward.getValue(cx to cz), surfaceFingerprint(seed, x, z),
                    "Surface state changed with query order at seed=$seed chunk=($cx,$cz)")
            }
        }
    }

    @Test
    fun generationCodeHasNoGlobalRandomOrWallClockSources() {
        val files = listOf(
            "AeroPopulator.kt",
            "AeroGenerator.kt",
            "DomeFlora.kt",
            "Loot.kt",
            "Cathedral.kt",
            "City.kt",
            "Village.kt",
            "Ruins.kt",
            "Towers.kt",
            "Apartments.kt",
            "Frames.kt",
            "Salon.kt"
        )
        val forbidden = listOf("ThreadLocalRandom", "Math.random(", "System.currentTimeMillis(", "UUID.randomUUID(")

        for (name in files) {
            val source = java.io.File("src/main/kotlin/com/example/aeroruins/$name").readText()
            for (pattern in forbidden) {
                assertTrue(!source.contains(pattern),
                    "$name contains nondeterministic generation source '$pattern'")
            }
        }
    }

    @Test
    fun everyStructureMobSpawnCallReceivesAChunkRandom() {
        val files = listOf(
            "DomeFlora.kt",
            "Loot.kt",
            "Cathedral.kt",
            "Veil.kt"
        )
        for (name in files) {
            val source = java.io.File("src/main/kotlin/com/example/aeroruins/$name").readText()
            val lines = source.lineSequence().filter { it.contains("mobAt(p,") }.toList()
            lines.forEach { line ->
                assertTrue(
                    line.contains("mobAt(p, random") || line.contains("mobAt(p, r"),
                    "$name has a mob spawn without the chunk Random: ${line.trim()}"
                )
            }
        }
    }

    private fun surfaceFingerprint(seed: Long, x: Int, z: Int): String =
        listOf(
            Terrain.heightAt(seed, x, z),
            Terrain.waterLevel(seed, x, z),
            Terrain.isOcean(seed, x, z),
            Terrain.isAlpine(seed, x, z),
            ClimateMap.at(seed, x, z).id,
            Realms.at(seed, x, z).name,
            zoneAt(seed, x, z).name,
            Roads.townFactor(seed, x, z)
        ).joinToString("|")

    @Test
    fun surfaceGenerationUsesSeededRandomForStructureMobSpawns() {
        val lootSource = java.io.File("src/main/kotlin/com/example/aeroruins/Loot.kt").readText()
        assertTrue(!lootSource.contains("ThreadLocalRandom"))
        assertTrue(lootSource.contains("fun mobAt(p: Place, random: Random"))
    }
    @Test
    fun cellCoordinatesUseFloorDivisionForNegativeAndExtremeValues() {
        assertEquals(0, cellOf(-CELL / 2))
        assertEquals(-1, cellOf(-CELL / 2 - 1))
        assertEquals(1, cellOf(CELL / 2))
        assertEquals(0, cellOf(CELL / 2 - 1))
        assertEquals(Math.floorDiv(Int.MIN_VALUE.toLong() + CELL / 2, CELL.toLong()).toInt(), cellOf(Int.MIN_VALUE))
        assertEquals(Math.floorDiv(Int.MAX_VALUE.toLong() + CELL / 2, CELL.toLong()).toInt(), cellOf(Int.MAX_VALUE))
    }

    @Test
    fun coordinateHashIsStableAndSeparatesGenerationInputs() {
        val expected = mix(4815162342L, -17, 29, 63)

        assertEquals(849701676, expected)
        assertEquals(expected, mix(4815162342L, -17, 29, 63))
        assertNotEquals(expected, mix(4815162343L, -17, 29, 63))
        assertNotEquals(expected, mix(4815162342L, -16, 29, 63))
        assertNotEquals(expected, mix(4815162342L, -17, 29, 64))
    }

    @Test
    fun zoneSelectionIsStableAcrossQueryOrderAndKeepsSpawnCellNatural() {
        val seed = 907856L
        val chance = Settings.liminalChance
        try {
            Settings.liminalChance = 100
            val coordinates = ( -8..8).flatMap { x -> (-8..8).map { z -> x to z } }
            val firstPass = coordinates.associate { (x, z) -> (x to z) to zoneOfCell(seed, x, z) }

            assertEquals(Zone.JUNGLE, zoneOfCell(seed, 0, 0))
            coordinates.asReversed().forEach { (x, z) ->
                assertEquals(firstPass.getValue(x to z), zoneOfCell(seed, x, z))
            }
            assertTrue(firstPass.values.any { it == Zone.BACKROOMS })
            assertTrue(firstPass.values.any { it == Zone.MALL })
            assertTrue(firstPass.values.any { it == Zone.QUARRY })
        } finally {
            Settings.liminalChance = chance
        }
    }

    @Test
    fun groundCoverDensityIsSeededBoundedAndFadesAcrossRealmEdges() {
        val seeds = listOf(-77123L, 0L, 1L, 449021L, Long.MAX_VALUE)
        val coordinates = (-4096..4096 step 64).flatMap { x ->
            listOf(x to -2048, x to -1, x to 0, x to 2048)
        }

        for (seed in seeds) {
            val firstPass = coordinates.associateWith { (x, z) -> Realms.groundCoverChance(seed, x, z) }
            coordinates.asReversed().forEach { (x, z) ->
                val chance = Realms.groundCoverChance(seed, x, z)
                assertEquals(firstPass.getValue(x to z), chance)
                assertTrue(chance in (72.0 / 190.0)..1.0, "Invalid ground-cover chance $chance at seed=$seed x=$x z=$z")
                assertTrue(
                    kotlin.math.abs(Realms.groundCoverChance(seed, x + 1, z) - chance) < 0.02,
                    "Ground-cover density changes abruptly east at seed=$seed x=$x z=$z"
                )
                assertTrue(
                    kotlin.math.abs(Realms.groundCoverChance(seed, x, z + 1) - chance) < 0.02,
                    "Ground-cover density changes abruptly south at seed=$seed x=$x z=$z"
                )
            }
        }
    }

    @Test
    fun climateAndRealmBoundariesUseStableTransitionBiomes() {
        val seed = 4815162342L
        val expected = setOf("opal_mist", "aurora_meadow", "roseglass_grove", "amberwood", "amethyst_meadow")
        val found = mutableSetOf<String>()
        for (x in -8192..8192 step 64) {
            for (z in -8192..8192 step 64) {
                val climate = ClimateMap.at(seed, x, z)
                if (climate.id in expected) {
                    found += climate.id
                    assertEquals(climate, ClimateMap.at(seed, x, z))
                }
            }
        }

        assertTrue(found.contains("opal_mist"), "Expected to find softened realm/climate boundaries")
        assertTrue(found.any { it != "opal_mist" }, "Expected fantasy transition palettes at climate edges")
        assertTrue(Climate.GARDEN.contains(Climate.ROSEGLASS_GROVE))
        assertTrue(Climate.FLOWERS.contains(Climate.AMETHYST_MEADOW))
    }

    @Test
    fun domeAndVariantValuesStayInsideTheirDocumentedRanges() {
        val seed = -128734L
        for (x in -4096..4096 step 137) {
            for (z in -4096..4096 step 251) {
                assertTrue(domeRadius(seed, cellOf(x), cellOf(z)) in 84..95)
                assertTrue(domeVariant(seed, x, z) in 0..2)
                assertTrue(hallVariant(seed, x, z, 60, 6) in 0..5)
            }
        }
    }

    @Test
    fun veilBiomeVariantsAlwaysFitTheirRegisteredBiomeLists() {
        val seeds = listOf(Long.MIN_VALUE, -77123L, -1L, 0L, 1L, 77123L, Long.MAX_VALUE)
        val coordinates = listOf(
            Int.MIN_VALUE to Int.MIN_VALUE,
            -1000 to -1000,
            -193 to -193,
            -1 to -1,
            0 to 0,
            191 to 191,
            192 to 192,
            1000 to 1000,
            Int.MAX_VALUE to Int.MAX_VALUE
        )

        for (seed in seeds) for ((x, z) in coordinates) {
            assertTrue(
                Layers.hypoVariant(seed, x, z) in VeilBiomeIds.HYPO.indices,
                "Hypodermis biome index out of bounds at seed=$seed x=$x z=$z"
            )
            assertTrue(
                Layers.muscleVariant(seed, x, z) in VeilBiomeIds.MUSCLE.indices,
                "Muscle biome index out of bounds at seed=$seed x=$x z=$z"
            )
        }
    }

    @Test
    fun terrainHeightIsSeedDeterministicBoundedAndContinuousAtChunkEdges() {
        val seed = 77123L
        val samples = listOf(-4097 to 16, -1 to -1, 15 to 31, 16 to 31, 2047 to -1024, 4096 to 4096)
        val heights = samples.associateWith { (x, z) -> Terrain.natural(seed, x, z) }

        Terrain.natural(seed + 1, 128, -256)
        samples.forEach { (x, z) ->
            val height = Terrain.natural(seed, x, z)
            assertEquals(heights.getValue(x to z), height)
            assertTrue(height.isFinite())
            assertTrue(height in (SEA_LEVEL - 8.0)..(SEA_LEVEL + 110.0))
        }

        for (chunkX in -8..8) {
            val x = chunkX * 16
            for (z in listOf(-257, -16, 0, 143)) {
                val heightDelta = kotlin.math.abs(
                    Terrain.natural(seed, x - 1, z) - Terrain.natural(seed, x, z)
                )
                assertTrue(heightDelta < 12.0, "Unexpected terrain step at chunk edge x=$x z=$z: $heightDelta")
            }
        }
    }

    @Test
    fun terrainHydrologyKeepsFinalHeightWithinConfiguredBounds() {
        val seeds = listOf(-77123L, 0L, 1L, 449021L, Long.MAX_VALUE)
        for (seed in seeds) {
            for (x in -4096..4096 step 64) {
                for (z in -4096..4096 step 64) {
                    val height = Terrain.natural(seed, x, z)
                    assertTrue(
                        height in (SEA_LEVEL - 8.0)..(SEA_LEVEL + 110.0),
                        "Final terrain height $height outside bounds for seed=$seed x=$x z=$z"
                    )
                }
            }
        }
    }

    @Test
    fun mountainBeltsHaveContinuousHighlandsAndAvoidSnowyTownAreas() {
        val seed = 449021L
        val townChance = Settings.townChance
        var mountainSamples = 0
        var alpineSamples = 0
        var maxMountainHeight = Double.NEGATIVE_INFINITY
        var sampled = 0
        try {
            Settings.townChance = 100
            for (x in -4096..4096 step 96) {
                for (z in -4096..4096 step 96) {
                    sampled++
                    if (!Terrain.isMountainArea(seed, x, z)) continue
                    mountainSamples++
                    maxMountainHeight = maxOf(maxMountainHeight, Terrain.natural(seed, x, z))
                    if (mountainSamples % 32 == 0) assertEquals(0.0, Roads.townFactor(seed, x, z))
                    if (Terrain.isAlpine(seed, x, z)) alpineSamples++
                    assertTrue(!Terrain.isOcean(seed, x, z))
                    assertTrue(kotlin.math.abs(Terrain.natural(seed, x + 1, z) - Terrain.natural(seed, x, z)) < 12.0)
                }
            }
        } finally {
            Settings.townChance = townChance
        }
        val coverage = mountainSamples.toDouble() / sampled
        assertTrue(coverage in 0.02..0.55, "Mountain belts should be distinct rather than global: $coverage")
        assertTrue(alpineSamples > 0, "The sampled mountain belts should contain alpine snow zones; max height=$maxMountainHeight")
    }

    @Test
    fun roadsStayInsideSettlementsInsteadOfCrossingTheWilderness() {
        val townChance = Settings.townChance
        try {
            Settings.townChance = 0
            for (x in -4096..4096 step 128) {
                for (z in -4096..4096 step 128) {
                    assertEquals(null, Roads.nearest(449021L, x, z))
                }
            }

            Settings.townChance = 100
            val seed = 907856L
            val towns = Roads.townCenters(seed, 0, 0, 5)
            var roadPoint: Pair<Int, Int>? = null
            search@ for (town in towns) {
                for (dx in -100..100 step 4) for (dz in -100..100 step 4) {
                    val x = town[0] + dx
                    val z = town[1] + dz
                    if (Roads.nearest(seed, x, z) != null) {
                        assertTrue(Roads.townFactor(seed, x, z) > 0.10)
                        roadPoint = x to z
                        break@search
                    }
                }
            }
            assertTrue(roadPoint != null, "Expected a local street within a generated settlement")
            val (roadX, roadZ) = checkNotNull(roadPoint)
            for (dx in -8..8 step 4) for (dz in -8..8 step 4) {
                val x = roadX + dx
                val z = roadZ + dz
                val height = Terrain.heightAt(seed, x, z)
                assertTrue(kotlin.math.abs(Terrain.heightAt(seed, x + 1, z) - height) <= 12)
                assertTrue(kotlin.math.abs(Terrain.heightAt(seed, x, z + 1) - height) <= 12)
            }
        } finally {
            Settings.townChance = townChance
        }
    }

    @Test
    fun surfaceWaterIsLimitedToSeededRiversAndDistinctLakeBasins() {
        val seed = 77123L
        var wetColumns = 0
        var sampledColumns = 0

        for (x in -4096..4096 step 64) {
            for (z in -4096..4096 step 64) {
                val height = Terrain.natural(seed, x, z).toInt()
                val waterLevel = Terrain.waterLevel(seed, x, z)
                sampledColumns++
                if (waterLevel == null) {
                    assertTrue(
                        height >= SEA_LEVEL - 8,
                        "A dry terrain column fell outside the supported elevation range at x=$x z=$z: $height"
                    )
                } else {
                    wetColumns++
                    assertTrue(
                        height < waterLevel,
                        "Water surface $waterLevel does not cover terrain height $height at x=$x z=$z"
                    )
                    if (Terrain.isOcean(seed, x, z)) {
                        assertEquals(SEA_LEVEL, waterLevel)
                        assertTrue(height <= SEA_LEVEL - 7, "Ocean floor is too shallow at x=$x z=$z: $height")
                    }
                }
            }
        }

        val wetRatio = wetColumns.toDouble() / sampledColumns
        assertTrue(wetColumns > 0, "The sample did not intersect any rivers or lakes.")
        assertTrue(wetRatio < 0.45, "Surface water covers too many sampled columns: ${wetRatio * 100}%")
    }

    @Test
    fun oceansFormBroadSeededRegionsWithVariedSeabeds() {
        val seed = 449021L
        var oceanColumns = 0
        var sampledColumns = 0
        val floorMaterials = mutableSetOf<org.bukkit.Material>()

        for (x in -8192..8192 step 128) {
            for (z in -8192..8192 step 128) {
                sampledColumns++
                if (!Terrain.isOcean(seed, x, z)) continue
                oceanColumns++
                assertEquals(SEA_LEVEL, Terrain.waterLevel(seed, x, z))
                assertTrue(Terrain.natural(seed, x, z) < SEA_LEVEL)
                floorMaterials += Terrain.oceanFloorMaterial(seed, x, z)
            }
        }

        val coverage = oceanColumns.toDouble() / sampledColumns
        assertTrue(coverage in 0.08..0.45, "Ocean coverage should be broad but not dominate: $coverage")
        assertTrue(
            floorMaterials.size >= 3,
            "The seabed should vary between sand, gravel, clay and stone; found $floorMaterials"
        )
    }

    @Test
    fun oceanShorelinesRemainContinuousAcrossAdjacentBlocks() {
        val seeds = listOf(-77123L, 0L, 449021L)
        for (seed in seeds) {
            for (x in -4096..4096 step 128) {
                for (z in -4096..4096 step 128) {
                    val height = Terrain.natural(seed, x, z)
                    val east = Terrain.natural(seed, x + 1, z)
                    val south = Terrain.natural(seed, x, z + 1)
                    assertTrue(kotlin.math.abs(east - height) < 12.0, "Ocean shore step at x=$x z=$z seed=$seed")
                    assertTrue(kotlin.math.abs(south - height) < 12.0, "Ocean shore step at x=$x z=$z seed=$seed")
                }
            }
        }
    }

    @Test
    fun sinkholesAreUncommonAndTaperIntoNarrowShafts() {
        val seed = 77123L
        var selectedCells = 0
        val cellCount = 100 * 100

        for (gridX in -50 until 50) {
            for (gridZ in -50 until 50) {
                val sinkhole = sinkholeForCell(seed, gridX, gridZ) ?: continue
                selectedCells++
                assertEquals(sinkhole, sinkholeForCell(seed, gridX, gridZ))
                assertTrue(sinkhole.surfaceRadius in 3.0..4.0)
                assertTrue(sinkhole.depth in 18..30)
                assertTrue(sinkhole.contains(sinkhole.centerX, sinkhole.centerZ, 90, 90))
                assertTrue(sinkhole.contains(sinkhole.centerX, sinkhole.centerZ, 90, 78))
                assertTrue(!sinkhole.contains(sinkhole.centerX, sinkhole.centerZ, 90, 90 - sinkhole.depth - 1))
                assertTrue(
                    !sinkhole.contains(sinkhole.centerX + 2, sinkhole.centerZ, 90, 78),
                    "Sinkhole throat should narrow below the surface funnel."
                )
                assertTrue(!sinkhole.contains(sinkhole.centerX + 5, sinkhole.centerZ, 90, 90))
            }
        }

        val frequency = selectedCells.toDouble() / cellCount
        assertTrue(frequency in 0.01..0.03, "Unexpected sinkhole frequency: $frequency")
    }

    @Test
    fun terrainHydrologyRemainsContinuousBetweenNeighboringBlocks() {
        val seeds = listOf(-77123L, 0L, 1L, 449021L, Long.MAX_VALUE)
        for (seed in seeds) {
            for (x in -4096..4096 step 256) {
                for (z in -4096..4096 step 256) {
                    val height = Terrain.natural(seed, x, z)
                    val eastDelta = kotlin.math.abs(Terrain.natural(seed, x + 1, z) - height)
                    val southDelta = kotlin.math.abs(Terrain.natural(seed, x, z + 1) - height)
                    assertTrue(
                        eastDelta < 12.0,
                        "Unexpected east terrain step $eastDelta at seed=$seed x=$x z=$z"
                    )
                    assertTrue(
                        southDelta < 12.0,
                        "Unexpected south terrain step $southDelta at seed=$seed x=$x z=$z"
                    )
                }
            }
        }
    }

    @Test
    fun finalTerrainRemainsContinuousAcrossRoadAndDomeTransitions() {
        val seeds = listOf(-77123L, 0L, 449021L)
        val maxAllowedStep = 12

        val riverEdgeDelta = kotlin.math.abs(
            Terrain.natural(-77123L, 1665, 256) - Terrain.natural(-77123L, 1664, 256)
        )
        assertTrue(
            riverEdgeDelta <= maxAllowedStep,
            "River bank regression step $riverEdgeDelta at seed=-77123 x=1664 z=256"
        )

        for (seed in seeds) {
            for (x in -2048..2048 step 128) {
                for (z in -2048..2048 step 128) {
                    val height = Terrain.heightAt(seed, x, z)
                    val eastDelta = kotlin.math.abs(Terrain.heightAt(seed, x + 1, z) - height)
                    val southDelta = kotlin.math.abs(Terrain.heightAt(seed, x, z + 1) - height)
                    assertTrue(
                        eastDelta <= maxAllowedStep,
                        "Final terrain east step $eastDelta at seed=$seed x=$x z=$z"
                    )
                    assertTrue(
                        southDelta <= maxAllowedStep,
                        "Final terrain south step $southDelta at seed=$seed x=$x z=$z"
                    )
                }
            }
            val domeCell = (-20..20).asSequence().flatMap { cellX ->
                (-20..20).asSequence().map { cellZ -> cellX to cellZ }
            }.firstOrNull { (cellX, cellZ) ->
                (cellX != 0 || cellZ != 0) && zoneOfCell(seed, cellX, cellZ) == Zone.AERO
            }
            assertTrue(domeCell != null, "No dome found for continuity sample seed=$seed")
            val (cellX, cellZ) = checkNotNull(domeCell)
            val centerX = cellX * CELL
            val centerZ = cellZ * CELL
            val boundaryX = centerX + domeRadius(seed, cellX, cellZ) + 90
            for (offset in -10..10) {
                val x = boundaryX + offset
                val height = Terrain.heightAt(seed, x, centerZ)
                val eastDelta = kotlin.math.abs(Terrain.heightAt(seed, x + 1, centerZ) - height)
                val southDelta = kotlin.math.abs(Terrain.heightAt(seed, x, centerZ + 1) - height)
                assertTrue(
                    eastDelta <= maxAllowedStep,
                    "Dome boundary east step $eastDelta at seed=$seed x=$x z=$centerZ"
                )
                assertTrue(
                    southDelta <= maxAllowedStep,
                    "Dome boundary south step $southDelta at seed=$seed x=$x z=$centerZ"
                )
            }
        }
    }

    @Test
    fun domeTransitionsStayBoundedAndStableAcrossQueryOrder() {
        val seeds = listOf(Long.MIN_VALUE, -1L, 0L, 1L, Long.MAX_VALUE)
        val coordinates = listOf(
            -4097 to 16, -225 to -113, -1 to -1, 15 to 31, 16 to 31,
            223 to 112, 224 to 113, 2047 to -1024, 4096 to 4096
        )

        for (seed in seeds) {
            val firstPass = coordinates.associateWith { (x, z) -> domeBlend(seed, x, z) }
            coordinates.asReversed().forEach { (x, z) ->
                Terrain.natural(seed, x, z)
                val blend = domeBlend(seed, x, z)
                assertTrue(blend in 0.0..1.0, "Invalid dome blend $blend at x=$x z=$z for seed=$seed")
                assertEquals(firstPass.getValue(x to z), blend)
            }
        }
    }

    @Test
    fun hypodermisLayoutsAreSeededRotatedAndConnected() {
        val seed = 449021L
        val rotations = mutableSetOf<Int>()
        val archives = mutableSetOf<Boolean>()
        val layouts = mutableListOf<VeilGenerator.HypodermisDungeons.Layout>()

        for (gx in -80..80) {
            for (gz in -80..80) {
                val layout = VeilGenerator.HypodermisDungeons.layoutForCell(seed, gx, gz) ?: continue
                layouts += layout
                rotations += layout.rotation
                archives += layout.archive

                val center = VeilGenerator.HypodermisDungeons.world(layout, 0, 0)
                assertEquals(center.first, layout.cx)
                assertEquals(center.second, layout.cz)
                assertEquals(0, VeilGenerator.HypodermisDungeons.local(layout, center.first, center.second).first)
                assertEquals(0, VeilGenerator.HypodermisDungeons.local(layout, center.first, center.second).second)

                val keyCenter = VeilGenerator.HypodermisDungeons.world(layout, 0, -layout.keySpan)
                val bossCenter = VeilGenerator.HypodermisDungeons.world(layout, 0, layout.bossSpan)
                val westWing = VeilGenerator.HypodermisDungeons.world(layout, -layout.sideSpan, 0)
                val eastWing = VeilGenerator.HypodermisDungeons.world(layout, layout.sideSpan, 0)
                assertTrue(VeilGenerator.HypodermisDungeons.contains(layout, keyCenter.first, keyCenter.second))
                assertTrue(VeilGenerator.HypodermisDungeons.contains(layout, bossCenter.first, bossCenter.second))
                assertTrue(VeilGenerator.HypodermisDungeons.contains(layout, westWing.first, westWing.second))
                assertTrue(VeilGenerator.HypodermisDungeons.contains(layout, eastWing.first, eastWing.second))

                for (u in -layout.sideSpan..layout.sideSpan step 3) {
                    val corridor = VeilGenerator.HypodermisDungeons.world(layout, u, 0)
                    assertEquals(u to 0, VeilGenerator.HypodermisDungeons.local(layout, corridor.first, corridor.second))
                    assertTrue(
                        VeilGenerator.HypodermisDungeons.contains(layout, corridor.first, corridor.second),
                        "Side corridor disconnected at local u=$u for cell ($gx,$gz)"
                    )
                }
                for (v in -layout.keySpan..layout.bossSpan step 3) {
                    val corridor = VeilGenerator.HypodermisDungeons.world(layout, 0, v)
                    assertEquals(0 to v, VeilGenerator.HypodermisDungeons.local(layout, corridor.first, corridor.second))
                    assertTrue(
                        VeilGenerator.HypodermisDungeons.contains(layout, corridor.first, corridor.second),
                        "Main corridor disconnected at local v=$v for cell ($gx,$gz)"
                    )
                }
                if (layout.archive) {
                    for (u in 0..layout.sideSpan / 2 step 2) {
                        val corridor = VeilGenerator.HypodermisDungeons.world(layout, u, -layout.keySpan / 2)
                        assertTrue(VeilGenerator.HypodermisDungeons.contains(layout, corridor.first, corridor.second))
                    }
                }

                val repeatLayout = VeilGenerator.HypodermisDungeons.layoutForCell(seed, gx, gz)
                assertEquals(layout, repeatLayout)
            }
        }

        assertTrue(layouts.isNotEmpty())
        assertEquals(setOf(0, 1, 2, 3), rotations)
        assertEquals(setOf(false, true), archives)
    }
}
