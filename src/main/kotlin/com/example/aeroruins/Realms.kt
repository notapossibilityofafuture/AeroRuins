package com.example.aeroruins

import org.bukkit.util.noise.SimplexOctaveGenerator
import java.util.Random
import java.util.concurrent.ConcurrentHashMap


enum class Realm { WILD, GARDEN, FLOWERS, NEIGHBORHOOD, TRANSITION }

object Realms {
    private const val BASE_GROUND_COVER_ATTEMPTS = 72.0
    private const val FLOWER_GROUND_COVER_ATTEMPTS = 190.0
    private const val TRANSITION_WIDTH = 0.07

    private class Gens(seed: Long) {
        val a = SimplexOctaveGenerator(Random(seed xor 0xA11L), 2).also { it.setScale(0.0006) }
        val b = SimplexOctaveGenerator(Random(seed xor 0xB22L), 2).also { it.setScale(0.0007) }
    }

    private val gens = ConcurrentHashMap<Long, Gens>()

    private class Memo { var seed = 0L; var x = Int.MIN_VALUE; var z = Int.MIN_VALUE; var value = Realm.WILD }
    private val memo = ThreadLocal.withInitial { Memo() }

    fun at(seed: Long, x: Int, z: Int): Realm {
        val m = memo.get()
        if (m.seed == seed && m.x == x && m.z == z) return m.value
        val g = gens.computeIfAbsent(seed) { Gens(it) }
        val fx = x.toDouble()
        val fz = z.toDouble()
        val v = g.a.noise(fx, fz, 0.5, 0.5, true)
        if (kotlin.math.abs(v - 0.55) < TRANSITION_WIDTH) return Realm.TRANSITION
        val value = if (v < 0.55) {
            Realm.WILD
        } else {
            val w = g.b.noise(fx, fz, 0.5, 0.5, true)
            when {
                kotlin.math.abs(w - 0.10) < TRANSITION_WIDTH || kotlin.math.abs(w - 0.65) < TRANSITION_WIDTH ->
                    Realm.TRANSITION
                w < 0.10 -> Realm.GARDEN
                w < 0.65 -> Realm.FLOWERS
                else -> Realm.NEIGHBORHOOD
            }
        }
        m.seed = seed; m.x = x; m.z = z; m.value = value
        return value
    }

    fun groundCoverChance(seed: Long, x: Int, z: Int): Double {
        val g = gens.computeIfAbsent(seed) { Gens(it) }
        val fx = x.toDouble()
        val fz = z.toDouble()
        val first = g.a.noise(fx, fz, 0.5, 0.5, true)
        val second = g.b.noise(fx, fz, 0.5, 0.5, true)
        val woodlandGate = smoothstep((first - 0.50) / 0.10)
        val flowerGate = smoothstep((second - 0.05) / 0.10) *
            (1.0 - smoothstep((second - 0.60) / 0.10))
        val flowerWeight = woodlandGate * flowerGate
        val attempts = BASE_GROUND_COVER_ATTEMPTS +
            (FLOWER_GROUND_COVER_ATTEMPTS - BASE_GROUND_COVER_ATTEMPTS) * flowerWeight
        return (attempts / FLOWER_GROUND_COVER_ATTEMPTS).coerceIn(
            BASE_GROUND_COVER_ATTEMPTS / FLOWER_GROUND_COVER_ATTEMPTS,
            1.0
        )
    }

    private fun smoothstep(value: Double): Double {
        val t = value.coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    
    fun find(seed: Long, x: Int, z: Int, target: Realm): IntArray? {
        if (at(seed, x, z) == target) return intArrayOf(x, z)
        val step = 96
        var r = step
        while (r <= 6000) {
            var best: IntArray? = null
            var bd = Long.MAX_VALUE
            var i = -r
            while (i <= r) {
                val pts = arrayOf(intArrayOf(x + i, z - r), intArrayOf(x + i, z + r), intArrayOf(x - r, z + i), intArrayOf(x + r, z + i))
                for (pt in pts) {
                    if (at(seed, pt[0], pt[1]) != target) continue
                    val dx = (pt[0] - x).toLong()
                    val dz = (pt[1] - z).toLong()
                    if (dx * dx + dz * dz < bd) {
                        bd = dx * dx + dz * dz
                        best = pt
                    }
                }
                i += step
            }
            if (best != null) return best
            r += step
        }
        return null
    }
}
