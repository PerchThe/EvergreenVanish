plugins {
    `java-library`
    id("vanish-conventions")
    id("com.gradleup.shadow")
    id("vanish-shared-relocation")
    alias(libs.plugins.run.paper)
}

// The distributable is vanish-paper-<version>.jar; the module directory name says nothing to an operator.
base {
    archivesName = "EvergreenVanish"
}

dependencies {
    api(projects.api)
    implementation(projects.core)
    compileOnlyApi(libs.paper.api)
    // PacketEvents is a separate plugin on the server, so it is never shaded.
    compileOnly(libs.packetevents.spigot)
    implementation(libs.configurate.yaml)
    implementation(libs.plugin.infrastructure)
    implementation(libs.mybatis)
    implementation(libs.cloud.paper)
    // Paper provides SLF4J and sqlite-jdbc at runtime, so neither is shaded into the plugin jar.
    compileOnly(libs.sqlite.jdbc) {
        exclude(group = "org.slf4j")
    }
    testRuntimeOnly(libs.sqlite.jdbc) {
        exclude(group = "org.slf4j")
    }
    // compileOnly is not on the test runtime classpath; a test touching Adventure or Bukkit
    // types fails at discovery without this.
    testRuntimeOnly(libs.paper.api)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    test {
        // sqlite-jdbc loads a native library; Java 25 warns unless native access is granted.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    jar {
        archiveClassifier = "unshaded"
    }

    shadowJar {
        archiveClassifier = ""
        // Relocations live in vanish-shared-relocation.
        mergeServiceFiles()
    }

    processResources {
        val projectVersion = version
        inputs.property("version", projectVersion)
        filesMatching("paper-plugin.yml") {
            expand("version" to projectVersion)
        }
    }

    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        downloadPlugins {
            modrinth("packetevents", libs.versions.packetevents.modrinth.get())
        }
    }
}
