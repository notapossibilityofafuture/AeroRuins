package com.example.aeroruins

import net.kyori.adventure.text.Component
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.generator.BlockPopulator
import org.bukkit.generator.ChunkGenerator
import org.bukkit.generator.LimitedRegion
import org.bukkit.generator.WorldInfo
import java.util.Random
import java.util.UUID
import kotlin.math.abs


const val DERMIS_F = 60       
const val DERMIS_TOP = 130    
const val HOSP_F = 60         
const val HOSP_C = HOSP_F + 9 
const val MUSCLE_F = 60       
const val MUSCLE_C = MUSCLE_F + 36 

object Veil {
    val SUFFIX = arrayOf("", "_dermis", "_hypodermis", "_muscle")
    val NAMES = arrayOf("la epidermis (superficie)", "la dermis", "la hipodermis", "el musculo")

    
    fun layerOf(world: World): Int = when (val g = world.generator) {
        is VeilGenerator -> g.layer
        is AeroGenerator -> 0
        else -> -1
    }

    fun baseName(world: World): String {
        val n = world.name
        for (i in 1..3) if (n.endsWith(SUFFIX[i])) return n.removeSuffix(SUFFIX[i])
        return n
    }

    
    fun floorOf(layer: Int, seed: Long, s: Site): Int = when (layer) {
        0 -> Terrain.heightAt(seed, s.cx, s.cz) - s.dmax
        1 -> DERMIS_F
        2 -> HOSP_F
        else -> MUSCLE_F
    }
}


class VeilGenerator(val layer: Int) : ChunkGenerator() {
    private val aero = AeroGenerator(true) 

    override fun generateNoise(info: WorldInfo, random: Random, cx: Int, cz: Int, data: ChunkData) {
        if (layer == 1 && Settings.caves) aero.beginCaves(info, cx, cz)
        for (x in 0..15) for (z in 0..15) {
            val wx = cx * 16 + x
            val wz = cz * 16 + z
            data.setBlock(x, info.minHeight, z, Material.BEDROCK)
            when (layer) {
                1 -> dermisColumn(info, data, x, z, wx, wz)
                2 -> {
                    Layers.hospitalColumn(info, data, x, z, wx, wz)
                    HypodermisDungeons.carve(info, data, x, z, wx, wz)
                }
                else -> Layers.muscleColumn(info, data, x, z, wx, wz)
            }
        }
        if (layer == 1 && Settings.caves) sweepOrphans(data, info.minHeight + 5, 120)
    }

    private fun dermisColumn(info: WorldInfo, data: ChunkData, x: Int, z: Int, wx: Int, wz: Int) {
        val seed = info.seed
        rockColumn(info, data, x, z, wx, wz, DERMIS_TOP)
        data.setBlock(x, DERMIS_TOP, z, Material.BEDROCK)
        if (Settings.caves) aero.applyCaves(info, data, x, z, wx, wz, DERMIS_TOP, false)

        
        val up = Layers.siteNear(seed, 0, wx, wz, 10)
        val down = Layers.siteNear(seed, 1, wx, wz, 10)
        if (up != null) chamber(data, x, z, wx - up.cx, wz - up.cz, true)
        if (down != null) chamber(data, x, z, wx - down.cx, wz - down.cz, false)
        if (abs(wx) <= 10 && abs(wz) <= 10) chamber(data, x, z, wx, wz, null)
        DermisDungeons.carve(info, data, x, z, wx, wz)
    }

    object DermisDungeons {
        private const val CELL = 192
        private const val FLOOR = DERMIS_F
        private const val CEILING = FLOOR + 14

        private fun center(seed: Long, gx: Int, gz: Int): IntArray? {
            if (Math.floorMod(mix(seed, gx, gz, 611), 100) >= 28) return null
            return intArrayOf(gx * CELL + CELL / 2, gz * CELL + CELL / 2)
        }

        private fun contains(cx: Int, cz: Int, x: Int, z: Int): Boolean {
            val dx = abs(x - cx)
            val dz = abs(z - cz)
            val hub = dx <= 11 && dz <= 11
            val north = dx <= 15 && dz in 27..49
            val south = dx <= 15 && dz in -49..-27
            val east = dx in 27..49 && dz <= 15
            val west = dx in -49..-27 && dz <= 15
            val boss = dx in 27..49 && dz in 27..49
            val corridors = (dx <= 4 && dz <= 31) || (dz <= 4 && dx <= 31)
            val bossCorridor = dx in 4..31 && dz in 4..8
            return hub || north || south || east || west || boss || corridors || bossCorridor
        }

        fun carve(info: WorldInfo, data: ChunkData, x: Int, z: Int, wx: Int, wz: Int) {
            val gx = Math.floorDiv(wx, CELL)
            val gz = Math.floorDiv(wz, CELL)
            for (ix in gx - 1..gx + 1) for (iz in gz - 1..gz + 1) {
                val c = center(info.seed, ix, iz) ?: continue
                if (!contains(c[0], c[1], wx, wz)) continue
                val dx = wx - c[0]
                val dz = wz - c[1]
                val lavaRoom = dx in 27..49 && dz in 27..49 && !(dx in 35..39 && dz in 27..49)
                for (y in FLOOR - 1..CEILING) {
                    val shell = y == FLOOR - 1 || y == CEILING
                    val floor = if (lavaRoom && y == FLOOR) Material.LAVA else Material.POLISHED_DEEPSLATE
                    data.setBlock(x, y, z, if (shell) Material.DEEPSLATE_BRICKS else if (y == FLOOR) floor else Material.AIR)
                }
                if (!lavaRoom) data.setBlock(x, FLOOR, z, Material.POLISHED_DEEPSLATE)
            }
        }

        fun populate(seed: Long, random: Random, p: Place, bx: Int, bz: Int) {
            val gx = Math.floorDiv(bx + 8, CELL)
            val gz = Math.floorDiv(bz + 8, CELL)
            val c = center(seed, gx, gz) ?: return
            val r = Random(seed xor (c[0].toLong() shl 32) xor c[1].toLong())
            fun inChunk(x: Int, z: Int): Boolean =
                x in bx..bx + 15 && z in bz..bz + 15

            for ((x, z) in listOf(
                c[0] - 8 to c[1] - 8, c[0] + 8 to c[1] - 8,
                c[0] - 8 to c[1] + 8, c[0] + 8 to c[1] + 8
            )) if (inChunk(x, z)) {
                p.set(x, FLOOR + 1, z, Material.CHISELED_DEEPSLATE)
                p.set(x, FLOOR + 2, z, Material.SOUL_LANTERN)
            }
            if (inChunk(c[0], c[1])) {
                p.set(c[0], FLOOR + 1, c[1], Material.GOLD_BLOCK)
                p.put(c[0], FLOOR + 2, c[1], Material.LANTERN, "[hanging=false]")
            }
            if (inChunk(c[0] - 9, c[1] - 9) && random.nextInt(100) < 80)
                Loot.chestAt(p, r, c[0] - 9, FLOOR + 1, c[1] - 9, "deep")
            if (inChunk(c[0] + 9, c[1] - 9) && random.nextInt(100) < 65)
                Loot.mobAt(p, r, c[0] + 9, FLOOR + 1, c[1] - 9, org.bukkit.entity.EntityType.MAGMA_CUBE)
            if (inChunk(c[0] + 38, c[1] + 38) && random.nextInt(100) < 55)
                p.spawner(c[0] + 38, FLOOR + 1, c[1] + 38, org.bukkit.entity.EntityType.SKELETON)
            if (inChunk(c[0] + 42, c[1] + 42))
                Loot.chestAt(p, r, c[0] + 42, FLOOR + 1, c[1] + 42, "nether")
        }
    }

    object HypodermisDungeons {
        private const val CELL = 384
        private const val FLOOR = HOSP_F
        private const val CEILING = FLOOR + 16

        internal data class Layout(
            val cx: Int,
            val cz: Int,
            val rotation: Int,
            val sideSpan: Int,
            val keySpan: Int,
            val bossSpan: Int,
            val archive: Boolean
        )

        internal fun layoutForCell(seed: Long, gx: Int, gz: Int): Layout? {
            if (Math.floorMod(mix(seed, gx, gz, 911), 100) >= 12) return null
            return Layout(
                gx * CELL + CELL / 2,
                gz * CELL + CELL / 2,
                Math.floorMod(mix(seed, gx, gz, 912), 4),
                34 + Math.floorMod(mix(seed, gx, gz, 913), 7),
                34 + Math.floorMod(mix(seed, gx, gz, 914), 7),
                40 + Math.floorMod(mix(seed, gx, gz, 915), 7),
                Math.floorMod(mix(seed, gx, gz, 916), 2) == 0
            )
        }

        internal fun local(layout: Layout, x: Int, z: Int): Pair<Int, Int> {
            val dx = x - layout.cx
            val dz = z - layout.cz
            return when (layout.rotation) {
                1 -> dz to -dx
                2 -> -dx to -dz
                3 -> -dz to dx
                else -> dx to dz
            }
        }

        internal fun world(layout: Layout, u: Int, v: Int): Pair<Int, Int> {
            val (dx, dz) = when (layout.rotation) {
                1 -> -v to u
                2 -> -u to -v
                3 -> v to -u
                else -> u to v
            }
            return (layout.cx + dx) to (layout.cz + dz)
        }

        private fun inRoom(u: Int, v: Int, cx: Int, cz: Int, rx: Int, rz: Int): Boolean {
            val dx = u - cx
            val dz = v - cz
            return dx * dx * rz * rz + dz * dz * rx * rx <= rx * rx * rz * rz
        }

        internal fun contains(layout: Layout, x: Int, z: Int): Boolean {
            val (u, v) = local(layout, x, z)
            val hub = inRoom(u, v, 0, 0, 11, 10)
            val west = inRoom(u, v, -layout.sideSpan, 0, 11, 10)
            val east = inRoom(u, v, layout.sideSpan, 0, 11, 10)
            val keyRoom = inRoom(u, v, 0, -layout.keySpan, 10, 9)
            val bossRoom = inRoom(u, v, 0, layout.bossSpan, 12, 11)
            val spokes = (abs(v) <= 3 && u in -layout.sideSpan..layout.sideSpan) ||
                (abs(u) <= 3 && v in -layout.keySpan..layout.bossSpan)
            val archive = layout.archive &&
                (inRoom(u, v, layout.sideSpan / 2, -layout.keySpan / 2, 8, 8) ||
                    (abs(v + layout.keySpan / 2) <= 3 && u in 0..layout.sideSpan / 2))
            return hub || west || east || keyRoom || bossRoom || spokes || archive
        }

        private fun featureChance(seed: Long, layout: Layout, salt: Int, percent: Int): Boolean =
            Math.floorMod(mix(seed, layout.cx, layout.cz, salt), 100) < percent

        private fun featureRandom(seed: Long, layout: Layout, salt: Int): Random =
            Random(seed xor (layout.cx.toLong() shl 32) xor layout.cz.toLong() xor (salt.toLong() * -7046029254386353131L))

        fun carve(info: WorldInfo, data: ChunkData, x: Int, z: Int, wx: Int, wz: Int) {
            val gx = Math.floorDiv(wx, CELL)
            val gz = Math.floorDiv(wz, CELL)
            for (ix in gx - 1..gx + 1) for (iz in gz - 1..gz + 1) {
                val layout = layoutForCell(info.seed, ix, iz) ?: continue
                if (!contains(layout, wx, wz)) continue
                val (u, v) = local(layout, wx, wz)
                val bossRoom = inRoom(u, v, 0, layout.bossSpan, 12, 11)
                val keyRoom = inRoom(u, v, 0, -layout.keySpan, 10, 9)
                val archive = layout.archive &&
                    inRoom(u, v, layout.sideSpan / 2, -layout.keySpan / 2, 8, 8)
                val sideRoom = inRoom(u, v, -layout.sideSpan, 0, 11, 10) ||
                    inRoom(u, v, layout.sideSpan, 0, 11, 10)
                for (y in FLOOR - 1..CEILING) {
                    val shell = y == FLOOR - 1 || y == CEILING
                    val floorMat = when {
                        bossRoom -> Material.END_STONE_BRICKS
                        keyRoom -> Material.QUARTZ_BLOCK
                        archive -> Material.AMETHYST_BLOCK
                        sideRoom -> Material.CALCITE
                        else -> Material.SMOOTH_QUARTZ
                    }
                    data.setBlock(x, y, z, if (shell) Material.POLISHED_BASALT else if (y == FLOOR) floorMat else Material.AIR)
                }
            }
        }

        fun populate(seed: Long, p: Place, bx: Int, bz: Int) {
            val gx = Math.floorDiv(bx + 8, CELL)
            val gz = Math.floorDiv(bz + 8, CELL)
            val layout = layoutForCell(seed, gx, gz) ?: return
            fun inChunk(x: Int, z: Int): Boolean =
                x in bx..bx + 15 && z in bz..bz + 15
            fun placeAt(u: Int, v: Int, action: (Int, Int) -> Unit) {
                val (x, z) = world(layout, u, v)
                if (inChunk(x, z)) action(x, z)
            }

            placeAt(0, 0) { x, z ->
                p.set(x, FLOOR + 4, z, Material.SEA_LANTERN)
            }
            placeAt(-5, 0) { x, z ->
                if (featureChance(seed, layout, 917, 70)) {
                    Loot.chestAt(p, featureRandom(seed, layout, 917), x, FLOOR + 1, z, "hypodermis_key")
                }
            }
            placeAt(0, -layout.keySpan) { x, z ->
                p.set(x, FLOOR + 2, z, Material.SEA_LANTERN)
            }
            placeAt(3, -layout.keySpan) { x, z ->
                if (featureChance(seed, layout, 918, 85)) {
                    Loot.chestAt(p, featureRandom(seed, layout, 918), x, FLOOR + 1, z, "hypodermis_key")
                }
            }
            placeAt(-layout.sideSpan, 0) { x, z ->
                p.spawner(x, FLOOR + 1, z, org.bukkit.entity.EntityType.HUSK)
            }
            placeAt(layout.sideSpan, 0) { x, z ->
                p.spawner(x, FLOOR + 1, z, org.bukkit.entity.EntityType.STRAY)
            }
            if (layout.archive) {
                placeAt(layout.sideSpan / 2, -layout.keySpan / 2) { x, z ->
                    Loot.chestAt(p, featureRandom(seed, layout, 919), x, FLOOR + 1, z, "hypodermis_key")
                }
            }
            placeAt(-4, layout.bossSpan) { x, z ->
                if (featureChance(seed, layout, 920, 80)) {
                    Loot.chestAt(p, featureRandom(seed, layout, 920), x, FLOOR + 1, z, "hypodermis_boss")
                }
            }
            placeAt(4, layout.bossSpan) { x, z ->
                p.spawner(x, FLOOR + 1, z, org.bukkit.entity.EntityType.WITHER_SKELETON)
            }
        }
    }

    private fun chamber(data: ChunkData, x: Int, z: Int, dx: Int, dz: Int, up: Boolean?) {
        if (dx * dx + dz * dz > 100) return
        for (y in DERMIS_F - 4 until DERMIS_F) data.setBlock(x, y, z, Material.STONE)
        for (y in DERMIS_F + 1..DERMIS_F + 12) data.setBlock(x, y, z, Material.AIR)
        data.setBlock(x, DERMIS_F, z, if ((dx + dz) % 4 == 0) Material.MOSSY_STONE_BRICKS else Material.STONE_BRICKS)
        if (up != null) Layers.pad(data, x, z, dx, dz, DERMIS_F, up)
    }

    override fun getDefaultPopulators(world: World): List<BlockPopulator> = listOf(VeilPopulator(layer))

    override fun getFixedSpawnLocation(world: World, random: Random): Location = when (layer) {
        1 -> Location(world, 0.5, DERMIS_F + 1.0, 0.5)
        2 -> Location(world, 3.5, HOSP_F + 1.0, 3.5)
        else -> Location(world, 3.5, MUSCLE_F + 1.0, 5.5)
    }
}

class VeilPopulator(private val layer: Int) : BlockPopulator() {
    override fun populate(info: WorldInfo, random: Random, cx: Int, cz: Int, region: LimitedRegion) {
        val p = Place(region)
        val seed = info.seed
        val bx = cx * 16
        val bz = cz * 16
        when (layer) {
            1 -> {
                Ores.populate(random, p, bx, bz, info.minHeight, Climate.OLD_OAK_FOREST)
                VeilGenerator.DermisDungeons.populate(seed, random, p, bx, bz)
            }
            2 -> {
                Layers.furnish(seed, random, p, bx, bz)
                VeilGenerator.HypodermisDungeons.populate(seed, p, bx, bz)
            }
            else -> Unit
        }
    }
}


class VeilListener(private val plugin: AeroPlugin) : Listener {
    private val cooldown = HashMap<UUID, Long>()

    @EventHandler(ignoreCancelled = true)
    fun onMove(e: PlayerMoveEvent) {
        if (!Settings.veil) return
        val to = e.to
        val from = e.from
        if (to.blockX == from.blockX && to.blockY == from.blockY && to.blockZ == from.blockZ) return
        val player = e.player
        val world = player.world
        val layer = Veil.layerOf(world)
        if (layer < 0) return
        if ((cooldown[player.uniqueId] ?: 0L) > System.currentTimeMillis()) return
        val seed = world.seed
        if (layer <= 2) { 
            val s = Layers.siteNear(seed, layer, to.blockX, to.blockZ, 1)
            if (s != null && onPad(layer, seed, s, to.y)) {
                travel(player, layer + 1, s)
                return
            }
        }
        if (layer >= 1) { 
            val s = Layers.siteNear(seed, layer - 1, to.blockX, to.blockZ, 1)
            if (s != null && onPad(layer, seed, s, to.y)) travel(player, layer - 1, s)
        }
    }

    private fun onPad(layer: Int, seed: Long, s: Site, y: Double): Boolean =
        abs(y - (Veil.floorOf(layer, seed, s) + 1)) <= 1.6

    private fun travel(player: Player, target: Int, s: Site) {
        if (!player.hasPermission("aeroruins.veil.portal")) {
            cooldown[player.uniqueId] = System.currentTimeMillis() + 5000L
            player.sendActionBar(Component.text("El portal no responde: no tienes permiso (aeroruins.veil.portal)."))
            return
        }
        val seed = player.world.seed
        val dest = plugin.worldFor(Veil.baseName(player.world), target, seed) ?: return
        val y = Veil.floorOf(target, seed, s) + 1.0
        cooldown[player.uniqueId] = System.currentTimeMillis() + 5000L
        player.teleport(Location(dest, s.cx + 4.5, y, s.cz + 0.5)) 
        player.sendActionBar(Component.text("The Veil: ${Veil.NAMES[target]}"))
    }
}
