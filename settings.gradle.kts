pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
        maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.1"
}

rootProject.name = "gravity-tech"

// Everything the mod does, written once. None of these projects has Minecraft, AE2 or another mod on its classpath, so the
// compiler refuses code that depends on one of their versions. Lowest first, each on top of the ones before it.
val shared = listOf("bridge", "corelib", "twinstar-api", "twinstar-core", "twinstar", "multiblock", "gvt")
include("shared")
(shared + "check").forEach {
    include("shared:$it")
    project(":shared:$it").buildFileName = "../module.gradle.kts"
}

// The only code that knows a version: it fills in what shared/bridge asks for. Each tree is one set of sources, src/, whose small
// differences between versions are written as //? comments.
include("bridge")
stonecutter {
    create("bridge:modern") {
        version("1.20.1").buildscript = "build.forge.gradle.kts"
        versions("1.21.1", "26.1.2", "26.4.1").buildscript = "build.neoforge.gradle.kts"
        vcsVersion = "1.21.1"
    }
    create("bridge:legacy") {
        versions("1.7.10", "1.12.2")
        vcsVersion = "1.12.2"
    }
}
