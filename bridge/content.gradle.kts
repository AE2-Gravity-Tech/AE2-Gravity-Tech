import groovy.json.JsonOutput
import groovy.json.JsonSlurper

// The mod's pictures, models and names in the form this Minecraft reads. They are written once, for 1.21.1: what shared/gvt lists in
// blocks.txt is taken from that checkout with everything it refers to, what is new lies in shared/gvt/src/main/content.
val minecraft = project.name
val number = minecraft.split(".").map { it.toInt() }.let { (if (it[0] == 1) it[1] * 100 + it.getOrElse(2) { 0 } else it[0] * 10000 + it[1] * 100) }     // 1.21.1 = 2101, 26.1 = 260100

val ns = "ae2_gvt"
val content = rootProject.file("shared/gvt/src/main/content")
val newest = rootProject.file("${property("engine_root")}/src/main/resources")
// AE2 before 1.21 has none of its plain machine sides; the 1.20.1 checkout has our own for the same models
val older = rootProject.file("../1.20.1/src/main/resources")
val standIns = listOf("side", "back", "bottom").associate { "ae2:block/generics/$it" to "$ns:block/controller_orbit_$it" }

val convert = tasks.register("contentResources") {
    val out = layout.buildDirectory.dir("generated/content")
    inputs.dir(content)
    inputs.files(fileTree(newest) { include("assets/$ns/**") }, fileTree(older) { include("assets/$ns/textures/block/controller_orbit_*") })
    inputs.files(rootProject.fileTree("shared") { include("*/src/main/resources/assets/**") })
    inputs.property("rules", 2)
    outputs.dir(out)
    doLast {
        val to = out.get().asFile
        to.deleteRecursively()
        val slurper = JsonSlurper()
        @Suppress("UNCHECKED_CAST")
        fun read(file: File) = slurper.parse(file, "UTF-8") as MutableMap<String, Any?>
        fun write(path: String, text: String) = to.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
        fun source(path: String) = listOf(content, newest, older).map { it.resolve(path) }.firstOrNull { it.exists() } ?: error("no $path")

        /** Texture names of the models this AE2 does not have, as ours. */
        fun named(texture: Any?) = if (number < 2100) standIns[texture] ?: texture else texture

        fun texture(id: String) {
            if (!id.startsWith("$ns:"))
                return
            val path = "assets/$ns/textures/${id.substringAfter(":")}.png"
            source(path).copyTo(to.resolve(path), overwrite = true)
            val moving = File(source(path).path + ".mcmeta")
            if (moving.exists())
                moving.copyTo(to.resolve("$path.mcmeta"), overwrite = true)
        }

        fun light(of: Map<*, *>) = ((of["neoforge_data"] as Map<*, *>?)?.get("block_light") as Number?)?.toInt() ?: 0

        /** 26.1 and GTNHLib light whole elements: one for each light its faces have. */
        fun lit(elements: List<*>) = elements.flatMap { e ->
            e as Map<*, *>
            (e["faces"] as Map<*, *>).entries.groupBy { maxOf(light(e), light(it.value as Map<*, *>)) }.map { (light, faces) ->
                e.filterKeys { it != "neoforge_data" } + ("faces" to faces.associate { it.key to (it.value as Map<*, *>).filterKeys { k -> k != "neoforge_data" } }) +
                    (if (light > 0) mapOf("light_emission" to light) else mapOf())
            }
        }

        val done = mutableSetOf<String>()
        fun model(id: String) {
            if (!id.startsWith("$ns:") || !done.add(id))
                return
            val path = "assets/$ns/models/${id.substringAfter(":")}.json"
            val json = read(source(path))
            (json["parent"] as String?)?.let { model(it) }
            (json["textures"] as Map<*, *>?)?.let { t ->
                json["textures"] = t.mapValues { named(it.value) }.onEach { texture(it.value as String) }
            }
            if (number >= 260100 || number == 710)
                (json["elements"] as List<*>?)?.let { json["elements"] = lit(it) }
            val text = JsonOutput.toJson(json)
            write(path, if (number == 2001) text.replace("\"neoforge_data\"", "\"forge_data\"") else text)
        }

        val blocks = content.resolve("blocks.txt").readLines().filter { it.isNotBlank() }
        for (block in blocks) {
            val path = "assets/$ns/blockstates/$block.json"
            val json = read(source(path))
            val variants = json["variants"] as Map<*, *>
            variants.values.forEach { model((it as Map<*, *>)["model"] as String) }
            if (number == 1202)     // looks in models/block by itself, and has a name for the only look
                json["variants"] = variants.entries.associate { (state, v) ->
                    v as Map<*, *>
                    (if (state == "") "normal" else state) to v + ("model" to (v["model"] as String).replace(":block/", ":"))
                }
            write(path, JsonOutput.toJson(json))
            model("$ns:item/$block")
            if (number >= 260100)
                write("assets/$ns/items/$block.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "minecraft:model", "model" to "$ns:item/$block"))))
        }

        // names: of the blocks that are here, and all that is written here
        for (language in listOf("en_us", "zh_tw", "zh_cn")) {
            val names = read(newest.resolve("assets/$ns/lang/$language.json")).filterKeys { it == "itemGroup.$ns" || it.removePrefix("block.$ns.") in blocks || it.startsWith("gui.$ns.twin_star_hub.") } +
                read(content.resolve("assets/$ns/lang/$language.json"))
            val all = mutableMapOf(ns to names)
            if (number < 1300)
                rootProject.file("shared").listFiles()!!.forEach { module ->
                    module.resolve("src/main/resources/assets").listFiles()?.forEach { all[it.name] = read(it.resolve("lang/$language.json")) }
                }
            for ((of, lines) in all)
                if (number >= 1300)
                    write("assets/$of/lang/$language.json", JsonOutput.prettyPrint(JsonOutput.toJson(lines)))
                else
                    write("assets/$of/lang/${if (number == 710) language.substring(0, 3) + language.substring(3).uppercase() else language}.lang",
                        lines.entries.joinToString("\n", postfix = "\n") { (key, text) -> (if (key.startsWith("block.")) key.replaceFirst("block.", "tile.") + ".name" else key) + "=" + text })
        }

        if (number < 1300)
            write("pack.mcmeta", """{"pack": {"description": "AE2 Gravity Tech", "pack_format": ${if (number == 710) 4 else 3}}}""")     // GTNHLib reads models from 4 on
        else
            content.resolve("data").copyRecursively(to.resolve("data"))
        if (number == 2001)
            to.resolve("data/minecraft/tags/block").renameTo(to.resolve("data/minecraft/tags/blocks"))
    }
}
the<SourceSetContainer>()["main"].resources.srcDir(convert)
