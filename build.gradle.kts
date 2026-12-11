import java.util.zip.ZipFile

plugins {
    kotlin("jvm") version "2.0.21"
}

group = "com.example"
version = "2.3.4"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}

val pluginJar = tasks.named<org.gradle.jvm.tasks.Jar>("jar")

tasks.register("verifyPluginArtifact") {
    group = "verification"
    description = "Checks that the distributable plugin JAR contains its required runtime resources."
    dependsOn(pluginJar)

    doLast {
        val artifact = pluginJar.get().archiveFile.get().asFile
        check(artifact.isFile) { "Plugin JAR was not created: ${artifact.absolutePath}" }

        ZipFile(artifact).use { zip ->
            val requiredEntries = listOf(
                "plugin.yml",
                "config.yml",
                "stronghold.schem",
                "19709.schem",
                "trial-chamber.schem",
                "aerotest-report-template.html"
            )
            val missingEntries = requiredEntries.filter { zip.getEntry(it) == null }
            check(missingEntries.isEmpty()) {
                "Plugin JAR is missing required resources: ${missingEntries.joinToString()}"
            }

            val descriptor = zip.getInputStream(zip.getEntry("plugin.yml"))
                .bufferedReader()
                .use { it.readText() }
            check("main: com.example.aeroruins.AeroPlugin" in descriptor) {
                "plugin.yml does not point to the AeroRuins plugin entry point."
            }
            check("api-version: '1.21.11'" in descriptor) {
                "plugin.yml does not declare the supported Paper API version."
            }
            check(Regex("(?m)^  aerotest:").containsMatchIn(descriptor)) {
                "plugin.yml does not register the /aerotest command."
            }
            check("permission: aeroruins.test" in descriptor) {
                "The /aerotest command is missing its operator permission."
            }
        }
    }
}

tasks.named("check") {
    dependsOn("verifyPluginArtifact")
}
