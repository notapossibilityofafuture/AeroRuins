package com.example.aeroruins

import org.bukkit.Material
import org.bukkit.generator.BlockPopulator
import org.bukkit.generator.LimitedRegion
import org.bukkit.generator.WorldInfo
import java.util.Random

class AeroPopulator(private val gen: AeroGenerator) : BlockPopulator() {

    override fun populate(info: WorldInfo, random: Random, cx: Int, cz: Int, region: LimitedRegion) {
        val p = Place(region)
        val seed = info.seed
        val bx = cx * 16
        val bz = cz * 16

        groundCover(seed, random, p, bx, bz)
        plantTrees(seed, random, p, bx, bz)

        when (zoneAt(seed, bx + 8, bz + 8)) {
            Zone.JUNGLE -> {
                if (!Terrain.isMountainArea(seed, bx + 8, bz + 8)) {
                    val realm = Realms.at(seed, bx + 8, bz + 8)
                    if (Suburb.fieldAt(seed, bx + 8, bz + 8)) {
                        Suburb.ceiling(seed, p, bx, bz)
                        if (random.nextInt(100) < 55) Suburb.house(seed, random, p, bx, bz, gen, decay = 15)
                    } else if (realm == Realm.NEIGHBORHOOD) {
                        if (Roads.townFactor(seed, bx + 8, bz + 8) > 0.35) {
                            Roads.decorate(seed, random, p, bx, bz, gen)
                            if (random.nextInt(100) < 3) Neighborhood.lot(seed, random, p, bx, bz, gen)
                        }
                    } else if (realm == Realm.GARDEN) {
                        Garden.maybe(seed, random, p, bx, bz, gen)
                        if (random.nextInt(100) < 4) Ruins.maybe(seed, random, p, bx, bz, gen, false)
                    } else if (realm == Realm.FLOWERS) {
                        if (random.nextInt(100) < 3) Garden.maybe(seed, random, p, bx, bz, gen)
                    } else if (realm == Realm.TRANSITION) {
                        Unit
                    } else if (Roads.townFactor(seed, bx + 8, bz + 8) > 0.45) {
                        Roads.decorate(seed, random, p, bx, bz, gen)
                        if (random.nextInt(100) < 3) City.lot(seed, random, p, bx, bz, gen)
                    } else {
                        Village.populate(seed, random, p, bx, bz, gen)
                        val gloom = ClimateMap.at(seed, bx + 8, bz + 8).gloom
                        val ruin = Ruins.maybe(seed, random, p, bx, bz, gen, gloom)
                        val roll = if (ruin) 100 else random.nextInt(10000)
                        val m = if (gloom) 1 else 1
                        when {
                            roll < 2 * m -> Tokyo3.build(seed, random, p, bx, bz, gen)
                            roll < 4 * m -> Cathedral.build(seed, random, p, bx, bz, gen)
                            roll < 4 * m + 10 * m -> Towers.build(seed, random, p, bx, bz, gen)
                            roll < 4 * m + 25 * m -> Apartments.build(seed, random, p, bx, bz, gen)
                            roll < 4 * m + 35 * m -> Frames.build(seed, random, p, bx, bz, gen)
                            roll < 4 * m + 40 * m -> Salon.build(seed, random, p, bx, bz, gen)
                            else -> Unit
                        }
                    }
                }
            }
            Zone.AERO -> DomeFlora.populate(seed, random, p, bx, bz)
            else -> Unit 
        }

        Fauna.populate(seed, random, p, bx, bz, gen)   
        Scatter.populate(seed, random, p, bx, bz, gen) 
        Ores.populate(random, p, bx, bz, info.minHeight, ClimateMap.at(seed, bx + 8, bz + 8))
        Underground.populate(seed, random, p, bx, bz, gen)
    }

    
    private fun plantTrees(seed: Long, random: Random, p: Place, bx: Int, bz: Int) {
        if (!gen.usesTerrain(seed, bx + 8, bz + 8)) return
        if (Terrain.isAlpine(seed, bx + 8, bz + 8)) return
        val c0 = ClimateMap.at(seed, bx + 8, bz + 8)
        val n = (c0.density * (0.8 + random.nextDouble() * 1.8)).toInt()
        repeat(n) {
            val x = bx + 1 + random.nextInt(14)
            val z = bz + 1 + random.nextInt(14)
            if (!gen.usesTerrain(seed, x, z)) return@repeat
            val h = gen.heightAt(seed, x, z)
            if (h < SEA_LEVEL + 2 || p.type(x, h, z) != Material.GRASS_BLOCK || !p.isAir(x, h + 1, z)) return@repeat
            val c = ClimateMap.at(seed, x, z)
            if (c.bare) {
                Trees.bigTree(p, random, x, h + 1, z, c, 6 + random.nextInt(5), 3)
                return@repeat
            }
            val type = if (random.nextInt(100) < 70) c.tree else c.alt
            if (!p.tree(x, h + 1, z, random, type)) {
                Trees.bigTree(p, random, x, h + 1, z, c, 7 + random.nextInt(5), 3) 
            }
        }
    }

    private val TALL = arrayOf(Material.LILAC, Material.ROSE_BUSH, Material.PEONY, Material.SUNFLOWER)

    private fun flower(p: Place, random: Random, x: Int, y: Int, z: Int, c: Climate) {
        if (c.flora >= 40 && random.nextInt(100) < 22 && p.isAir(x, y + 1, z)) { 
            val m = TALL[random.nextInt(TALL.size)]
            p.put(x, y, z, m, "[half=lower]")
            p.put(x, y + 1, z, m, "[half=upper]")
        } else {
            p.set(x, y, z, c.flowers[random.nextInt(c.flowers.size)])
        }
    }

    private fun groundCover(seed: Long, random: Random, p: Place, bx: Int, bz: Int) {
        val densityGrid = Array(5) { gridX ->
            DoubleArray(5) { gridZ ->
                Realms.groundCoverChance(seed, bx + gridX * 4, bz + gridZ * 4)
            }
        }
        repeat(190) {
            val x = bx + random.nextInt(16)
            val z = bz + random.nextInt(16)
            val localX = x - bx
            val localZ = z - bz
            val gridX = localX / 4
            val gridZ = localZ / 4
            val fractionX = (localX % 4) / 4.0
            val fractionZ = (localZ % 4) / 4.0
            val low = densityGrid[gridX][gridZ] * (1.0 - fractionX) +
                densityGrid[gridX + 1][gridZ] * fractionX
            val high = densityGrid[gridX][gridZ + 1] * (1.0 - fractionX) +
                densityGrid[gridX + 1][gridZ + 1] * fractionX
            val chance = low * (1.0 - fractionZ) + high * fractionZ
            if (random.nextDouble() >= chance) return@repeat
            if (!gen.isOpenAir(seed, x, z)) return@repeat
            val h = gen.surfaceY(seed, x, z)

            val waterLevel = Terrain.waterLevel(seed, x, z)
            if (waterLevel != null && h < waterLevel) {
                if (Terrain.isOcean(seed, x, z)) {
                    seedOceanLife(seed, random, p, x, h, z, waterLevel)
                }
                return@repeat
            }
            val ground = p.type(x, h, z)
            if (h > SEA_LEVEL + 1 &&
                ground in setOf(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.PODZOL, Material.MOSS_BLOCK) &&
                p.isAir(x, h + 1, z)
            ) {
                val c = ClimateMap.at(seed, x, z)
                val r = random.nextInt(100)
                val floraChance = if (c.bare) minOf(c.flora, 5) else maxOf(c.flora, 14)
                when {
                    r < floraChance -> flower(p, random, x, h + 1, z, c)
                    r < floraChance + 52 -> p.set(x, h + 1, z, Material.SHORT_GRASS)
                    r < floraChance + 68 -> p.set(x, h + 1, z, Material.FERN)
                    r < floraChance + 76 -> bush(p, random, x, h + 1, z)
                    else -> Unit
                }
            }
        }
    }

    private fun seedOceanLife(seed: Long, random: Random, p: Place, x: Int, floorY: Int, z: Int, waterLevel: Int) {
        val depth = waterLevel - floorY
        if (depth < 2 || Math.floorMod(mix(seed, Math.floorDiv(x, 8), Math.floorDiv(z, 8), 835), 100) >= 68) {
            return
        }
        val y = floorY + 1
        if (p.type(x, y, z) != Material.WATER) return

        if (depth < 5 || random.nextInt(100) < 24) {
            if (depth < 5 || random.nextInt(100) < 62) {
                p.set(x, y, z, Material.SEAGRASS)
                return
            }
        }

        val height = minOf(depth - 1, 1 + random.nextInt(5))
        if ((1..height).all { p.type(x, y + it, z) == Material.WATER }) {
            for (offset in 0 until height) {
                p.set(x, y + offset, z, Material.KELP)
            }
        }
    }

    private fun bush(p: Place, random: Random, x: Int, y: Int, z: Int) {
        p.leaf(x, y, z)
        if (random.nextInt(100) < 70) p.leaf(x + 1, y, z)
        if (random.nextInt(100) < 70) p.leaf(x - 1, y, z)
        if (random.nextInt(100) < 70) p.leaf(x, y, z + 1)
        if (random.nextInt(100) < 70) p.leaf(x, y, z - 1)
        p.leaf(x, y + 1, z)
    }
}
