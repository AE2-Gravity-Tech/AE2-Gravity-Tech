import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

plugins {
    `java-library`
    id("com.gtnewhorizons.retrofuturagradle")
    id("xyz.wagyourtail.jvmdowngrader")
}

val minecraftVersion = project.name

val shared = listOf("bridge", "corelib", "twinstar-api", "twinstar-core", "twinstar", "multiblock", "gvt")

version = property("mod_version") as String
group = property("mod_group_id") as String
base { archivesName = "${property("mod_id")}-mc$minecraftVersion" }

// written and compiled as Java 17; the finished jar is Java 8
java.toolchain.languageVersion = JavaLanguageVersion.of(17)

minecraft { mcVersion = minecraftVersion }

repositories {
    mavenCentral()
    maven("https://nexus.gtnewhorizons.com/repository/public/") { name = "GTNH" }
    maven("https://maven.blamejared.com/") {      // JEI
        name = "BlameJared"
        content { includeGroup("mezz.jei") }
    }
    ivy {
        name = "AE2-UEL releases"
        url = uri("https://github.com/AE2-UEL/Applied-Energistics-2/releases/download/")
        patternLayout { artifact("v[revision]/[module]-v[revision](-[classifier]).[ext]") }
        metadataSources { artifact() }
        content { includeGroup("ae2uel") }
    }
}

// AE2 for 1.12.2 has its crafting CPU final; the game's is opened as it loads (core/OpenCpu), and this is the same for the compiler
val ae2Closed = configurations.create("ae2Closed")
val openAe2 = tasks.register("openAe2") {
    val from = files(ae2Closed)
    val to = layout.buildDirectory.file("ae2/ae2-open.jar")
    inputs.files(from)
    outputs.file(to)
    doLast {
        ZipFile(from.singleFile).use { jar ->
            ZipOutputStream(to.get().asFile.outputStream()).use { out ->
                for (entry in jar.entries()) {
                    var bytes = jar.getInputStream(entry).readBytes()
                    if (entry.name == "appeng/me/cluster/implementations/CraftingCPUCluster.class")
                        bytes = withoutFinal(bytes)
                    out.putNextEntry(ZipEntry(entry.name))
                    out.write(bytes)
                    out.closeEntry()
                }
            }
        }
    }
}

/** The class's access flags come right after its constants. */
fun withoutFinal(bytes: ByteArray): ByteArray {
    fun u2(at: Int) = (bytes[at].toInt() and 0xff shl 8) or (bytes[at + 1].toInt() and 0xff)
    var at = 10
    var i = 1
    while (i < u2(8)) {
        val tag = bytes[at].toInt()
        at += when (tag) {
            1 -> 3 + u2(at + 1)
            5, 6 -> 9
            7, 8, 16, 19, 20 -> 3
            15 -> 4
            else -> 5
        }
        i += if (tag == 5 || tag == 6) 2 else 1
    }
    return bytes.copyOf().also { it[at + 1] = (it[at + 1].toInt() and 0x10.inv()).toByte() }
}

dependencies {
    compileOnly(project(":shared:bridge")) { isTransitive = false }     // nothing above it: the bridge is the lowest layer
    compileOnly("org.jetbrains:annotations:24.1.0")
    "ae2Closed"(property("ae2") as String) { isTransitive = false }
    compileOnly(files(openAe2))
    (findProperty("also") as String?)?.let { compileOnly(it) { isTransitive = false } }
    // JEI comes with the names of a finished game, NEI is there as "dev"
    val viewer = property("viewer") as String
    val here = if (viewer.startsWith("mezz.jei")) rfg.deobf(viewer) as String else viewer
    compileOnly(here) { isTransitive = false }
    if (hasProperty("with")) runtimeOnly(here) { isTransitive = !viewer.startsWith("mezz.jei") }      // -Pwith=jei to look at it in the game
    // only for the development runs
    (property("run_with") as String).split(" ").forEach { runtimeOnly(it.removeSuffix("+")) { isTransitive = it.endsWith("+") } }     // +: with what it needs itself
}

// interfaces of other mods that AE2's classes name: empty, never packed
val stubs = sourceSets.create("stubs") { java.srcDir(rootProject.file("bridge/legacy/stubs")) }
dependencies { compileOnly(stubs.output) }
if (minecraftVersion == "1.7.10") {      // those that name the game's classes: energy was another mod's there
    val patched = sourceSets["patchedMc"]
    val more = sourceSets.create("gameStubs") {
        java.srcDir(rootProject.file("bridge/legacy/stubs-1.7.10"))
        compileClasspath += patched.output + patched.compileClasspath
    }
    dependencies { compileOnly(more.output) }
    dependencies { compileOnly("org.joml:joml:1.10.8") { isTransitive = false } }       // GTNHLib speaks in its numbers, and brings it along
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
    filesMatching("mcmod.info") { expand(values) }
}

// jar (Java 17) -> downgradeJar -> shadeDowngradedApi (Java 8) -> reobfJar (the finished jar)
val steps = layout.buildDirectory.dir("steps")
tasks.jar {
    shared.forEach {
        dependsOn(":shared:$it:classes")
        from(project(":shared:$it").layout.buildDirectory.dir("classes/java/main"), project(":shared:$it").layout.buildDirectory.dir("resources/main"))
    }
    archiveClassifier = "java17"
    if (minecraftVersion == "1.12.2")
        manifest.attributes("FMLCorePlugin" to "com.lumina.bridge.legacy.core.BridgeCore", "FMLCorePluginContainsFMLMod" to "true")
    destinationDirectory = steps
}
tasks.downgradeJar {
    inputFile = tasks.jar.flatMap { it.archiveFile }
    downgradeTo = JavaVersion.VERSION_1_8
    archiveClassifier = "java8-bare"
    destinationDirectory = steps
}
tasks.shadeDowngradedApi {
    inputFile = tasks.downgradeJar.flatMap { it.archiveFile }
    downgradeTo = JavaVersion.VERSION_1_8
    shadePath = { _: String -> "com/lumina/ae2_gvt/java17/" }
    archiveClassifier = "dev"
    destinationDirectory = steps
}
tasks.reobfJar {
    inputJar = tasks.shadeDowngradedApi.flatMap { it.archiveFile }
    archiveClassifier = ""
    destinationDirectory = layout.buildDirectory.dir("libs")
}

// orders, saves, reloads and loops with the finished jar, on a real Java 8
val engineCheck = tasks.register<JavaExec>("engineCheck") {
    group = "verification"
    dependsOn(":shared:check:classes")
    val finished = tasks.reobfJar.flatMap { it.archiveFile }
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(8) }
    classpath = files(finished, project(":shared:check").layout.buildDirectory.dir("classes/java/main"))
    mainClass = "com.lumina.bridge.key.EngineCheck"
    argumentProviders.add { listOf(finished.get().asFile.path, "52") }
}

// what goes through this version's bridge comes back as it was, with this version's own Minecraft
val bridgeCheckSources = sourceSets.create("bridgeCheck") {
    java.srcDir(rootProject.file("bridge/check/java"))
    resources.srcDir(rootProject.file("bridge/check/resources"))
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += compileClasspath + sourceSets.main.get().runtimeClasspath
}
dependencies {
    // the order check asks the engine itself
    listOf("twinstar", "twinstar-api", "twinstar-core", "multiblock", "gvt").forEach { "bridgeCheckCompileOnly"(project(":shared:$it")) { isTransitive = false } }
    // AE2's blocks are built on classes of what it needs itself
    (property("run_with") as String).split(" ").forEach { "bridgeCheckCompileOnly"(it.removeSuffix("+")) { isTransitive = false } }
}
val bridgeCheck = tasks.register<JavaExec>("bridgeCheck") {
    group = "verification"
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
    classpath = bridgeCheckSources.runtimeClasspath
    mainClass = "com.lumina.check.BridgeCheck"
    args(minecraftVersion)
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
        folder.resolve("server.properties").writeText(listOf("level-type=${if (land) "DEFAULT" else "FLAT"}", "level-name=${if (land) "land" else "world"}", "level-seed=4", "online-mode=false", "server-ip=127.0.0.1", "server-port=${25600 + rootProject.allprojects.indexOf(project)}",
            "view-distance=4", "max-tick-time=-1", "spawn-monsters=false", "spawn-animals=false", "spawn-npcs=false", "generate-structures=$land").joinToString("\n"))
    }
}

tasks.named<JavaCompile>("compileBridgeCheckJava") {
    // the game runs it on Java 8
    sourceCompatibility = "8"
    targetCompatibility = "8"
}
configurations["bridgeCheckCompileClasspath"].attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17)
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
        folder.resolve("options.txt").writeText("lang:${if (minecraftVersion == "1.7.10") "zh_TW" else "zh_tw"}\npauseOnLostFocus:false\ntutorialStep:none\nsoundCategory_master:0.0\nguiScale:3\nrenderDistance:16\n")
    }
}

/** On Java 8, which cannot read what the compiler makes: the brought-down jar instead. The checks come along only where they are asked for. */
fun JavaExec.running(folder: Directory, checks: Boolean) {
    dependsOn(tasks.shadeDowngradedApi)
    if (checks)
        dependsOn("bridgeCheckClasses")
    doFirst { folder.asFile.mkdirs() }
    workingDir = folder.asFile
    (findProperty("run_jvm_args") as String?)?.split(" ")?.let { jvmArgs(it) }
    (findProperty("run_args") as String?)?.split(" ")?.let { args(it) }
    val newer = tasks.jar.flatMap { it.archiveFile }
    val given = classpath
    classpath = files(given).filter { it != newer.get().asFile } + files(tasks.shadeDowngradedApi.flatMap { it.archiveFile }) + (if (checks) bridgeCheckSources.output else files())
}
tasks.named<JavaExec>("runServer") {
    dependsOn(prepareWorldCheck)
    running(worldCheckFolder, true)
}
// what the player's computer needs besides
val clientWith = configurations.create("clientWith")
dependencies { (findProperty("client_with") as String?)?.split(" ")?.forEach { "clientWith"(it.removeSuffix("+")) { isTransitive = it.endsWith("+") } } }
// runClient is to play by hand, in a folder nothing clears; runLook is the same game, taking its pictures
val looking = gradle.startParameter.taskNames.any { it.endsWith("runLook") }
tasks.named<JavaExec>("runClient") {
    if (looking)
        dependsOn(prepareLook)
    running(if (looking) lookFolder else layout.projectDirectory.dir("run/play"), looking)
    classpath += clientWith
    (findProperty("client_jvm_args") as String?)?.split(" ")?.let { jvmArgs(it) }
    args("--width", "1280", "--height", "720")
}
tasks.register("runLook") { dependsOn("runClient") }
