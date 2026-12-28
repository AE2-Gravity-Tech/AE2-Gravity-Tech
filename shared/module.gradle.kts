import java.security.MessageDigest

// One module of the shared code. Java 17 at most: 1.20.1 runs on it, and the old versions are brought down to Java 8 from it.
plugins {
    `java-library`
}

java.toolchain.languageVersion = JavaLanguageVersion.of(17)

repositories { mavenCentral() }

// Until a module is written here, its sources are those of the 1.21.1 branch, as they lie in source/. With -Pfrom=<folder> they are read from the
// checkouts in that folder instead, 1.21.1 and 1.20.1; the task takeSources brings source/ up to date from there.
val from = (findProperty("from") as String?)?.let { rootProject.file(it) }
val engine = (from ?: rootProject.file("source")).resolve("1.21.1")
val takenFrom = mapOf(
    "bridge" to "lumina-lib/bridge", "corelib" to "lumina-lib/corelib", "twinstar-api" to "core/twinstar-api",
    "twinstar-core" to "core/twinstar-core", "multiblock" to "lumina-multiblock/engine",
)[name]?.let { engine.resolve(it) }

val below = mapOf(
    "bridge" to listOf(), "corelib" to listOf("bridge"), "twinstar-api" to listOf("corelib", "bridge"),
    "twinstar-core" to listOf("twinstar-api", "corelib", "bridge"), "multiblock" to listOf("corelib", "bridge"),
    "twinstar" to listOf("twinstar-core", "twinstar-api", "corelib", "bridge"),
    "gvt" to listOf("twinstar", "twinstar-core", "twinstar-api", "multiblock", "corelib", "bridge"),
    "check" to listOf("twinstar-core", "twinstar-api", "bridge"),
).getValue(name)

// Each version has its own: bridge/modern and bridge/legacy.
val perVersion = setOf("Nbt.java", "Keys.java", "Positions.java", "Wire.java")

// Lines put right on the way in, by file. The checkout is Java 21 and this is 17; and the engine must not compare item names itself,
// since before Minecraft 1.13 one name covers many things (Key.variety). A line that is no longer there stops the build.
// The engine that works through a pattern's own steps (Flow) is not merged there yet; its lines are only looked for once it is.
val hasFlow = engine.resolve("core/twinstar-core/src/main/java/com/lumina/twinstar/algorithm/model/Flow.java").exists()
val edits = mapOf(
    "Amount.java" to listOf("Math.ceilDiv(small, o.small)" to "-Math.floorDiv(-small, o.small)"),
    "HubState.java" to listOf(
        "if (envNow.index().key(pat.subMachine(i)) instanceof Key k &&" to "if ((Object) envNow.index().key(pat.subMachine(i)) instanceof Key k &&",
        "kinds.add(k.id());" to "kinds.add(k.variety());",
        "return a != null && a.kind() == Key.Kind.ITEM && a.id().equals(b.id());" to "return a != null && a.kind() == Key.Kind.ITEM && a.sameVariety(b);",
        "isMachine(level.blockItemId(pos), pat, env) || isMachine(idOf(m.access.getMachine()), pat, env)"
            to "isMachine(level.blockVariety(pos), pat, env) || isMachine(varietyOf(m.access.getMachine()), pat, env)",
        "private static @Nullable String idOf(@Nullable Key item) {\n        return item == null ? null : item.id();"
            to "private static @Nullable String varietyOf(@Nullable Key item) {\n        return item == null ? null : item.variety();",
        "private static boolean isMachine(@Nullable String itemId, Pattern pat, ExecutionEnv env) {\n        if (itemId == null || itemId.equals(\"minecraft:air\"))"
            to "private static boolean isMachine(@Nullable String variety, Pattern pat, ExecutionEnv env) {\n        if (variety == null)",
        "machine.kind() == Key.Kind.ITEM && machine.id().equals(itemId);" to "machine.kind() == Key.Kind.ITEM && machine.variety().equals(variety);",
    ) + if (hasFlow) listOf("if (!held.id().equals(tool.id()))" to "if (!held.sameVariety(tool))") else listOf(),
    "FlowRunner.java" to listOf("if (feed.tools.get(i).id().equals(tool.id()))" to "if (feed.tools.get(i).sameVariety(tool))"),
    "FlowTest.java" to listOf(
        "public String blockItemId(Pos pos) { return pos.equals(AT) ? TestKeys.item(ALTAR).id() : \"minecraft:air\"; }"
            to "public String blockVariety(Pos pos) { return pos.equals(AT) ? TestKeys.item(ALTAR).variety() : null; }",
        "public String blockId(Pos pos) { return blockItemId(pos); }" to "public String blockId(Pos pos) { return String.valueOf(blockVariety(pos)); }",
    ),
)

// Files that are written here instead of taken. replaced.txt says which state of the checkout's file each was made from, so that a
// later change there is not missed: the build stops until the two are looked at together and the line is brought up to date. A file may have
// two lines, for the merged state and for one on its way.
val replaced = file("replaced.txt").takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }
    ?.groupBy({ it.substringAfter("  ") }, { it.substringBefore("  ") }) ?: mapOf()

// These moved down into shared/bridge (com.lumina.bridge.port): a version fills them in, and it sees nothing above the bridge.
val ports = "com.lumina.twinstar.port." to "com.lumina.bridge.port."

fun text(file: File) = file.readText().replace("\r\n", "\n")

fun sha(file: File) = MessageDigest.getInstance("SHA-256").digest(text(file).toByteArray())
    .joinToString("") { "%02x".format(it) }.take(16)

fun take(task: String, into: String, vararg from: File) = tasks.register<Sync>(task) {
    from(*from)
    into(layout.buildDirectory.dir(into))
    exclude { !it.isDirectory && (it.name in perVersion || it.name in replaced) }
    inputs.property("edits", edits.toString() + ports)
    inputs.property("replaced", replaced)
    inputs.files(from.map { fileTree(it) })
    doLast {
        from.flatMap { fileTree(it).files }.filter { it.name in replaced }.forEach {
            check(sha(it) in replaced.getValue(it.name)) { "$it has changed since it was replaced here; compare the two, then put ${sha(it)} in $name's replaced.txt" }
        }
        destinationDir.walk().filter { it.name.endsWith(".java") && ports.first in it.readText() }.forEach { it.writeText(text(it).replace(ports.first, ports.second)) }
        destinationDir.walk().filter { it.name in edits }.forEach { file ->
            file.writeText(edits.getValue(file.name).fold(text(file)) { text, (old, new) ->
                check(text.split(old).size == 2) { "${file.name}: expected exactly once: $old" }
                text.replace(old, new)
            })
        }
    }
}

if (takenFrom != null) sourceSets {
    main { java.srcDir(take("takenSources", "taken", takenFrom.resolve("src/main/java"))) }
    test { java.srcDir(take("takenTests", "takenTests", takenFrom.resolve("src/test/java"), takenFrom.resolve("src/testFixtures/java"))) }
}

if (from != null) tasks.register<Sync>("takeSources") {
    val here = takenFrom?.relativeTo(engine)?.path ?: "src/main/java"
    from(engine.resolve(here)) {
        if (takenFrom != null) include("src/**") else include("com/lumina/ae2_gvt/hub/HubShape.java")
    }
    into(rootProject.file("source/1.21.1/$here"))
    enabled = takenFrom != null || project.name == "gvt"
}

// The hub's shape is the same draft everywhere, and plain Java.
if (name == "gvt") sourceSets.main {
    java.srcDir(tasks.register<Sync>("takenShape") {
        from(engine.resolve("src/main/java")) { include("com/lumina/ae2_gvt/hub/HubShape.java") }
        into(layout.buildDirectory.dir("taken"))
    })
}

dependencies {
    below.forEach { api(project(":shared:$it")) }
    compileOnly("org.jetbrains:annotations:24.1.0")
    testCompileOnly("org.jetbrains:annotations:24.1.0")
    testImplementation(platform("org.junit:junit-bom:5.10.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

// run by every version against its finished jar, so on Java 8 as well (not options.release: that hides the newer types the engine is made of)
if (name == "check") {
    tasks.compileJava {
        sourceCompatibility = "8"
        targetCompatibility = "8"
    }
    configurations.compileClasspath {
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17)
    }
}

tasks.test {
    useJUnitPlatform()
    if (takenFrom != null) workingDir = takenFrom      // some tests read the engine's sources by relative path
}
