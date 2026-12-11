package com.example.aeroruins

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.generator.ChunkGenerator
import org.bukkit.generator.BiomeProvider
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

internal class AeroTestRunner(private val plugin: AeroPlugin) {
    private data class ChunkSample(
        val fingerprint: Long,
        val biomeIds: Set<String>,
        val materialIds: Set<String>,
        val blockSamples: Int,
        val solidFloorSamples: Int,
        val floorSampleCount: Int,
        val bedrockFailures: Int,
        val surfaceMin: Int?,
        val surfaceMax: Int?,
        val generationNanos: Long,
        val newlyGenerated: Boolean
    )

    private data class PassResult(
        val chunks: Map<Pair<Int, Int>, ChunkSample>,
        val failure: String? = null
    )

    private data class LayerAccumulator(
        val layer: Int,
        val firstPass: PassResult? = null,
        val secondPass: PassResult? = null
    ) {
        fun withPass(reverse: Boolean, result: PassResult) =
            if (reverse) copy(secondPass = result) else copy(firstPass = result)
    }

    private data class TestRun(
        val sender: CommandSender,
        val seed: Long,
        val token: String,
        val code: String,
        val startedAt: Instant,
        val accumulators: MutableMap<Int, LayerAccumulator> =
            (0..3).associateWith { LayerAccumulator(it) }.toMutableMap(),
        val checks: MutableList<AeroTestCheck> = mutableListOf(),
        val generatedWorlds: MutableList<String> = mutableListOf(),
        val reviewWorlds: MutableMap<Int, String> = mutableMapOf(),
        var stage: Int = 0,
        var chunkIndex: Int = 0,
        var currentWorld: World? = null,
        var currentChunks: MutableMap<Pair<Int, Int>, ChunkSample> = mutableMapOf(),
        var finished: Boolean = false,
        var aborted: Boolean = false,
        var exception: AeroTestException? = null
    )

    private data class ReviewRun(
        val token: String,
        val code: String,
        val seed: Long,
        val worlds: Map<Int, String>
    )

    private val layerNames = listOf("Surface", "Dermis", "Hypodermis", "Muscle")
    private val layerCommands = listOf("surface", "dermis", "hypodermis", "muscle")
    private val chunkOrder = (-1..1).flatMap { x -> (-1..1).map { z -> x to z } }
    private var activeRun: TestRun? = null
    private val reviewManifestFile: File get() = File(plugin.dataFolder, "aerotest-review.yml")

    fun start(sender: CommandSender, seed: Long): Boolean {
        if (activeRun != null) {
            sender.sendMessage("Ya hay un /aerotest en ejecucion. Espera a que termine.")
            return false
        }
        if (reviewManifestFile.exists()) {
            sender.sendMessage("Hay mundos de revision conservados. Usa /aerotest cleanup antes de iniciar otra prueba.")
            return false
        }
        val token = UUID.randomUUID().toString().replace("-", "")
        val code = "AR-${DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now())}-${token.take(8).uppercase()}"
        val run = TestRun(sender, seed, token, code, Instant.now())
        activeRun = run
        sender.sendMessage("AeroRuins test $code iniciado con semilla $seed.")
        sender.sendMessage("Se comprobaran 4 capas, 2 ordenes de generacion y 72 muestras de chunk. Esto puede tardar varios minutos.")
        runNextChunk(run)
        return true
    }

    fun teleportToReview(sender: CommandSender, layerArgument: String?): Boolean {
        val player = sender as? Player
        if (player == null) {
            sender.sendMessage("Solo un jugador puede usar /aerotest tp.")
            return false
        }
        val layer = layerCommands.indexOf(layerArgument?.lowercase())
        if (layer < 0) {
            sender.sendMessage("Uso: /aerotest tp <surface|dermis|hypodermis|muscle>")
            return false
        }
        val review = readReviewRun(sender) ?: return false
        val worldName = review.worlds[layer]
        if (worldName == null) {
            sender.sendMessage("Esta ejecucion no tiene un mundo de revision ${layerNames[layer]} disponible.")
            sender.sendMessage("Codigo: ${review.code}")
            return false
        }
        val world = loadReviewWorld(review, layer, worldName, sender) ?: return false
        val target = reviewLocation(world, layer)
        if (target == null) {
            sender.sendMessage("No encontre un punto seguro de inspeccion en ${layerNames[layer]}. El mundo se conserva.")
            return false
        }
        if (!player.teleport(target)) {
            sender.sendMessage("No se pudo completar el teletransporte. El mundo se conserva para revision.")
            return false
        }
        sender.sendMessage("Teletransportado a ${layerNames[layer]} de la prueba ${review.code}, cerca de 0,0.")
        return true
    }

    fun cleanupReviewWorlds(sender: CommandSender): Boolean {
        val review = readReviewRun(sender) ?: return false
        var removed = 0
        val remaining = review.worlds.toMutableMap()
        for ((layer, name) in review.worlds) {
            val folder = File(plugin.server.worldContainer, name)
            try {
                if (!isExpectedReviewName(review, layer, name)) {
                    sender.sendMessage("Se rechazo la limpieza insegura de $name; no se modifico.")
                    continue
                }
                if (Files.notExists(folder.toPath())) {
                    remaining.remove(layer)
                    removed++
                    continue
                }
                if (!Files.exists(folder.toPath())) {
                    sender.sendMessage("No se pudo comprobar el estado de $name; se conserva el registro.")
                    continue
                }
                if (!isOwnedReviewFolder(folder, review, layer, name)) {
                    sender.sendMessage("Se rechazo la limpieza insegura de $name; no se modifico.")
                    continue
                }
                val world = Bukkit.getWorld(name)
                if (world != null && !Bukkit.unloadWorld(world, false)) {
                    sender.sendMessage("No se pudo descargar $name. Sal del mundo y vuelve a intentar /aerotest cleanup.")
                    continue
                }
                if (!isOwnedReviewFolder(folder, review, layer, name)) {
                    sender.sendMessage("El marcador de $name cambio durante la limpieza; se conserva el mundo.")
                    continue
                }
                if (folder.exists() && !folder.deleteRecursively()) {
                    sender.sendMessage("No se pudo eliminar $name; se conserva el registro para volver a intentar.")
                    continue
                }
                remaining.remove(layer)
                removed++
            } catch (exception: Exception) {
                plugin.logger.severe("No se pudo eliminar el mundo de revision $name: ${exception.message}")
                sender.sendMessage("Error al limpiar $name: ${exception.message ?: exception.javaClass.simpleName}")
            }
        }
        if (remaining.isEmpty()) {
            if (!reviewManifestFile.delete() && reviewManifestFile.exists()) {
                sender.sendMessage("Los mundos se eliminaron, pero no se pudo eliminar ${reviewManifestFile.name}.")
            } else {
                sender.sendMessage("Limpieza completada: $removed mundos de revision eliminados.")
            }
        } else {
            try {
                saveReviewRun(review.copy(worlds = remaining))
                sender.sendMessage("Se eliminaron $removed mundos; ${remaining.size} se conservan para reintentar la limpieza.")
            } catch (exception: Exception) {
                plugin.logger.severe("No se pudo actualizar el manifiesto de revision: ${exception.message}")
                sender.sendMessage("No se pudo actualizar el manifiesto de revision: ${exception.message}")
            }
        }
        return true
    }

    fun shutdown() {
        val run = activeRun ?: return
        run.aborted = true
        run.checks += AeroTestCheck("Run interrupted", AeroTestStatus.FAIL, "El plugin se desactivo antes de completar la prueba.")
        cleanupCurrentWorld(run)
        run.finished = true
        writeReport(run)
        activeRun = null
    }

    private fun runNextChunk(run: TestRun) {
        if (run.finished || activeRun !== run) return
        val layer = run.stage / 2
        val reverse = run.stage % 2 == 1
        val order = if (reverse) chunkOrder.asReversed() else chunkOrder

        if (run.currentWorld == null) {
            try {
                if (!createTestWorld(run, layer, reverse)) {
                    finishWithFailure(run, "World creation", "No se pudo crear el mundo temporal de ${layerNames[layer]}.")
                    return
                }
            } catch (exception: Exception) {
                plugin.logger.severe("AeroRuins test ${run.code} fallo al crear mundo temporal: ${exception.message}")
                finishWithFailure(
                    run,
                    "World creation",
                    "${layerNames[layer]}: ${exception.javaClass.simpleName}: ${exception.message ?: "sin detalle"}",
                    exception
                )
                return
            }
        }

        if (run.chunkIndex >= order.size) {
            completePass(run, layer, reverse)
            if (reverse) {
                cleanupCurrentWorld(run)
            } else if (!retainCurrentWorldForReview(run, layer)) {
                finishWithFailure(run, "Review-world retention", "No se pudo guardar el mundo ${layerNames[layer]} para inspeccion.")
                return
            }
            run.stage++
            run.chunkIndex = 0
            run.currentChunks = mutableMapOf()
            if (run.stage >= 8) {
                completeRun(run)
                return
            }
            scheduleNext(run)
            return
        }

        val (chunkX, chunkZ) = order[run.chunkIndex++]
        try {
            val world = checkNotNull(run.currentWorld)
            val existed = world.isChunkGenerated(chunkX, chunkZ)
            val started = System.nanoTime()
            world.getChunkAt(chunkX, chunkZ)
            val elapsed = System.nanoTime() - started
            run.currentChunks[chunkX to chunkZ] = sampleChunk(world, layer, chunkX, chunkZ, elapsed, !existed)
            if (run.currentChunks.size % 3 == 0) {
                run.sender.sendMessage("${layerNames[layer]} ${if (reverse) "orden inverso" else "orden base"}: ${run.currentChunks.size}/9 chunks.")
            }
            scheduleNext(run)
        } catch (exception: Exception) {
            plugin.logger.severe("AeroRuins test ${run.code} fallo al generar chunk $chunkX,$chunkZ: ${exception.message}")
            finishWithFailure(
                run,
                "Chunk generation",
                "${layerNames[layer]} chunk ($chunkX,$chunkZ): ${exception.javaClass.simpleName}: ${exception.message ?: "sin detalle"}",
                exception
            )
        }
    }

    private fun scheduleNext(run: TestRun) {
        Bukkit.getScheduler().runTaskLater(plugin, Runnable { runNextChunk(run) }, 1L)
    }

    private fun createTestWorld(run: TestRun, layer: Int, reverse: Boolean): Boolean {
        val order = if (reverse) "reverse" else "forward"
        val name = "aerotest_${run.token}_${order}_${layerNames[layer].lowercase()}"
        val folder = File(plugin.server.worldContainer, name)
        if (folder.exists() || Bukkit.getWorld(name) != null) {
            run.checks += AeroTestCheck("Temporary world isolation", AeroTestStatus.FAIL, "Refusing to overwrite an existing path: $name")
            return false
        }
        val generator: ChunkGenerator = if (layer == 0) AeroGenerator() else VeilGenerator(layer)
        val biomeProvider: BiomeProvider = if (layer == 0) AeroBiomeProvider() else VeilBiomeProvider(layer)
        val creator = WorldCreator(name)
            .seed(run.seed)
            .generator(generator)
            .biomeProvider(biomeProvider)
            .generateStructures(layer == 0)
        val world = creator.createWorld() ?: return false

        run.generatedWorlds += name
        run.currentWorld = world
        world.isAutoSave = false
        val marker = File(folder, ".aeroruins-test-owner")
        Files.writeString(marker.toPath(), run.token)
        val generatorMatches = if (layer == 0) world.generator is AeroGenerator
        else (world.generator as? VeilGenerator)?.layer == layer
        run.checks += AeroTestCheck(
            "${layerNames[layer]} generator registration",
            if (generatorMatches) AeroTestStatus.PASS else AeroTestStatus.FAIL,
            "Expected ${if (layer == 0) "AeroGenerator" else "VeilGenerator($layer)"}; found ${world.generator?.javaClass?.simpleName ?: "none"}."
        )
        return true
    }

    private fun sampleChunk(
        world: World,
        layer: Int,
        chunkX: Int,
        chunkZ: Int,
        generationNanos: Long,
        newlyGenerated: Boolean
    ): ChunkSample {
        val biomeIds = linkedSetOf<String>()
        val materialIds = linkedSetOf<String>()
        var fingerprint = -0x340d631b7bdddcdbL
        var blockSamples = 0
        var solidFloorSamples = 0
        var floorSampleCount = 0
        var bedrockFailures = 0
        var surfaceMin = Int.MAX_VALUE
        var surfaceMax = Int.MIN_VALUE
        val samplePositions = listOf(0, 5, 10, 15)
        val sampleYs = if (layer == 0) {
            listOf(world.minHeight, SEA_LEVEL, world.maxHeight - 1)
        } else {
            val floor = Veil.floorOf(layer, world.seed, Site(chunkX * 16 + 8, chunkZ * 16 + 8, 24))
            val ceiling = when (layer) {
                1 -> DERMIS_TOP
                2 -> HOSP_C
                else -> MUSCLE_C
            }
            listOf(world.minHeight, floor, floor + 1, ceiling, ceiling + 1, world.maxHeight - 1)
        }.distinct().filter { it in world.minHeight until world.maxHeight }

        for (localX in samplePositions) for (localZ in samplePositions) {
            val x = chunkX * 16 + localX
            val z = chunkZ * 16 + localZ
            val floorY = if (layer == 0) world.getHighestBlockYAt(x, z) else Veil.floorOf(layer, world.seed, Site(x, z, 24))
            if (layer == 0) {
                surfaceMin = minOf(surfaceMin, floorY)
                surfaceMax = maxOf(surfaceMax, floorY)
            }
            val floorMaterial = world.getBlockAt(x, floorY, z).type
            if (floorMaterial.isSolid) solidFloorSamples++
            floorSampleCount++

            val bedrock = world.getBlockAt(x, world.minHeight, z).type
            if (bedrock != org.bukkit.Material.BEDROCK) bedrockFailures++
            fingerprint = hash(fingerprint, "floor:$floorMaterial")
            for (y in sampleYs) {
                val material = world.getBlockAt(x, y, z).type
                materialIds += material.key.toString()
                fingerprint = hash(fingerprint, "$x,$y,$z:${material.key}")
                blockSamples++
            }
            val biomeY = floorY.coerceIn(world.minHeight, world.maxHeight - 1)
            val biome = world.getBiome(x, biomeY, z).key.toString()
            biomeIds += biome
            fingerprint = hash(fingerprint, "biome:$biome")
        }

        return ChunkSample(
            fingerprint,
            biomeIds,
            materialIds,
            blockSamples,
            solidFloorSamples,
            floorSampleCount,
            bedrockFailures,
            surfaceMin.takeUnless { it == Int.MAX_VALUE },
            surfaceMax.takeUnless { it == Int.MIN_VALUE },
            generationNanos,
            newlyGenerated
        )
    }

    private fun hash(previous: Long, value: String): Long {
        var result = previous
        for (char in value) result = (result xor char.code.toLong()) * 0x100000001b3L
        return result
    }

    private fun completePass(run: TestRun, layer: Int, reverse: Boolean) {
        val result = PassResult(run.currentChunks.toMap())
        run.accumulators[layer] = run.accumulators.getValue(layer).withPass(reverse, result)
        val label = "${layerNames[layer]} ${if (reverse) "reverse" else "forward"}"
        run.checks += AeroTestCheck("$label chunks", if (result.chunks.size == 9) AeroTestStatus.PASS else AeroTestStatus.FAIL, "${result.chunks.size}/9 chunk samples completed.")
    }

    private fun completeRun(run: TestRun) {
        for (layer in 0..3) {
            val stats = run.accumulators.getValue(layer)
            val first = stats.firstPass
            val second = stats.secondPass
            if (first == null || second == null) {
                run.checks += AeroTestCheck("${layerNames[layer]} order repeatability", AeroTestStatus.FAIL, "One or both generation-order passes are missing.")
                continue
            }
            val sharedKeys = first.chunks.keys intersect second.chunks.keys
            val matches = sharedKeys.count { first.chunks[it]?.fingerprint == second.chunks[it]?.fingerprint }
            val mismatched = sharedKeys.filter { first.chunks[it]?.fingerprint != second.chunks[it]?.fingerprint }
                .sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
                .take(9)
            val mismatchDetails = if (mismatched.isEmpty()) "no mismatches" else
                "mismatched chunks: " + mismatched.joinToString { "(${it.first},${it.second})" }
            run.checks += AeroTestCheck(
                "${layerNames[layer]} order repeatability",
                if (matches == 9) AeroTestStatus.PASS else AeroTestStatus.FAIL,
                "$matches/${sharedKeys.size} sampled chunks have identical block/biome fingerprints in forward and reverse order. $mismatchDetails."
            )
            val allSamples = first.chunks.values + second.chunks.values
            val bedrockMisses = allSamples.sumOf { it.bedrockFailures }
            run.checks += AeroTestCheck(
                "${layerNames[layer]} bedrock boundary",
                if (bedrockMisses == 0) AeroTestStatus.PASS else AeroTestStatus.FAIL,
                "$bedrockMisses missing bedrock samples at world minimum Y."
            )
            val floorCount = allSamples.sumOf { it.floorSampleCount }
            val solidCount = allSamples.sumOf { it.solidFloorSamples }
            val minimumSolidRatio = if (layer == 0) 0.25 else 0.75
            val ratio = if (floorCount == 0) 0.0 else solidCount.toDouble() / floorCount
            run.checks += AeroTestCheck(
                "${layerNames[layer]} floor samples",
                if (ratio >= minimumSolidRatio) AeroTestStatus.PASS else AeroTestStatus.FAIL,
                "${"%.1f".format(ratio * 100)}% of sampled floor positions are solid; expected at least ${minimumSolidRatio * 100}%."
            )
            val biomeCount = allSamples.flatMap { it.biomeIds }.toSet().size
            run.checks += AeroTestCheck(
                "${layerNames[layer]} biome provider",
                if (biomeCount > 0) AeroTestStatus.PASS else AeroTestStatus.FAIL,
                "$biomeCount distinct biome IDs observed across the sampled chunks."
            )
        }

        val layerStats = (0..3).map { layer -> aggregate(run.accumulators.getValue(layer)) }
        val totalGenerationNanos = layerStats.sumOf { it.generationNanos }
        val generatedChunkCount = layerStats.sumOf { it.newlyGeneratedChunks }
        run.checks += AeroTestCheck(
            "Temporary-world cleanup",
            if (run.generatedWorlds.isEmpty()) AeroTestStatus.PASS else AeroTestStatus.FAIL,
            "Reverse-order worlds are removed; the forward-order review worlds remain isolated until /aerotest cleanup."
        )
        run.checks += AeroTestCheck(
            "Manual review worlds",
            if (run.reviewWorlds.size == layerNames.size) AeroTestStatus.PASS else AeroTestStatus.FAIL,
            run.reviewWorlds.entries.sortedBy { it.key }.joinToString { (layer, _) ->
                "/aerotest tp ${layerCommands[layer]}"
            }.ifEmpty { "No review worlds were retained." }
        )
        writeReport(run, totalGenerationNanos, layerStats)
        plugin.logger.info("AeroRuins test ${run.code} completed: ${run.checks.count { it.status == AeroTestStatus.PASS }} passed, ${run.checks.count { it.status == AeroTestStatus.FAIL }} failed, $generatedChunkCount newly generated chunks.")
        run.reviewWorlds.keys.sorted().forEach { layer ->
            run.sender.sendMessage("Revision visual ${layerNames[layer]}: /aerotest tp ${layerCommands[layer]}")
        }
        run.sender.sendMessage("Al terminar la inspeccion, usa /aerotest cleanup para eliminar los mundos aislados.")
        run.finished = true
        activeRun = null
    }

    private fun aggregate(accumulator: LayerAccumulator): AeroTestLayerStats {
        val passes = listOfNotNull(accumulator.firstPass, accumulator.secondPass)
        val chunks = passes.flatMap { it.chunks.values }
        val first = accumulator.firstPass?.chunks.orEmpty()
        val second = accumulator.secondPass?.chunks.orEmpty()
        val comparisons = first.keys intersect second.keys
        val matches = comparisons.count { first[it]?.fingerprint == second[it]?.fingerprint }
        val surfaceYs = chunks.flatMap { listOfNotNull(it.surfaceMin, it.surfaceMax) }
        return AeroTestLayerStats(
            layerNames[accumulator.layer],
            chunks.size,
            chunks.count { it.newlyGenerated },
            chunks.sumOf { it.blockSamples },
            chunks.sumOf { it.solidFloorSamples },
            chunks.sumOf { it.floorSampleCount },
            chunks.sumOf { it.bedrockFailures },
            surfaceYs.minOrNull(),
            surfaceYs.maxOrNull(),
            chunks.flatMap { it.biomeIds }.toSet(),
            chunks.flatMap { it.materialIds }.toSet(),
            chunks.sumOf { it.generationNanos },
            matches,
            comparisons.size
        )
    }

    private fun finishWithFailure(run: TestRun, checkName: String, details: String, exception: Throwable? = null) {
        if (run.finished) return
        run.exception = exception?.let {
            val stackTrace = StringWriter().also { writer -> it.printStackTrace(PrintWriter(writer)) }.toString()
            AeroTestException(
                it.javaClass.name,
                it.message ?: "No exception message",
                "$checkName: $details",
                stackTrace
            )
        }
        run.checks += AeroTestCheck(checkName, AeroTestStatus.FAIL, details)
        if (run.currentWorld != null && run.stage < 8) {
            val layer = run.stage / 2
            val reverse = run.stage % 2 == 1
            run.accumulators[layer] = run.accumulators.getValue(layer).withPass(
                reverse,
                PassResult(run.currentChunks.toMap(), details)
            )
            run.checks += AeroTestCheck(
                "${layerNames[layer]} ${if (reverse) "reverse" else "forward"} chunks",
                AeroTestStatus.FAIL,
                "Only ${run.currentChunks.size}/9 chunks completed before the run stopped."
            )
        }
        cleanupCurrentWorld(run)
        val layerStats = (0..3).map { aggregate(run.accumulators.getValue(it)) }
        val totalGenerationNanos = layerStats.sumOf { it.generationNanos }
        run.finished = true
        writeReport(run, totalGenerationNanos, layerStats)
        activeRun = null
        run.sender.sendMessage("AeroRuins test ${run.code} termino con error. Informe: plugins/AeroRuins/reports/")
    }

    private fun retainCurrentWorldForReview(run: TestRun, layer: Int): Boolean {
        val world = run.currentWorld ?: return false
        return try {
            world.isAutoSave = true
            world.save()
            run.reviewWorlds[layer] = world.name
            saveReviewRun(ReviewRun(run.token, run.code, run.seed, run.reviewWorlds.toMap()))
            run.generatedWorlds.remove(world.name)
            run.currentWorld = null
            true
        } catch (exception: Exception) {
            run.reviewWorlds.remove(layer)
            world.isAutoSave = false
            plugin.logger.severe("No se pudo conservar el mundo de revision ${world.name}: ${exception.message}")
            false
        }
    }

    private fun reviewLocation(world: World, layer: Int): Location? {
        val sampleCoordinates = (-16..15 step 5).toMutableList().apply { add(15) }.distinct()
        val candidates = sampleCoordinates.flatMap { x -> sampleCoordinates.map { z -> x to z } }
            .sortedBy { (x, z) -> x.toLong() * x + z.toLong() * z }

        for ((x, z) in candidates) {
            val surfaceY = if (layer == 0) world.getHighestBlockYAt(x, z)
            else Veil.floorOf(layer, world.seed, Site(x, z, 24))
            val lowestY = maxOf(world.minHeight + 1, surfaceY - 5)
            for (y in surfaceY downTo lowestY) {
                val floor = world.getBlockAt(x, y, z)
                if (!floor.type.isSolid || floor.type.isAir || floor.isLiquid) continue
                if (!world.getBlockAt(x, y + 1, z).isPassable ||
                    !world.getBlockAt(x, y + 2, z).isPassable
                ) continue
                return Location(world, x + 0.5, y + 1.0, z + 0.5)
            }
        }
        return null
    }

    private fun loadReviewWorld(
        review: ReviewRun,
        layer: Int,
        name: String,
        sender: CommandSender
    ): World? {
        val folder = File(plugin.server.worldContainer, name)
        if (!isOwnedReviewFolder(folder, review, layer, name)) {
            sender.sendMessage("El mundo de revision $name no existe o no coincide con su marcador de propiedad.")
            return null
        }
        val world = Bukkit.getWorld(name) ?: try {
            val generator: ChunkGenerator = if (layer == 0) AeroGenerator() else VeilGenerator(layer)
            val biomeProvider: BiomeProvider = if (layer == 0) AeroBiomeProvider() else VeilBiomeProvider(layer)
            WorldCreator(name)
                .seed(review.seed)
                .generator(generator)
                .biomeProvider(biomeProvider)
                .generateStructures(layer == 0)
                .createWorld()
        } catch (exception: Exception) {
            plugin.logger.severe("No se pudo cargar el mundo de revision $name: ${exception.message}")
            sender.sendMessage("No se pudo cargar $name: ${exception.message ?: exception.javaClass.simpleName}")
            null
        } ?: run {
            sender.sendMessage("No se pudo cargar el mundo de revision $name.")
            return null
        }
        if (world.seed != review.seed) {
            sender.sendMessage("La semilla de $name no coincide con el informe; no se teletransporto.")
            return null
        }
        world.isAutoSave = true
        return world
    }

    private fun isOwnedReviewFolder(folder: File, review: ReviewRun, layer: Int, name: String): Boolean {
        if (!isExpectedReviewName(review, layer, name)) return false
        val worldContainer = plugin.server.worldContainer.canonicalFile
        val canonicalFolder = folder.canonicalFile
        if (canonicalFolder.parentFile != worldContainer) return false
        val marker = File(canonicalFolder, ".aeroruins-test-owner")
        return marker.isFile && Files.readString(marker.toPath()) == review.token
    }

    private fun isExpectedReviewName(review: ReviewRun, layer: Int, name: String): Boolean {
        if (layer !in layerNames.indices || !review.token.matches(Regex("[0-9a-f]{32}"))) return false
        return name == "aerotest_${review.token}_forward_${layerNames[layer].lowercase()}"
    }

    private fun readReviewRun(sender: CommandSender): ReviewRun? {
        if (!reviewManifestFile.isFile) {
            sender.sendMessage("No hay mundos de revision guardados. Ejecuta /aerotest [semilla] primero.")
            return null
        }
        return try {
            val config = YamlConfiguration.loadConfiguration(reviewManifestFile)
            val token = config.getString("token") ?: error("review token is missing")
            val code = config.getString("code") ?: error("report code is missing")
            val seed = config.getLong("seed")
            require(token.matches(Regex("[0-9a-f]{32}"))) { "invalid review token" }
            val worlds = (0..3).mapNotNull { layer ->
                config.getString("worlds.$layer")?.let { layer to it }
            }.toMap()
            ReviewRun(token, code, seed, worlds)
        } catch (exception: Exception) {
            plugin.logger.severe("No se pudo leer el manifiesto de revision: ${exception.message}")
            sender.sendMessage("No se pudo validar el registro de mundos de revision: ${exception.message}")
            null
        }
    }

    private fun saveReviewRun(review: ReviewRun) {
        val config = YamlConfiguration()
        config.set("token", review.token)
        config.set("code", review.code)
        config.set("seed", review.seed)
        review.worlds.forEach { (layer, name) -> config.set("worlds.$layer", name) }
        if (!plugin.dataFolder.exists() && !plugin.dataFolder.mkdirs()) {
            error("Could not create plugin data folder ${plugin.dataFolder.absolutePath}")
        }
        config.save(reviewManifestFile)
    }

    private fun cleanupCurrentWorld(run: TestRun) {
        val world = run.currentWorld
        if (world != null) {
            if (!Bukkit.unloadWorld(world, false)) {
                run.checks += AeroTestCheck("Temporary-world cleanup", AeroTestStatus.FAIL, "Bukkit no pudo descargar ${world.name}; su carpeta se conserva.")
                run.currentWorld = null
                return
            }
            run.currentWorld = null
        }
        val remaining = run.generatedWorlds.toList()
        for (name in remaining) {
            try {
                val folder = File(plugin.server.worldContainer, name)
                val marker = File(folder, ".aeroruins-test-owner")
                val safeName = name.startsWith("aerotest_${run.token}_")
                val safeParent = folder.canonicalFile.parentFile == plugin.server.worldContainer.canonicalFile
                if (!safeName || !safeParent || Bukkit.getWorld(name) != null || !marker.isFile || Files.readString(marker.toPath()) != run.token) {
                    run.checks += AeroTestCheck("Temporary-world cleanup", AeroTestStatus.FAIL, "Refused unsafe cleanup of $name; folder was left untouched.")
                    continue
                }
                if (!folder.deleteRecursively()) {
                    run.checks += AeroTestCheck("Temporary-world cleanup", AeroTestStatus.FAIL, "Could not delete test-owned folder $name.")
                    continue
                }
                run.generatedWorlds.remove(name)
            } catch (exception: Exception) {
                run.checks += AeroTestCheck("Temporary-world cleanup", AeroTestStatus.FAIL, "Could not safely remove $name: ${exception.message ?: exception.javaClass.simpleName}")
            }
        }
    }

    private fun writeReport(run: TestRun, totalGenerationNanos: Long = 0L, layers: List<AeroTestLayerStats> = emptyList()) {
        val report = AeroTestReport(
            code = run.code,
            seed = run.seed,
            startedAt = run.startedAt,
            finishedAt = Instant.now(),
            serverVersion = plugin.server.version,
            javaVersion = System.getProperty("java.version") ?: "unknown",
            pluginVersion = plugin.pluginMeta.version,
            totalGenerationNanos = totalGenerationNanos,
            checks = run.checks.toList(),
            layers = layers,
            minecraftVersion = Bukkit.getMinecraftVersion(),
            expectedChecks = layerNames.size * 8 + 2,
            aborted = run.aborted,
            exception = run.exception,
            reviewTargets = run.reviewWorlds.entries.sortedBy { it.key }.map { (layer, worldName) ->
                AeroTestReviewTarget(
                    layerNames[layer],
                    "/aerotest tp ${layerCommands[layer]}",
                    worldName,
                    "center near block coordinates 0,0"
                )
            }
        )
        try {
            val directory = File(plugin.dataFolder, "reports")
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("Could not create report directory: ${directory.absolutePath}")
            }
            val file = File(directory, "aeroruins-test-${run.code.lowercase()}.html")
            Files.writeString(file.toPath(), AeroTestHtml.render(report))
            run.sender.sendMessage("Informe AeroRuins: ${file.absolutePath}")
            run.sender.sendMessage("Resultado: ${run.checks.count { it.status == AeroTestStatus.PASS }} PASS, ${run.checks.count { it.status == AeroTestStatus.FAIL }} FAIL, ${run.checks.count { it.status == AeroTestStatus.WARN }} WARN.")
        } catch (exception: Exception) {
            plugin.logger.severe("No se pudo escribir el informe ${run.code}: ${exception.message}")
            run.sender.sendMessage("No se pudo escribir el informe HTML: ${exception.message ?: exception.javaClass.simpleName}")
        }
    }
}
