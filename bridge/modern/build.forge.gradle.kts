plugins {
    `java-library`
    id("net.neoforged.moddev.legacyforge")
}

val minecraft = project.name

val shared = listOf("bridge", "corelib", "twinstar-api", "twinstar-core", "twinstar", "multiblock", "gvt")

version = property("mod_version") as String
group = property("mod_group_id") as String
base { archivesName = "${property("mod_id")}-mc$minecraft" }

java.toolchain.languageVersion = JavaLanguageVersion.of(property("java") as String)

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/repository/maven-public/") { content { includeGroup("org.spongepowered") } }
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
}


legacyForge { version = property("forge_version") as String }

dependencies {
    compileOnly(project(":shared:bridge")) { isTransitive = false }     // nothing above it: the bridge is the lowest layer
    compileOnly("org.jetbrains:annotations:24.1.0")
    compileOnly("org.spongepowered:mixin:0.8.5") { isTransitive = false }
    // only for the development runs
    modRuntimeOnly("maven.modrinth:ae2:${property("ae2_version")}")
    modRuntimeOnly("maven.modrinth:guideme:${property("guideme_version")}")
    modCompileOnly("maven.modrinth:ae2:${property("ae2_version")}")
    "modCompileOnly"("maven.modrinth:guideme:${property("guideme_version")}")     // the checks read its pages
    (findProperty("jade_version") as String?)?.let { if (findProperty("with") == "jade") modRuntimeOnly("maven.modrinth:jade:$it") }
    (findProperty("wtlib_version") as String?)?.let {
        modCompileOnly("maven.modrinth:applied-energistics-2-wireless-terminals:$it")
        if (findProperty("with") == "wtlib")        // and what it cannot do without
            listOf("applied-energistics-2-wireless-terminals:$it", "architectury-api:1MKTLiiG", "cloth-config:t8TXrZvZ", "curios:IPQlZkz1").forEach { mod -> modRuntimeOnly("maven.modrinth:$mod") }
    }
    listOf("jei", "emi").forEach { viewer -> (findProperty("${viewer}_version") as String?)?.let {
        modCompileOnly("maven.modrinth:$viewer:$it")
        if (findProperty("with") == viewer) modRuntimeOnly("maven.modrinth:$viewer:$it")      // -Pwith=jei to look at it in the game
    } }
}

// the entry point's annotation needs the mod's name as a constant; the bridge itself does not know whose it is
val modId = tasks.register("modId") {
    val id = project.property("mod_id") as String
    val name = project.property("mod_name") as String
    val out = layout.buildDirectory.dir("generated/modId")
    inputs.property("id", id)
    inputs.property("name", name)
    outputs.dir(out)
    doLast {
        out.get().file("com/lumina/bridge/ModId.java").asFile.apply { parentFile.mkdirs() }.writeText(
            "package com.lumina.bridge;\n\n/** From gradle.properties. */\npublic final class ModId {\n"
                + "    public static final String ID = \"$id\";\n    public static final String NAME = \"$name\";\n\n    private ModId() {\n    }\n}\n")
    }
}
sourceSets.main { java.srcDir(modId) }
apply(from = rootProject.file("bridge/content.gradle.kts"))

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

tasks.processResources {
    val values = listOf("mod_id", "mod_name", "mod_version").associateWith { project.property(it) as String }
    inputs.properties(values)
    filesMatching("META-INF/*mods.toml") { expand(values) }
    exclude("META-INF/neoforge.mods.toml")
}

tasks.jar {
    manifest.attributes("MixinConfigs" to "lumina_bridge.mixins.json")
    shared.forEach {
        dependsOn(":shared:$it:classes")
        from(project(":shared:$it").layout.buildDirectory.dir("classes/java/main"), project(":shared:$it").layout.buildDirectory.dir("resources/main"))
    }
}

// orders, saves, reloads and loops with the finished jar, on the Java this version of the game runs on
val newest = (44 + (property("java") as String).toInt()).toString()     // class file version
val engineCheck = tasks.register<JavaExec>("engineCheck") {
    group = "verification"
    dependsOn(":shared:check:classes")
    val finished = tasks.named<AbstractArchiveTask>("reobfJar").flatMap { it.archiveFile }
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
    classpath = files(finished, project(":shared:check").layout.buildDirectory.dir("classes/java/main"))
    mainClass = "com.lumina.bridge.key.EngineCheck"
    argumentProviders.add { listOf(finished.get().asFile.path, newest) }
}

// what goes through this version's bridge comes back as it was, with this version's own Minecraft
val bridgeCheckSources = sourceSets.create("bridgeCheck") {
    java.srcDir(rootProject.file("bridge/check/java"))
    resources.srcDir(rootProject.file("bridge/check/resources"))
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    // not the compile classpath: that has other versions of the logging libraries
    runtimeClasspath += sourceSets.main.get().runtimeClasspath + files(project(":shared:bridge").layout.buildDirectory.dir("classes/java/main"))
}
dependencies {
    // the order check asks the engine itself
    listOf("twinstar", "twinstar-api", "twinstar-core", "multiblock", "gvt").forEach { "bridgeCheckCompileOnly"(project(":shared:$it")) { isTransitive = false } }
}
val bridgeCheck = tasks.register<JavaExec>("bridgeCheck") {
    group = "verification"
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
    classpath = bridgeCheckSources.runtimeClasspath
    mainClass = "com.lumina.check.BridgeCheck"
    args(minecraft)
}
tasks.check { dependsOn(engineCheck, bridgeCheck) }

// a server of its own that checks the bridge in a running world and ends: gradlew :…:worldCheck
val worldCheckFolder = layout.projectDirectory.dir("run/worldcheck")
val prepareWorldCheck = tasks.register("prepareWorldCheck") {
    val folder = worldCheckFolder.asFile
    val again = project.hasProperty("again")
    val land = project.hasProperty("land")      // only whether our things lie in usual land, in a world of its own
    doLast {
        if (!again) {       // -Pagain: the second run, in the world the first one saved
            folder.resolve(if (land) "land" else "world").deleteRecursively()
            folder.resolve("again.txt").delete()
        }
        folder.resolve("result.txt").delete()
        folder.resolve("land.txt").delete()
        folder.mkdirs()
        // only whoever runs it can accept it, once for each version: https://aka.ms/MinecraftEULA
        if (project.hasProperty("eula"))
            folder.resolve("eula.txt").writeText("eula=true\n")
        check(folder.resolve("eula.txt").let { it.exists() && "eula=true" in it.readText() }) { "read https://aka.ms/MinecraftEULA; if you accept it, run this again with -Peula" }
        if (land)
            folder.resolve("land.txt").writeText("")
        folder.resolve("server.properties").writeText(listOf("level-type=${if (land) "minecraft\\:normal" else "minecraft\\:flat"}", "level-name=${if (land) "land" else "world"}", "level-seed=4", "online-mode=false", "server-ip=127.0.0.1", "server-port=${25600 + rootProject.allprojects.indexOf(project)}",
            "view-distance=4", "max-tick-time=-1", "spawn-monsters=false", "spawn-animals=false", "spawn-npcs=false", "generate-structures=$land").joinToString("\n"))
    }
}

// the same world on a player's computer: places and clicks a hub, and takes a picture (run/look/screenshots/look.png)
val lookFolder = layout.projectDirectory.dir("run/look")
val prepareLook = tasks.register("prepareLook") {
    val folder = lookFolder.asFile
    val world = worldCheckFolder.asFile.resolve("world")
    doLast {
        check(world.exists()) { "first the server's check" }
        folder.resolve("saves/world").deleteRecursively()
        world.copyRecursively(folder.resolve("saves/world"))
        folder.resolve("saves/world/session.lock").delete()
        folder.resolve("options.txt").writeText("lang:zh_tw\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nsoundCategory_master:0.0\nguiScale:3\nrenderDistance:16\n")
    }
}

shared.forEach { evaluationDependsOn(":shared:$it") }
legacyForge {
    mods {
        create(property("mod_id") as String) {
            sourceSet(sourceSets.main.get())
            shared.forEach { sourceSet(project(":shared:$it").extensions.getByType<SourceSetContainer>()["main"]) }
        }
        create("lumina_check") { sourceSet(bridgeCheckSources) }
    }
    runs {
        // to play by hand: the mod and AE2 as a player has them, in a folder nothing clears
        create("client") {
            client()
            gameDirectory = layout.projectDirectory.dir("run/play")
            loadedMods = setOf(mods[property("mod_id") as String])
            disableIdeRun()     // .run/ has a button for every version
        }
        create("look") {
            client()
            gameDirectory = lookFolder
            systemProperty("lumina.look", "true")
            programArguments.addAll("--quickPlaySingleplayer", "world", "--width", "1280", "--height", "720")
            programArguments.addAll("--mixin.config", "lumina_bridge.mixins.json")
        }
        create("worldCheck") {
            server()
            gameDirectory = worldCheckFolder
            programArgument("--nogui")
            programArguments.addAll("--mixin.config", "lumina_bridge.mixins.json")     // the jar's manifest says it for players
        }
    }
}
tasks.matching { it.name == "runWorldCheck" }.configureEach { dependsOn(prepareWorldCheck) }
tasks.matching { it.name == "runLook" }.configureEach { dependsOn(prepareLook) }
