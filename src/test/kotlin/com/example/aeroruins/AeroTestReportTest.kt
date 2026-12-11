package com.example.aeroruins

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class AeroTestReportTest {
    @Test
    fun moonReportRendersDiagnosticsAndSafelyEmbedsUntrustedText() {
        val report = AeroTestReport(
            code = "AR-20261210-ABC12345<script>",
            seed = -77123L,
            startedAt = Instant.parse("2026-12-10T20:00:00Z"),
            finishedAt = Instant.parse("2026-12-10T20:00:05Z"),
            serverVersion = "Paper <test>",
            javaVersion = "21",
            pluginVersion = "2.3.3",
            totalGenerationNanos = 2_500_000L,
            checks = listOf(
                AeroTestCheck("Bedrock", AeroTestStatus.PASS, "0 failures"),
                AeroTestCheck("Biome <provider>", AeroTestStatus.FAIL, "Expected & got <none>")
            ),
            layers = listOf(
                AeroTestLayerStats(
                    layer = "Surface",
                    sampledChunks = 18,
                    newlyGeneratedChunks = 17,
                    blockSamples = 1440,
                    solidFloorSamples = 200,
                    floorSampleCount = 288,
                    bedrockFailures = 0,
                    minimumSurfaceY = 48,
                    maximumSurfaceY = 91,
                    biomes = setOf("aeroruins:blue_sky"),
                    materials = setOf("minecraft:grass_block"),
                    generationNanos = 2_500_000L,
                    orderMatches = 9,
                    orderComparisons = 9
                )
            ),
            minecraftVersion = "1.21.11",
            reviewTargets = listOf(
                AeroTestReviewTarget(
                    "Surface",
                    "/aerotest tp surface",
                    "aerotest_abc_forward_surface",
                    "center near block coordinates 0,0"
                )
            )
        )

        val html = AeroTestHtml.render(report)

        assertTrue(html.contains("MOON Landing System · AeroRuins"))
        assertTrue(html.contains("Flight diagnostics"))
        assertTrue(html.contains("Telemetry by layer"))
        assertTrue(html.contains("\"code\":\"AR-20261210-ABC12345\\u003cscript\\u003e\""))
        assertTrue(html.contains("\"Server build\",\"Paper \\u003ctest\\u003e\""))
        assertTrue(html.contains("\"detail\":\"Expected \\u0026 got \\u003cnone\\u003e\""))
        assertTrue(html.contains("\"status\":\"FAIL\""))
        assertTrue(
            html.contains("[\"Surface\",\"18\",\"17\",\"1440\",\"200/288\""),
            html.substringAfter("""id="mls-data" type="application/json">""").substringBefore("</script>")
        )
        assertTrue(html.contains("\"expectedChecks\":2"))
        assertTrue(html.contains("\"reviewTargets\":[{\"layer\":\"Surface\",\"command\":\"/aerotest tp surface\",\"world\":\"aerotest_abc_forward_surface\""))
        assertTrue(html.contains("Manual review — '+t.layer"))
        assertTrue(html.contains("/aerotest cleanup"))
        assertTrue(html.contains("Copy full report"))
        assertTrue(html.contains("Search logs"))
        assertTrue(html.contains("__DATA__").not())
        assertTrue(html.contains("</script>"))
        assertTrue(html.substringAfter("""id="mls-data" type="application/json">""")
            .substringBefore("</script>")
            .contains("\\u003cscript\\u003e"))
    }

    @Test
    fun moonReportIncludesExceptionAndInterruptedRunState() {
        val report = AeroTestReport(
            code = "AR-INTERRUPTED",
            seed = 77123L,
            startedAt = Instant.parse("2026-12-10T20:00:00Z"),
            finishedAt = Instant.parse("2026-12-10T20:00:05Z"),
            serverVersion = "Paper 1.21.11",
            javaVersion = "21",
            pluginVersion = "2.3.3",
            totalGenerationNanos = 0,
            checks = listOf(AeroTestCheck("Run interrupted", AeroTestStatus.FAIL, "Plugin disabled")),
            layers = emptyList(),
            aborted = true,
            exception = AeroTestException(
                "java.lang.IllegalStateException",
                "Unexpected <failure>",
                "Hypodermis chunk (-1,-1)",
                "java.lang.IllegalStateException: Unexpected <failure>\n\tat test()"
            )
        )

        val html = AeroTestHtml.render(report)
        val data = html.substringAfter("""id="mls-data" type="application/json">""").substringBefore("</script>")

        assertTrue(data.contains("\"aborted\":true"))
        assertTrue(data.contains("\"type\":\"java.lang.IllegalStateException\""))
        assertTrue(data.contains("\"location\":\"Hypodermis chunk (-1,-1)\""))
        assertTrue(data.contains("Unexpected \\u003cfailure\\u003e"))
        assertTrue(html.contains("Copy exception"))
    }
}
