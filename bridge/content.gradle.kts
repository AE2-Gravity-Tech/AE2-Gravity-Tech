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
    inputs.property("rules", 24)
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

        val glass = "ae2:block/glass/quartz_glass_frame1111"       // AE2 has that in every version, in 1.7.10 the only frame there is

        /** Texture names of the models this AE2 does not have, as ours. */
        fun named(texture: Any?) = if (texture == glass) (when (number) { 710 -> "appliedenergistics2:blocks/BlockQuartzGlassFrame"; 1202 -> "appliedenergistics2:blocks/glass/quartz_glass_frame1111"; else -> glass })
            else if (number < 2100) standIns[texture] ?: texture else texture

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
        fun box(from: List<Number>, to: List<Number>) = mapOf("from" to from, "to" to to, "faces" to sides.associateWith { mapOf("texture" to "#side") } +
            mapOf("up" to mapOf("texture" to "#top"), "down" to mapOf("texture" to "#bottom")))
        fun leaf(from: List<Number>, to: List<Number>, vararg faces: String) = mapOf("from" to from, "to" to to, "shade" to false,
            "rotation" to mapOf("origin" to listOf(8, 8, 8), "axis" to "y", "angle" to 45, "rescale" to true),
            "faces" to faces.associateWith { mapOf("uv" to listOf(0, 0, 16, 16), "texture" to "#cross") })
        val parents = mapOf(
            "cross" to mapOf("ambientocclusion" to false, "textures" to mapOf("particle" to "#cross"),
                "elements" to listOf(leaf(listOf(0.8, 0, 8), listOf(15.2, 16, 8), "north", "south"), leaf(listOf(8, 0, 0.8), listOf(8, 16, 15.2), "west", "east"))),
            "stairs" to mapOf("parent" to "minecraft:block/block", "textures" to mapOf("particle" to "#side"),
                "elements" to listOf(box(listOf(0, 0, 0), listOf(16, 8, 16)), box(listOf(8, 8, 0), listOf(16, 16, 16)))),
            "slab" to mapOf("parent" to "minecraft:block/block", "textures" to mapOf("particle" to "#side"), "elements" to listOf(box(listOf(0, 0, 0), listOf(16, 8, 16)))),
            "cube_column" to mapOf("parent" to "minecraft:block/cube", "textures" to sides.associateWith { "#side" } + mapOf("up" to "#end", "down" to "#end")))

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
            if (number == 1202 && parent == "slab")
                json["parent"] = "minecraft:block/half_slab"
            (json["textures"] as Map<*, *>?)?.let { t ->
                json["textures"] = t.mapValues { named(it.value) }.onEach { texture(it.value as String) }
            }
            check(number >= 2100 || (json["textures"] as Map<*, *>?).orEmpty().values.none { (it as String).startsWith("ae2:") && it != glass && it != "ae2:item/storage_cell_led" }) { "$id: AE2 has no such picture in $minecraft" }
            if (number < 1300 && (json["textures"] as Map<*, *>?)?.get("layer1") == "ae2:item/storage_cell_led")      // whose light AE2 has no picture for there
                json["textures"] = (json["textures"] as Map<*, *>) - "layer1"
            if (number < 1300 && json["elements"] != null && json["textures"] != null && (json["textures"] as Map<*, *>).values.any { squeezed(it as String) > 1 })
                json["elements"] = narrow(json)
            if (number >= 260100 || number < 1300)
                (json["elements"] as List<*>?)?.let { json["elements"] = lit(it) }
            val text = JsonOutput.toJson(json)
            write(path, if (number == 2001) text.replace("\"neoforge_data\"", "\"forge_data\"") else text)
        }

        val blocks = content.resolve("blocks.txt").readLines().filter { it.isNotBlank() }
        val ghosts = setOf("space_rift")     // no items
        for (block in blocks) {
            val path = "assets/$ns/blockstates/$block.json"
            if (block in ghosts) {      // nothing is drawn, but the game wants to know what
                write(path, JsonOutput.toJson(mapOf("variants" to mapOf((if (number == 1202) "normal" else "") to mapOf("model" to if (number == 1202) "$ns:$block" else "$ns:block/$block")))))
                write("assets/$ns/models/block/$block.json", "{}")
                continue
            }
            val json = read(source(path))
            fun looks(v: Any?) = (v as? List<*> ?: listOf(v)).map { it as Map<*, *> }     // one, or some to pick from by the place
            // a look that code draws, here the bridge's: it never asks for a model, but its state has to name one
            val given = json["variants"] as Map<*, *>
            val variants = given.mapValues { (state, v) ->
                val drawn = looks(v).any { read(source("assets/$ns/models/${(it["model"] as String).substringAfter(":")}.json")).containsKey("loader") }
                if (!drawn) v else if ("formed=true" in state as String) given[state.replace("formed=true", "formed=false")]
                else mapOf("model" to "$ns:block/$block")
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
                write("assets/$ns/items/$item.json", JsonOutput.toJson(mapOf("model" to mapOf("type" to "minecraft:model", "model" to "$ns:item/$item") +
                    (if (item.contains("storage_cell") || item == "recovery_cell") mapOf("tints" to listOf(mapOf("type" to "minecraft:constant", "value" to -1), mapOf("type" to "ae2:storage_cell_state"))) else mapOf()))))
            if (number == 710)      // where the game itself looks for them
                listOf("", ".mcmeta").map { to.resolve("assets/$ns/textures/item/$item.png$it") }.filter { it.exists() }
                    .forEach { it.copyTo(to.resolve("assets/$ns/textures/items/${it.name}")) }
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
        for (line in content.resolve("effects.txt").readLines().filter { it.isNotBlank() }) {
            val effect = line.substringBefore(" ")
            val reads = line.substringAfter(" ", "")        // the picture up to now, or one of its own
            val whole = source("assets/$ns/shaders/core/$effect.fsh").readText().replace("\r\n", "\n")
            check(whole.split(given).size == 2) { "$effect.fsh: where does its own part begin?" }
            val at = "assets/$ns/shaders/${if (number < 1300) "" else "core/"}$effect"
            write("$at.fsh", heads.resolve("head.fsh").readText() + (if (reads.isEmpty()) "" else heads.resolve("$reads.fsh").readText()) + whole.substringAfter(given) + (heads.resolve("tail.fsh").takeIf { it.exists() }?.readText() ?: ""))
            write("$at.vsh", heads.resolve("effect.vsh").readText())
            heads.resolve("effect.json").takeIf { it.exists() }?.let { write("$at.json", it.readText().replace("EFFECT", effect).replace("\"samplers\": []", "\"samplers\": [" + (if (reads == "bent") listOf(0, 1) else if (reads == "sky") listOf(0) else listOf()).joinToString { n -> "{\"name\": \"Sampler$n\"}" } + "]")) }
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
        if (number >= 260100)       // worlds and biomes are written another way there
            content.resolve("data-26").copyRecursively(to.resolve("data"), overwrite = true)

        // recipes: the 1.21.1 branch's; how things are written differs a little in each version
        val recipes = content.resolve("recipes.txt").readLines().filter { it.isNotBlank() }
        val forge = mapOf("c:ingots/iron" to "forge:ingots/iron", "c:ingots/gold" to "forge:ingots/gold", "c:ingots/copper" to "forge:ingots/copper",
            "c:ingots/netherite" to "forge:ingots/netherite", "c:dusts/redstone" to "forge:dusts/redstone", "c:obsidians" to "forge:obsidian",
            "c:silicon" to "forge:silicon", "c:gems/certus_quartz" to "forge:gems/certus_quartz", "c:gems/diamond" to "forge:gems/diamond", "c:gems/amethyst" to "forge:gems/amethyst", "c:ender_pearls" to "forge:ender_pearls")
        // Before 1.13: names of the ore dictionary, and AE2's things by where its API has them. What the game did not have yet is the nearest it had:
        // gold for copper, quartz for amethyst, a block of diamond for netherite; an interface was a pattern provider, too.
        val oldest = mapOf("#c:ingots/iron" to "ore:ingotIron", "#c:ingots/gold" to "ore:ingotGold", "#c:ingots/copper" to "ore:ingotGold", "#c:ingots/netherite" to "ore:blockDiamond",
            "#c:dusts/redstone" to "ore:dustRedstone", "#c:obsidians" to "minecraft:obsidian", "#c:gems/diamond" to "ore:gemDiamond", "#c:gems/amethyst" to "ore:gemQuartz",
            "#c:ender_pearls" to "minecraft:ender_pearl", "#minecraft:coals" to "minecraft:coal",
            "#ae2_gvt:gravity_crystals" to "ae2_gvt:gravity_crystal", "#ae2_gvt:antigravity_crystals" to "ae2_gvt:antigravity_crystal", "#ae2_gvt:paradox_crystals" to "ae2_gvt:paradox_crystal",
            "ae2:singularity" to "ae2:materials.singularity", "ae2:printed_engineering_processor" to "ae2:materials.engProcessorPrint",
            "ae2:printed_calculation_processor" to "ae2:materials.calcProcessorPrint", "ae2:printed_silicon" to "ae2:materials.siliconPrint", "ae2:crafting_unit" to "ae2:blocks.craftingUnit",
            "ae2:sky_stone_block" to if (number == 710) "ae2:blocks.skyStone" else "ae2:blocks.skyStoneBlock", "ae2:interface" to "ae2:blocks.iface", "ae2:pattern_provider" to "ae2:blocks.iface",
            "ae2:wireless_receiver" to if (number == 710) "ae2:materials.wireless" else "ae2:materials.wirelessReceiver", "ae2:controller" to "ae2:blocks.controller",
            "#c:gems/certus_quartz" to "ae2:materials.certusQuartzCrystal", "#c:silicon" to "ae2:materials.silicon", "ae2:certus_quartz_dust" to "ae2:materials.certusQuartzDust",
            "ae2:certus_quartz_crystal" to "ae2:materials.certusQuartzCrystal", "ae2:fluix_dust" to "ae2:materials.fluixDust", "ae2:fluix_crystal" to "ae2:materials.fluixCrystal",
            "ae2:logic_processor" to "ae2:materials.logicProcessor", "ae2:calculation_processor" to "ae2:materials.calcProcessor", "ae2:engineering_processor" to "ae2:materials.engProcessor",
            "ae2:quartz_vibrant_glass" to "ae2:blocks.quartzVibrantGlass", "ae2:inscriber" to "ae2:blocks.inscriber",
            "minecraft:nether_quartz_ore" to "minecraft:quartz_ore", "ae2:annihilation_core" to "ae2:materials.annihilationCore", "ae2:formation_core" to "ae2:materials.formationCore",
            "ae2:quartz_glass" to "ae2:blocks.quartzGlass", "ae2:energy_acceptor" to "ae2:blocks.energyAcceptor", "ae2:charged_certus_quartz_crystal" to "ae2:materials.certusQuartzCrystalCharged",
            "ae2:sky_dust" to "ae2:materials.skyDust", "ae2:matter_ball" to "ae2:materials.matterBall", "ae2:storage_bus" to "ae2:parts.storageBus", "ae2:pattern_access_terminal" to "ae2:parts.interfaceTerminal", "ae2:wireless_terminal" to "ae2:items.wirelessTerminal")
        fun name(of: Any?) = (of as Map<*, *>).let { if ("tag" in it) "#" + it["tag"] else it["item"] as String }
        fun old(of: Any?) = name(of).let { oldest[it] ?: if (it.startsWith("ae2_gvt:") || it.startsWith("minecraft:")) it else error("$it: what is that in $minecraft?") }
        fun part(of: Any?): Any = name(of).let { if (number >= 260100) it else if (it.startsWith("#")) mapOf("tag" to if (number == 2001) forge[it.drop(1)] ?: it.drop(1) else it.drop(1)) else mapOf("item" to it) }
        // the mod's own kinds, read by the bridge: the same everywhere but for the names of what goes in
        val own = mutableListOf<Any>()
        for (path in content.resolve("own_recipes.txt").readLines().filter { it.isNotBlank() }) {
            @Suppress("UNCHECKED_CAST")
            val json = slurper.parseText(source("data/$ns/recipe/$path.json").readText().replace("lumina_multiblock:", "$ns:").let {
                // one interface was both: the stock assembly would take the very same things as the pattern assembly
                if (number < 1300 && path == "factory/stock_assembly") it.replace("ae2:interface", "ae2:storage_bus") else it
            }) as MutableMap<String, Any?>
            val kind = (json.remove("type") as String).substringAfter(":")
            fun named(of: Any?): Any? = when {
                of is List<*> -> of.map(::named)
                number < 1300 && of is Map<*, *> && "id" in of && of["id"].toString().startsWith("ae2:") -> of + ("id" to old(mapOf("item" to of["id"])))
                of is Map<*, *> && ("item" in of || "tag" in of) -> if (number < 1300) mapOf("item" to old(of), "count" to (of["count"] ?: 1))
                    else if (number == 2001 && "tag" in of) of + ("tag" to (forge[of["tag"]] ?: of["tag"])) else of
                else -> of
            }
            json.remove("neoforge:conditions")
            if (kind == "mining_rock") {     // plain names
                fun plain(of: Any?) = if (number < 1300) old(mapOf("item" to of)) else of as String
                json["rock"] = plain(json["rock"])
                json["ores"] = (json["ores"] as List<*>).map { mapOf("item" to plain(it)) }
            }
            val out = if (kind == "mining_rock") json + ("id" to path) else json.mapValues { named(it.value) } + ("id" to path)
            if (number < 1300)
                own += out + ("kind" to kind)
            else
                write("data/$ns/gvt_recipe/$kind/${path.substringAfterLast("/")}.json", JsonOutput.toJson(out))
        }
        if (number < 1300)
            write("$ns/gvt_recipe.json", JsonOutput.toJson(own))
        if (number < 1300)      // our tags are names of the ore dictionary
            content.resolve("data/$ns/worldgen/structure_set").listFiles()!!.forEach { write("$ns/structure_set/${it.name}", it.readText()) }
        if (number < 1300)
            write("$ns/tags.json", JsonOutput.toJson(content.resolve("data/$ns/tags/item").let { all -> all.walkTopDown().filter { it.isFile }.sorted().associateBy { "$ns:" + it.relativeTo(all).invariantSeparatorsPath.removeSuffix(".json") } }.mapValues { (_, file) -> read(file)["values"] }))
        val listedOld = mutableListOf<Any>()
        for (path in recipes) {
            val json = read(source("data/$ns/recipe/$path.json"))
            json.remove("neoforge:conditions")
            if (json["type"] == "ae2:storage_cell_upgrade") {      // AE2's own kind, which its older versions do not have
                if (number >= 2100)
                    write("data/$ns/recipe/$path.json", JsonOutput.toJson(json))
                continue
            }
            val result = json["result"] as Map<*, *>
            fun parts(each: (Any?) -> Any) {
                (json["key"] as Map<*, *>?)?.let { json["key"] = it.mapValues { (_, v) -> each(v) } }
                json["ingredients"]?.let { json["ingredients"] = if (it is Map<*, *>) it.mapValues { (_, v) -> each(v) } else (it as List<*>).map(each) }
                json["ingredient"]?.let { json["ingredient"] = each(it) }
            }
            if (number < 1300) {
                if (json["type"] == "minecraft:stonecutting")
                    continue        // there is no such thing yet
                parts(::old)
                listedOld += json.filterKeys { it in setOf("type", "key", "pattern", "ingredients", "mode") } + mapOf("name" to path, "result" to result["id"], "count" to (result["count"] ?: 1))
                continue
            }
            parts(::part)
            if (number == 2001)
                if (json["type"] == "minecraft:stonecutting") {
                    json["result"] = result["id"]
                    json["count"] = result["count"] ?: 1
                } else
                    json["result"] = mapOf("item" to result["id"], "count" to (result["count"] ?: 1))
            write("data/$ns/${if (number == 2001) "recipes" else "recipe"}/$path.json", JsonOutput.toJson(json))
        }
        if (number < 1300)
            write("$ns/recipes.json", JsonOutput.toJson(listedOld))
        write("$ns/recipes.txt", recipes.filter { read(source("data/$ns/recipe/$it.json"))["type"].let { type -> (number >= 1300 || type != "minecraft:stonecutting") && (number >= 2100 || type != "ae2:storage_cell_upgrade") } }.joinToString("\n"))
        if (number == 2001) {       // folders and names had other names
            to.resolve("data").walkBottomUp().filter { it.isDirectory && it.parentFile.name == "tags" && it.name in setOf("block", "item") }.toList().forEach { it.renameTo(it.resolveSibling(it.name + "s")) }
            to.resolve("data/c/tags/blocks/budding_blocks.json").let { it.copyTo(to.resolve("data/forge/tags/blocks/budding.json")) }
            to.resolve("data/c").deleteRecursively()
        }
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
