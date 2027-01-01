plugins {
    id("com.gradleup.shadow")
}

// Every package the plugin shades is relocated here and nowhere else. Adapter modules apply this
// same convention, so their references land where the plugin put the classes.
val prefix = "com.minecraftcitiesnetwork.vanish.libraries"

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    listOf(
        "com.minecraftcitiesnetwork.pluginInfrastructure",
        "org.spongepowered",
        // Configurate depends on it, and so does Paper's Adventure: an unrelocated copy can clash.
        "net.kyori.option",
        "io.leangen.geantyref",
        "org.yaml",
        "org.apache.ibatis",
        // Cloud is shaded; another plugin may ship a different version.
        "org.incendo.cloud",
    ).forEach {
        relocate(it, "$prefix.$it")
    }
}
