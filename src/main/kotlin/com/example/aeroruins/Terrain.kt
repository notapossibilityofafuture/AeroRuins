package com.example.aeroruins

import org.bukkit.util.noise.SimplexOctaveGenerator
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs


object Terrain {
    private data class SurfaceProfile(
        val height: Double,
        val waterLevel: Int?,
        val ocean: Boolean,
        val mountainStrength: Double
    )

    private class Gens(seed: Long) {
        val cont = SimplexOctaveGenerator(Random(seed xor 0x7A1L), 3).also { it.setScale(0.0007) }
        val rough = SimplexOctaveGenerator(Random(seed xor 0x7B2L), 2).also { it.setScale(0.0022) }
        val detail = SimplexOctaveGenerator(Random(seed xor 0x7E5L), 5).also { it.setScale(0.011) }
        val warpX = SimplexOctaveGenerator(Random(seed xor 0xA19L), 2).also { it.setScale(0.00055) }
        val warpZ = SimplexOctaveGenerator(Random(seed xor 0xB2AL), 2).also { it.setScale(0.00055) }
        val ridge = SimplexOctaveGenerator(Random(seed xor 0xC3BL), 3).also { it.setScale(0.0014) }
        val massif = SimplexOctaveGenerator(Random(seed xor 0xE5DL), 3).also { it.setScale(0.00032) }
        val erosion = SimplexOctaveGenerator(Random(seed xor 0xD4CL), 2).also { it.setScale(0.0045) }
        val riverOn = SimplexOctaveGenerator(Random(seed xor 0x7F6L), 2).also { it.setScale(0.0009) }
        val river = SimplexOctaveGenerator(Random(seed xor 0x807L), 2).also { it.setScale(0.0013) }
        val lake = SimplexOctaveGenerator(Random(seed xor 0x918L), 2).also { it.setScale(0.0045) }
        val ocean = SimplexOctaveGenerator(Random(seed xor 0xA27L), 3).also { it.setScale(0.00022) }
        val oceanBed = SimplexOctaveGenerator(Random(seed xor 0xB38L), 2).also { it.setScale(0.0011) }
    }

    private class ProfileMemo {
        var seed = 0L
        var x = Int.MIN_VALUE
        var z = Int.MIN_VALUE
        var value: SurfaceProfile? = null
    }

    private val gens = ConcurrentHashMap<Long, Gens>()
    private val profileMemo = ThreadLocal.withInitial { ProfileMemo() }

    private fun smooth(t: Double): Double {
        val c = t.coerceIn(0.0, 1.0)
        return c * c * (3.0 - 2.0 * c)
    }

    
    private fun profile(seed: Long, x: Int, z: Int): SurfaceProfile {
        val memo = profileMemo.get()
        if (memo.seed == seed && memo.x == x && memo.z == z) {
            memo.value?.let { return it }
        }
        val value = calculateProfile(seed, x, z)
        memo.seed = seed
        memo.x = x
        memo.z = z
        memo.value = value
        return value
    }

    private fun calculateProfile(seed: Long, x: Int, z: Int): SurfaceProfile {
        val g = gens.computeIfAbsent(seed) { Gens(it) }
        val fx = x.toDouble()
        val fz = z.toDouble()

        val warpedX = fx + g.warpX.noise(fx, fz, 0.5, 0.5, true) * 150.0
        val warpedZ = fz + g.warpZ.noise(fx, fz, 0.5, 0.5, true) * 150.0
        val c = g.cont.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val r = g.rough.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val d = g.detail.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val ridgeNoise = g.ridge.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val massifNoise = g.massif.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val erosion = g.erosion.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val contAmp = 32.0
        val mountainGate = smooth((c - 0.1) / 0.6)
        val mountainStrength = mountainGate * smooth((massifNoise + 0.08) / 0.52)
        val roughness = 4.0 + 24.0 * smooth((r + 0.25) / 0.9)
        val ridgeShape = 1.0 - abs(ridgeNoise)
        val mountainBoost = mountainGate * (12.0 + ridgeShape * ridgeShape * 24.0) +
            mountainStrength * (48.0 + ridgeShape * ridgeShape * 72.0)
        var land = SEA_LEVEL + 6 + c * contAmp + d * roughness + mountainBoost
        land += smooth((r + 0.1) / 1.1) * 6.0 + erosion * (1.0 - mountainGate) * 5.0
        land = land.coerceIn(SEA_LEVEL + 4.0, SEA_LEVEL + 110.0)

        val on = smooth((g.riverOn.noise(warpedX, warpedZ, 0.5, 0.5, true) - 0.30) / 0.2)
        var riverMask = false
        var h = land
        if (on > 0.0) {
            val rv = abs(g.river.noise(warpedX, warpedZ, 0.5, 0.5, true))
            val width = 0.012 * on
            if (rv < width * 3.0) {
                val t = smooth((rv - width) / (width * 2.0))
                val bed = maxOf(SEA_LEVEL + 2.0, land - 8.0)
                h = bed + (land - bed) * t
                riverMask = rv < width * 1.4
            }
        }

        val ln = g.lake.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val lakeStrength = smooth((ln - 0.76) / 0.12)
        h -= lakeStrength * 9.0
        val lakeMask = lakeStrength >= 0.45

        val oceanNoise = g.ocean.noise(warpedX, warpedZ, 0.5, 0.5, true)
        val oceanBlend = smooth((0.18 - oceanNoise) / 0.42)
        val oceanBasin = smooth((-oceanNoise - 0.12) / 0.85)
        val oceanDepth = (
            8.0 + oceanBasin * 6.0 +
                g.oceanBed.noise(warpedX, warpedZ, 0.5, 0.5, true) * 1.5
            ).coerceIn(7.0, 15.0)
        val oceanFloor = SEA_LEVEL - oceanDepth
        h += (oceanFloor - h) * oceanBlend
        val ocean = oceanBlend >= 0.35 && h <= SEA_LEVEL - 7.0
        val waterLevel = when {
            ocean -> SEA_LEVEL
            riverMask -> maxOf(SEA_LEVEL + 3, (land - 3.0).toInt())
            lakeMask -> (land - 3.0).toInt()
            else -> null
        }

        return SurfaceProfile(
            h.coerceIn(SEA_LEVEL - 8.0, SEA_LEVEL + 110.0),
            waterLevel,
            ocean,
            mountainStrength
        )
    }

    fun natural(seed: Long, x: Int, z: Int): Double = profile(seed, x, z).height

    fun waterLevel(seed: Long, x: Int, z: Int): Int? = profile(seed, x, z).waterLevel

    fun isOcean(seed: Long, x: Int, z: Int): Boolean = profile(seed, x, z).ocean

    fun isMountainArea(seed: Long, x: Int, z: Int): Boolean {
        val surface = profile(seed, x, z)
        return !surface.ocean && surface.mountainStrength >= 0.16
    }

    fun isAlpine(seed: Long, x: Int, z: Int): Boolean {
        val surface = profile(seed, x, z)
        return !surface.ocean && surface.mountainStrength >= 0.22 && surface.height >= SEA_LEVEL + 54.0
    }

    fun oceanFloorMaterial(seed: Long, x: Int, z: Int): org.bukkit.Material {
        val patch = Math.floorMod(mix(seed, Math.floorDiv(x, 12), Math.floorDiv(z, 12), 834), 100)
        return when {
            patch < 58 -> org.bukkit.Material.SAND
            patch < 78 -> org.bukkit.Material.GRAVEL
            patch < 92 -> org.bukkit.Material.CLAY
            else -> org.bukkit.Material.STONE
        }
    }

    fun heightAt(seed: Long, x: Int, z: Int): Int {
        var h = natural(seed, x, z)
        
        val blend = domeBlend(seed, x, z)
        h = if (blend < 1.0) FLOOR + (h - FLOOR) * blend else Roads.grade(seed, x, z, h)
        return h.toInt()
    }
}
