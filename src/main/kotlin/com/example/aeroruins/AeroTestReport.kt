package com.example.aeroruins

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class AeroTestStatus { PASS, FAIL, WARN }

internal data class AeroTestCheck(
    val name: String,
    val status: AeroTestStatus,
    val details: String
)

internal data class AeroTestLayerStats(
    val layer: String,
    val sampledChunks: Int,
    val newlyGeneratedChunks: Int,
    val blockSamples: Int,
    val solidFloorSamples: Int,
    val floorSampleCount: Int,
    val bedrockFailures: Int,
    val minimumSurfaceY: Int?,
    val maximumSurfaceY: Int?,
    val biomes: Set<String>,
    val materials: Set<String>,
    val generationNanos: Long,
    val orderMatches: Int,
    val orderComparisons: Int
)

internal data class AeroTestException(
    val type: String,
    val message: String,
    val location: String,
    val stack: String
)

internal data class AeroTestReviewTarget(
    val layer: String,
    val command: String,
    val world: String,
    val coordinates: String
)

internal data class AeroTestReport(
    val code: String,
    val seed: Long,
    val startedAt: Instant,
    val finishedAt: Instant,
    val serverVersion: String,
    val javaVersion: String,
    val pluginVersion: String,
    val totalGenerationNanos: Long,
    val checks: List<AeroTestCheck>,
    val layers: List<AeroTestLayerStats>,
    val minecraftVersion: String = serverVersion,
    val expectedChecks: Int = checks.size,
    val aborted: Boolean = false,
    val exception: AeroTestException? = null,
    val reviewTargets: List<AeroTestReviewTarget> = emptyList()
)

internal object AeroTestHtml {
    private const val TEMPLATE_RESOURCE = "/aerotest-report-template.html"
    private const val DATA_MARKER = "__DATA__"
    private val timestamp = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC)

    fun render(report: AeroTestReport): String {
        val template = checkNotNull(AeroTestHtml::class.java.getResourceAsStream(TEMPLATE_RESOURCE)) {
            "Missing bundled HTML report template: $TEMPLATE_RESOURCE"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }
        check(template.windowed(DATA_MARKER.length).count { it == DATA_MARKER } == 1) {
            "HTML report template must contain exactly one $DATA_MARKER marker."
        }
        return template.replace(DATA_MARKER, serialize(report))
    }

    private fun serialize(report: AeroTestReport): String {
        val passed = report.checks.count { it.status == AeroTestStatus.PASS }
        val failed = report.checks.count { it.status == AeroTestStatus.FAIL }
        val warned = report.checks.count { it.status == AeroTestStatus.WARN }
        val elapsedMillis = (report.finishedAt.toEpochMilli() - report.startedAt.toEpochMilli()).coerceAtLeast(0)
        val overview = listOf(
            "AeroRuins" to report.pluginVersion,
            "Minecraft" to report.minecraftVersion,
            "Server build" to report.serverVersion,
            "Java" to report.javaVersion,
            "Started (UTC)" to timestamp.format(report.startedAt),
            "Finished (UTC)" to timestamp.format(report.finishedAt),
            "Seed" to report.seed.toString()
        )
        val diagnostics = listOf(
            "Checks" to "$passed passed / $failed failed / $warned warnings",
            "Chunk samples" to report.layers.sumOf { it.sampledChunks }.toString(),
            "Measured chunk request time" to formatMillis(report.totalGenerationNanos),
            "End-to-end duration" to "$elapsedMillis ms"
        )
        val layerColumns = listOf(
            "Layer",
            "Chunks sampled",
            "Newly generated",
            "Block samples",
            "Solid floor",
            "Bedrock misses",
            "Surface Y range",
            "Biomes",
            "Materials",
            "Chunk request time",
            "Order repeatability"
        )
        val layerRows = report.layers.map { layer ->
            listOf(
                layer.layer,
                layer.sampledChunks.toString(),
                layer.newlyGeneratedChunks.toString(),
                layer.blockSamples.toString(),
                "${layer.solidFloorSamples}/${layer.floorSampleCount}",
                layer.bedrockFailures.toString(),
                "${layer.minimumSurfaceY?.toString() ?: "—"} .. ${layer.maximumSurfaceY?.toString() ?: "—"}",
                layer.biomes.size.toString(),
                layer.materials.size.toString(),
                formatMillis(layer.generationNanos),
                "${layer.orderMatches}/${layer.orderComparisons}"
            )
        }
        val checks = report.checks.joinToString(prefix = "[", postfix = "]", separator = ",") { check ->
            """{"name":${jsonString(check.name)},"status":${jsonString(check.status.name)},"detail":${jsonString(check.details)}}"""
        }
        val biomes = report.layers.map { layer ->
            layer.layer to layer.biomes.sorted().joinToString().ifEmpty { "No biome samples" }
        }
        val reviewTargets = report.reviewTargets.joinToString(prefix = "[", postfix = "]", separator = ",") { target ->
            """{"layer":${jsonString(target.layer)},"command":${jsonString(target.command)},"world":${jsonString(target.world)},"coordinates":${jsonString(target.coordinates)}}"""
        }
        val exception = report.exception?.let {
            """{"type":${jsonString(it.type)},"message":${jsonString(it.message)},"location":${jsonString(it.location)},"stack":${jsonString(it.stack)}}"""
        } ?: "null"

        return buildString {
            append('{')
            appendField("code", report.code)
            appendField("seed", report.seed.toString())
            appendPairArray("overview", overview)
            appendPairArray("diagnostics", diagnostics)
            appendPropertyPrefix("checks").append(checks)
            appendStringArray("layerCols", layerColumns)
            appendStringRows("layers", layerRows)
            appendPairArray("biomes", biomes)
            appendField(
                "footer",
                "Report ${report.code} · AeroRuins diagnostic format v2 · Chunk request time includes loading and generation when needed. Automated sampling does not replace fresh-world visual inspection."
            )
            append(",\"expectedChecks\":").append(report.expectedChecks.coerceAtLeast(0))
            append(",\"aborted\":").append(report.aborted)
            append(",\"exception\":").append(exception)
            append(",\"reviewTargets\":").append(reviewTargets)
            append('}')
        }
    }

    private fun StringBuilder.appendField(name: String, value: String): StringBuilder =
        appendPropertyPrefix(name).append(jsonString(value))

    private fun StringBuilder.appendPairArray(name: String, values: List<Pair<String, String>>): StringBuilder {
        appendPropertyPrefix(name)
        return append(values.joinToString(prefix = "[", postfix = "]", separator = ",") { (key, value) ->
            "[${jsonString(key)},${jsonString(value)}]"
        })
    }

    private fun StringBuilder.appendStringArray(name: String, values: List<String>): StringBuilder {
        appendPropertyPrefix(name)
        return append(values.joinToString(prefix = "[", postfix = "]", separator = ",", transform = ::jsonString))
    }

    private fun StringBuilder.appendStringRows(name: String, rows: List<List<String>>): StringBuilder {
        appendPropertyPrefix(name)
        return append(rows.joinToString(prefix = "[", postfix = "]", separator = ",") { row ->
            row.joinToString(prefix = "[", postfix = "]", separator = ",", transform = ::jsonString)
        })
    }

    private fun StringBuilder.appendPropertyPrefix(name: String): StringBuilder {
        if (last() != '{') append(',')
        return append(jsonString(name)).append(':')
    }

    private fun jsonString(value: String): String = buildString(value.length + 2) {
        append('"')
        for (char in value) {
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20 || char == '<' || char == '>' || char == '&' ||
                        char == '\u2028' || char == '\u2029' || char.code in 0xD800..0xDFFF
                    ) {
                        append("\\u").append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
        append('"')
    }

    private fun formatMillis(nanos: Long): String = String.format(Locale.ROOT, "%.2f ms", nanos / 1_000_000.0)
}
