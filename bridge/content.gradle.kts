import groovy.json.JsonOutput
import groovy.json.JsonSlurper

// The mod's pictures, models and names in the form this Minecraft reads. They are written once, for 1.21.1: what shared/gvt lists in
// blocks.txt is taken from that branch with everything it refers to, as it lies in source/, and what is new lies in shared/gvt/src/main/content.
// With -Pfrom=<folder> it is read from the checkouts in that folder; the task takeSources copies what was used from there to source/.
val minecraft = project.name
val number = minecraft.split(".").map { it.toInt() }.let { (if (it[0] == 1) it[1] * 100 + it.getOrElse(2) { 0 } else it[0] * 10000 + it[1] * 100) }     // 1.21.1 = 2101, 26.1 = 260100

val ns = "ae2_gvt"
val content = rootProject.file("shared/gvt/src/main/content")
val from = (findProperty("from") as String?)?.let { rootProject.file(it) }
val taken = rootProject.file("source")
val newest = (from ?: taken).resolve("1.21.1/src/main/resources")
// AE2 before 1.21 has none of its plain machine sides; the 1.20.1 branch has our own for the same models
val older = (from ?: taken).resolve("1.20.1/src/main/resources")
val used = layout.buildDirectory.file("generated/used.txt")
val standIns = listOf("side", "back", "bottom").associate { "ae2:block/generics/$it" to "$ns:block/controller_orbit_$it" }

val convert = tasks.register("contentResources") {
    val out = layout.buildDirectory.dir("generated/content")
    inputs.dir(content)
    inputs.files(fileTree(newest) { include("assets/$ns/**") }, fileTree(older) { include("assets/$ns/textures/block/controller_orbit_*") })
    inputs.files(rootProject.fileTree("shared") { include("*/src/main/resources/assets/**") })
    inputs.dir(rootProject.file("bridge/shaders"))
    inputs.property("rules", 11)
    outputs.dir(out)
    outputs.file(used)
    doLast {
        val to = out.get().asFile
        to.deleteRecursively()
        val slurper = JsonSlurper()
        @Suppress("UNCHECKED_CAST")
        fun read(file: File) = slurper.parse(file, "UTF-8") as MutableMap<String, Any?>
        fun write(path: String, text: String) = to.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
        val asked = sortedSetOf<String>()       // of the other branches' files, from their common folder
        fun source(path: String): File {
            val file = listOf(content, newest, older).map { it.resolve(path) }.firstOrNull { it.exists() } ?: error("no $path")
            if (!file.startsWith(content))
                asked += listOf(file, File(file.path + ".mcmeta")).filter { it.exists() }.map { it.relativeTo(from ?: taken).invariantSeparatorsPath }
            return file
        }
        fun names(path: String) = newest.resolve(path).also { asked += it.relativeTo(from ?: taken).invariantSeparatorsPath }

        /** Texture names of the models this AE2 does not have, as ours. */
        fun named(texture: Any?) = if (number < 2100) standIns[texture] ?: texture else texture

        /** Its width in the height, where that is no picture for this version: before 1.13 all are square, or move. */
        fun squeezed(id: String): Double {
            if (number >= 1300 || !id.startsWith("$ns:"))
                return 1.0
            val file = source("assets/$ns/textures/${id.substringAfter(":")}.png")
            val picture = javax.imageio.ImageIO.read(file)
            return if (File(file.path + ".mcmeta").exists()) 1.0 else picture.height.toDouble() / picture.width
        }

        fun texture(id: String) {
            if (!id.startsWith("$ns:"))
                return
            val path = "assets/$ns/textures/${id.substringAfter(":")}.png"
            val times = squeezed(id)
            if (times > 1) {        // the same strip side by side; the models use the first
                val strip = javax.imageio.ImageIO.read(source(path))
                val square = java.awt.image.BufferedImage(strip.height, strip.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                for (x in 0 until strip.height)
                    for (y in 0 until strip.height)
                        square.setRGB(x, y, strip.getRGB(x % strip.width, y))
                to.resolve(path).parentFile.mkdirs()
                javax.imageio.ImageIO.write(square, "png", to.resolve(path))
                return
            }
            source(path).copyTo(to.resolve(path), overwrite = true)
            val moving = File(source(path).path + ".mcmeta")
            if (moving.exists())
                moving.copyTo(to.resolve("$path.mcmeta"), overwrite = true)
        }

        fun light(of: Map<*, *>) = ((of["neoforge_data"] as Map<*, *>?)?.get("block_light") as Number?)?.toInt() ?: 0

        /** 26.1 and GTNHLib light whole elements: one for each light its faces have. In 1.12.2 the bridge lights those without shade. */
        fun lit(elements: List<*>) = elements.flatMap { e ->
            e as Map<*, *>
            (e["faces"] as Map<*, *>).entries.groupBy { maxOf(light(e), light(it.value as Map<*, *>)) }.map { (light, faces) ->
                e.filterKeys { it != "neoforge_data" } + ("faces" to faces.associate { it.key to (it.value as Map<*, *>).filterKeys { k -> k != "neoforge_data" } }) +
                    (if (light > 0) mapOf("light_emission" to light, if (number == 1202) "shade" to false else "light_emission" to light) else mapOf())
            }
        }

        /** The faces of a strip that is a square now. */
        fun narrow(json: Map<String, Any?>) = (json["elements"] as List<*>).map { e ->
            e as Map<*, *>
            e + ("faces" to (e["faces"] as Map<*, *>).mapValues { (_, face) ->
                face as Map<*, *>
                val times = squeezed((json["textures"] as Map<*, *>)[(face["texture"] as String).removePrefix("#")] as String)
                if (times == 1.0) face else face + ("uv" to (face["uv"] as List<*>).mapIndexed { i, at -> (at as Number).toDouble() / if (i % 2 == 0) times else 1.0 })
            })
        }

        // GTNHLib has block, cube and cube_all; these are the game's own of newer versions
        val sides = listOf("north", "south", "west", "east")
        val parents = mapOf("cube_column" to mapOf("parent" to "minecraft:block/cube", "textures" to sides.associateWith { "#side" } + mapOf("up" to "#end", "down" to "#end")))

        val done = mutableSetOf<String>()
        fun model(id: String) {
            if (!id.startsWith("$ns:") || !done.add(id))
                return
            val path = "assets/$ns/models/${id.substringAfter(":")}.json"
            val json = read(source(path))
            (json["parent"] as String?)?.let { model(it) }
            val parent = (json["parent"] as String?)?.removePrefix("minecraft:block/")
            if (number == 710 && parent in parents) {
                json["parent"] = "$ns:block/parent/$parent"
                write("assets/$ns/models/block/parent/$parent.json", JsonOutput.toJson(parents[parent]))
            }
            (json["textures"] as Map<*, *>?)?.let { t ->
                json["textures"] = t.mapValues { named(it.value) }.onEach { texture(it.value as String) }
            }
            check(number >= 2100 || (json["textures"] as Map<*, *>?).orEmpty().values.none { (it as String).startsWith("ae2:") }) { "$id: AE2 has no such picture in $minecraft" }
            if (number < 1300 && json["elements"] != null && json["textures"] != null && (json["textures"] as Map<*, *>).values.any { squeezed(it as String) > 1 })
                json["elements"] = narrow(json)
            if (number >= 260100 || number < 1300)
                (json["elements"] as List<*>?)?.let { json["elements"] = lit(it) }
            val text = JsonOutput.toJson(json)
            write(path, if (number == 2001) text.replace("\"neoforge_data\"", "\"forge_data\"") else text)
        }

        val blocks = content.resolve("blocks.txt").readLines().filter { it.isNotBlank() }
        for (block in blocks) {
            val path = "assets/$ns/blockstates/$block.json"
            val json = read(source(path))
            fun looks(v: Any?) = (v as? List<*> ?: listOf(v)).map { it as Map<*, *> }     // one, or some to pick from by the place
            // a formed look that code draws, here the bridge's: its state never asks for a model, but has to name one
            val given = json["variants"] as Map<*, *>
            val variants = given.mapValues { (state, v) ->
                val drawn = looks(v).any { read(source("assets/$ns/models/${(it["model"] as String).substringAfter(":")}.json")).containsKey("loader") }
                if (drawn) given[(state as String).replace("formed=true", "formed=false")] else v
            }
            json["variants"] = variants
            variants.values.flatMap { looks(it) }.forEach { model(it["model"] as String) }
            if (number == 1202)     // looks in models/block by itself, and has a name for the only look
                json["variants"] = variants.entries.associate { (state, v) ->
                    (if (state == "") "normal" else state) to looks(v).map { it + ("model" to (it["model"] as String).replace(":block/", ":")) }
                }
            write(path, JsonOutput.toJson(json))
            model("$ns:item/$block")
            if (number >= 260100)
                write("assets/$ns/items/$block.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "minecraft:model", "model" to "$ns:item/$block"))))
        }

        /** What sits on a cable: AE2's frame round three pictures of ours, which it colours. AE2 for 1.7.10 has no models: the bridge draws them there. */
        fun part(id: String) {
            val shades = listOf("bright", "medium", "dark")
            for (shade in shades) {
                texture("$ns:part/${id}_$shade")
                if (number == 710)
                    to.resolve("assets/$ns/textures/part/${id}_$shade.png").copyTo(to.resolve("assets/$ns/textures/blocks/part/${id}_$shade.png"), overwrite = true)
            }
            if (number == 710)
                return
            val ae2 = if (number < 1300) "appliedenergistics2" else "ae2"
            for (state in listOf("on", "off")) {
                val json = read(source("assets/$ns/models/part/${id}_$state.json"))
                if (number != 2001 && number != 2101)
                    json.remove("render_type")
                (json["parent"] as String?)?.let { json["parent"] = it.replace("ae2:", "$ae2:") }
                if (number < 1300 && state == "on") {       // how AE2 lights them there
                    json["ae2_uvl_marker"] = true
                    json["elements"] = (json["elements"] as List<*>).map { e ->
                        (e as Map<*, *>) + ("faces" to (e["faces"] as Map<*, *>).mapValues { (_, face) ->
                            (face as Map<*, *>).filterKeys { it != "neoforge_data" } + ("uvlightmap" to mapOf("sky" to 0.007, "block" to 0.007)) })
                    }
                }
                val text = JsonOutput.toJson(json)
                write("assets/$ns/models/part/${id}_$state.json", if (number == 2001) text.replace("\"neoforge_data\"", "\"forge_data\"") else text)
            }
            // in the hand; what only the older ones have of it is AE2's own
            val front = if (number < 1300) "$ae2:items/part/pattern_terminal" else "ae2:part/pattern_encoding_terminal"
            write("assets/$ns/models/item/$id.json", JsonOutput.toJson(mapOf("parent" to if (number < 1300) "$ae2:item/part/display" else "ae2:item/display_base",
                "textures" to (if (number < 2100) mapOf("front" to front) else mapOf()) + shades.associate { "front_$it" to "$ns:part/${id}_$it" }) +
                (if (number == 2001 || number == 2101) mapOf("render_type" to "minecraft:cutout") else mapOf())))
            if (number >= 260100) {
                write("assets/$ns/items/$id.json", source("assets/$ns/items/$id.json").readText())
                fun status(active: String, powered: String, unpowered: String) = mapOf("type" to "ae2:status_indicator", "active" to active, "powered" to powered, "unpowered" to unpowered)
                write("assets/$ns/ae2/parts/$id.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "ae2:composite", "models" to listOf(
                    mapOf("type" to "ae2:model", "model" to "ae2:part/display_base"),
                    status("$ns:part/${id}_on", "$ns:part/${id}_on", "$ns:part/${id}_off"),
                    status("ae2:part/display_status_hlikechannel", "ae2:part/display_status_on", "ae2:part/display_status_off"))))))
            }
        }

        /** What sits on a cable and looks as AE2's interface there, with a front and a back of ours. */
        fun interfaceLike(id: String) {
            for (side in listOf(id, "${id}_back")) {
                texture("$ns:part/$side")
                if (number == 710)
                    to.resolve("assets/$ns/textures/part/$side.png").copyTo(to.resolve("assets/$ns/textures/blocks/part/$side.png"), overwrite = true)
            }
            if (number == 710)
                return
            val old = number < 1300
            val of = mapOf("sides" to if (old) "appliedenergistics2:parts/interface_sides" else "ae2:part/interface_sides", "back" to "$ns:part/${id}_back",
                "front" to "$ns:part/$id", "particle" to "$ns:part/${id}_back")
            write("assets/$ns/models/part/${id}_base.json", JsonOutput.toJson(mapOf("parent" to if (old) "appliedenergistics2:part/interface_base" else "ae2:part/interface_base", "textures" to of)))
            write("assets/$ns/models/item/$id.json", JsonOutput.toJson(mapOf("parent" to if (old) "appliedenergistics2:item/part/interface" else "ae2:item/cable_interface", "textures" to of) +
                (if (number == 2001 || number == 2101) mapOf("render_type" to "minecraft:cutout") else mapOf())))
            if (number >= 260100) {
                write("assets/$ns/items/$id.json", source("assets/$ns/items/$id.json").readText())
                write("assets/$ns/ae2/parts/$id.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "ae2:composite", "models" to listOf(
                    mapOf("type" to "ae2:model", "model" to "$ns:part/${id}_base"),
                    mapOf("type" to "ae2:status_indicator", "active" to "ae2:part/interface_hlikechannel", "powered" to "ae2:part/interface_on", "unpowered" to "ae2:part/interface_off"))))))
            }
        }

        val listed = content.resolve("items.txt").readLines().filter { it.isNotBlank() }.associate { it.substringBefore(" = ") to it.substringAfter(" = ", "") }
        val items = listed.keys
        for ((item, drawnAs) in listed) {
            if (drawnAs.isNotEmpty()) {     // as a block that the game draws by code
                val like = drawnAs.substringAfter(":")
                if (number >= 260100)
                    write("assets/$ns/items/$item.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "minecraft:special", "base" to "minecraft:item/$like",
                        "model" to mapOf("type" to "minecraft:$like", "texture" to "minecraft:normal")))))
                else if (number != 710)
                    write("assets/$ns/models/item/$item.json", JsonOutput.toJson(mapOf("parent" to "minecraft:item/$like")))
                continue
            }
            if (newest.resolve("assets/$ns/models/part/${item}_base.json").exists()) {
                interfaceLike(item)
                continue
            }
            if (newest.resolve("assets/$ns/models/part/${item}_on.json").exists()) {
                part(item)
                continue
            }
            model("$ns:item/$item")
            if (number >= 260100)
                write("assets/$ns/items/$item.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "minecraft:model", "model" to "$ns:item/$item"))))
            if (number == 710)      // where the game itself looks for them
                to.resolve("assets/$ns/textures/item/$item.png").copyTo(to.resolve("assets/$ns/textures/items/$item.png"))
        }

        // pictures no model names
        content.resolve("pictures.txt").readLines().filter { it.isNotBlank() }.forEach {
            texture("$ns:$it")
            if (number == 710 && it.startsWith("block/"))       // where the game itself looks for them
                to.resolve("assets/$ns/textures/$it.png").copyTo(to.resolve("assets/$ns/textures/blocks/${it.removePrefix("block/")}.png"))
        }

        // effects: the 1.21.1 shader's own part, below what it is given, with this version's head
        val heads = rootProject.file("bridge/shaders/${if (number < 1300) "legacy" else if (number >= 260100) minecraft.substringBeforeLast(".") else minecraft}")
        val given = "out vec4 fragColor;\n"
        for (effect in content.resolve("effects.txt").readLines().filter { it.isNotBlank() }) {
            val whole = source("assets/$ns/shaders/core/$effect.fsh").readText().replace("\r\n", "\n")
            check(whole.split(given).size == 2) { "$effect.fsh: where does its own part begin?" }
            val at = "assets/$ns/shaders/${if (number < 1300) "" else "core/"}$effect"
            write("$at.fsh", heads.resolve("head.fsh").readText() + whole.substringAfter(given) + (heads.resolve("tail.fsh").takeIf { it.exists() }?.readText() ?: ""))
            write("$at.vsh", heads.resolve("effect.vsh").readText())
            heads.resolve("effect.json").takeIf { it.exists() }?.let { write("$at.json", it.readText().replace("EFFECT", effect)) }
        }

        // names: of the blocks and items that are here, and all that is written here
        val shown = content.resolve("texts.txt").readLines().filter { it.isNotBlank() }
        for (language in listOf("en_us", "zh_tw", "zh_cn")) {
            val names = read(names("assets/$ns/lang/$language.json")).filterKeys { it == "itemGroup.$ns" || it.removePrefix("block.$ns.") in blocks || it.removePrefix("item.$ns.") in items || shown.any { s -> it.startsWith(s) } || it.startsWith("gui.$ns.twin_star_hub.") || it.startsWith("message.$ns.hexagram_hub.") || it.startsWith("gui.$ns.effects") } +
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
                        lines.entries.joinToString("\n", postfix = "\n") { (key, text) -> (if (key.startsWith("block.")) key.replaceFirst("block.", "tile.") + ".name" else if (key.startsWith("item.")) "$key.name" else key) + "=" + text })
        }

        if (number < 1300)
            write("pack.mcmeta", """{"pack": {"description": "AE2 Gravity Tech", "pack_format": ${if (number == 710) 4 else 3}}}""")     // GTNHLib reads models from 4 on
        else
            content.resolve("data").copyRecursively(to.resolve("data"))
        if (number == 2001)
            to.resolve("data/minecraft/tags/block").renameTo(to.resolve("data/minecraft/tags/blocks"))
        used.get().asFile.writeText(asked.joinToString("\n"))
    }
}
if (from != null) tasks.register("takeSources") {
    dependsOn(convert)
    doLast {
        synchronized("ae2_gvt source".intern()) {       // the versions use the same files
            used.get().asFile.readLines().forEach { path ->
                val file = from.resolve(path)
                val to = taken.resolve(path)
                if (!to.exists() || !to.readBytes().contentEquals(file.readBytes()))
                    file.copyTo(to, overwrite = true)
            }
        }
    }
}
the<SourceSetContainer>()["main"].resources.srcDir(convert.map { layout.buildDirectory.dir("generated/content").get() })
