package com.lumina.ae2_gvt;

import com.lumina.bridge.Platform;
import com.lumina.bridge.recipe.Synced;
import com.lumina.corelib.settings.Setting;
import com.lumina.corelib.settings.SettingsFile;
import com.lumina.twinstar.algorithm.execution.ExecutionSettings;

/**
 * What whoever runs a server may change, in the files and by the names the mod for 1.21.1 has them. Its players go by the server's.
 */
public final class Settings {
    private static Platform platform;
    public static final SettingsFile COMMON = new SettingsFile((what, why) -> platform.warn(what, why));
    public static final SettingsFile SERVER = new SettingsFile((what, why) -> platform.warn(what, why));
    public static final Setting CRYSTAL_OUTPUT, PARADOX_DUST_MULTIPLIER, DUST_BURN_TICKS, GRAVITON_OUTPUT, GRAVITON_TICKS, ACCRETION_OUTPUT, ACCRETION_PER_HOLE, GUI_POLL_TICKS, TOOL_DELAY_TICKS, FORCED_IDLE_MINUTES, FORCED_MAX_JOBS, LINK_ALL_RADIUS, LINK_ALL_MAX, REAL_CRAFTING, CPU_PERF_PANEL, FUSION_OUTPUT_BUFFER, FLIGHT_INTERVAL, MAX_HEALTH_BONUS, STRENGTH_BONUS, ATTACK_SPEED_BONUS, MOVE_SPEED_BONUS, SWIM_SPEED_BONUS, JUMP_BONUS, STEP_BONUS, LUCK_BONUS, REACH_BONUS, DAMAGE_REDUCTION, THORNS_DAMAGE, EVASION_CHANCE, UNDYING_HEALTH, UNDYING_COOLDOWN, MAGNET_RANGE, DASH_SPEED, DASH_COOLDOWN, STOCK_COST, RECHARGE_FE, PICK_CRAFT_AMOUNT, ARMOR_LINK_RANGE;
    public static final Setting FUSION_OUTPUT_LIMIT, FUSION_AMBIENT, FUSION_KELVIN_PER_FE, FUSION_HEATING_RATE, ELEVATOR_COMMON, ELEVATOR_PRECIOUS, ELEVATOR_SPEEDUP, ELEVATOR_LINES, PARALLEL_COST, PARALLEL_DOUBLING, LARGE_FACTORY_ENERGY, FACTORY_ENERGY, FACTORY_INPUT, MULTIBLOCK_ENERGY, HOLE_STAGE_GRAVITONS, HOLE_BLAST_GRAVITONS, HOLE_GROWTH_ODDS, COLLECTOR_RANGE, DETECTOR_CHUNKS, WIRELESS_RANGE, CELL_TYPES, BLACK_HOLE_DISK_DRAIN;

    static {
        COMMON.section("generators", "Generators");
        CRYSTAL_OUTPUT = COMMON.whole("crystalOutput", 2_000L, 0L, Long.MAX_VALUE, "Crystal Dust Generator: FE/t burning gravity or anti-gravity dust");
        PARADOX_DUST_MULTIPLIER = COMMON.real("paradoxDustMultiplier", 2.0, 0.0, 1000.0, "Crystal Dust Generator: paradox dust makes this many times the output");
        DUST_BURN_TICKS = COMMON.whole("dustBurnTicks", 40, 1, 72_000, "Crystal Dust Generator: ticks one dust burns");
        GRAVITON_OUTPUT = COMMON.whole("gravitonOutput", 200_000L, 0L, Long.MAX_VALUE, "Graviton Generator: FE/t while it has a graviton to burn");
        GRAVITON_TICKS = COMMON.whole("gravitonTicks", 20, 1, 72_000, "Graviton Generator: ticks one graviton or anti-graviton burns");
        ACCRETION_OUTPUT = COMMON.whole("accretionOutput", 1_000_000L, 0L, Long.MAX_VALUE, "Accretion Generator: FE/t next to a white hole");
        ACCRETION_PER_HOLE = COMMON.whole("accretionPerHole", 4, 1, 6, "Accretion Generator: how many one white hole feeds in full (more share it)");
        COMMON.section("machines", "Twin-star machines");
        GUI_POLL_TICKS = COMMON.whole("guiPollTicks", 1, 1, 1200, "How often (ticks) a machine that takes items only through a GUI (a forge, Immersive Engineering's alloy smelter) is looked into for its products");
        TOOL_DELAY_TICKS = COMMON.whole("toolDelayTicks", 1, 0, 200, "How long (ticks) such a machine is left alone between its last material and the tool right-click");
        FORCED_IDLE_MINUTES = COMMON.whole("forcedIdleMinutes", 30, 1, 10_080, "Forced orders (start although materials are missing): minutes a job that still lacks materials may make no progress before it is cancelled and gives everything back");
        FORCED_MAX_JOBS = COMMON.whole("forcedMaxJobs", 4, 1, 64, "Forced orders: the most that may wait for missing materials at once on one hub");
        LINK_ALL_RADIUS = COMMON.whole("linkAllRadius", 16, 1, 64, "Machine Linker, Ctrl + right click: links every block of the same kind within this many blocks of the one clicked");
        LINK_ALL_MAX = COMMON.whole("linkAllMax", 64, 1, 512, "Machine Linker, Ctrl + right click: the most machines one click links");
        REAL_CRAFTING = COMMON.flag("realCrafting", false, "Crafting-table patterns the twin-star hub finishes itself: false = it takes the materials and gives what the pattern was written with;\ntrue = it runs the real recipe with the items it actually uses, so tools that wear, tools that do not, and buckets leave what the recipe says");
        CPU_PERF_PANEL = COMMON.flag("cpuPerfPanel", true, "Crafting status screens: false = the server no longer measures and sends the memory and speed panel of hub jobs\n(saves a little server time per open screen; the panel disappears)");
        COMMON.section("fusion", "Fusion generator");
        FUSION_OUTPUT_BUFFER = COMMON.whole("outputBuffer", 1_000_000_000_000L, 0L, Long.MAX_VALUE, "How much of the energy a reaction gives back the energy ports hold for cables to draw (FE);\nwhat does not fit goes to the ME network");
        COMMON.section("armor", "Antigravity armor");
        FLIGHT_INTERVAL = COMMON.whole("flightInterval", 5, 1, 72_000, "Flying: ticks between the anti-gravitons it takes from the linked network");
        MAX_HEALTH_BONUS = COMMON.real("maxHealthBonus", 8.0, 0.0, 1000.0, "Max health module: health added");
        STRENGTH_BONUS = COMMON.real("strengthBonus", 3.0, 0.0, 1000.0, "Strength module: attack damage added");
        ATTACK_SPEED_BONUS = COMMON.real("attackSpeedBonus", 1.0, 0.0, 100.0, "Attack speed module: attack speed added");
        MOVE_SPEED_BONUS = COMMON.real("moveSpeedBonus", 0.3, 0.0, 10.0, "Move speed module: fraction added (0.3 = +30%)");
        SWIM_SPEED_BONUS = COMMON.real("swimSpeedBonus", 0.5, 0.0, 10.0, "Swim speed module: fraction added");
        JUMP_BONUS = COMMON.real("jumpBonus", 0.25, 0.0, 10.0, "Jump height module: jump strength added (a jump is 0.42)");
        STEP_BONUS = COMMON.real("stepBonus", 0.5, 0.0, 10.0, "Step assist module: step height added (0.6 is a vanilla step)");
        LUCK_BONUS = COMMON.real("luckBonus", 2.0, 0.0, 100.0, "Luck module: luck added");
        REACH_BONUS = COMMON.real("reachBonus", 3.0, 0.0, 100.0, "Reach module: blocks added to the reach for blocks and entities");
        DAMAGE_REDUCTION = COMMON.real("damageReduction", 3.0, 0.0, 1000.0, "Damage reduction module: points taken off every hit");
        THORNS_DAMAGE = COMMON.real("thornsDamage", 4.0, 0.0, 1000.0, "Thorns module: damage done back to a melee attacker");
        EVASION_CHANCE = COMMON.real("evasionChance", 0.15, 0.0, 1.0, "Evasion module: chance that a hit does nothing");
        UNDYING_HEALTH = COMMON.real("undyingHealth", 0.5, 0.01, 1.0, "Undying module: fraction of the health left after a deadly hit");
        UNDYING_COOLDOWN = COMMON.whole("undyingCooldown", 2400, 0, 1_728_000, "Undying module: ticks before it can save again");
        MAGNET_RANGE = COMMON.whole("magnetRange", 8, 1, 64, "Magnet module: blocks in which it pulls items and experience");
        DASH_SPEED = COMMON.real("dashSpeed", 1.8, 0.1, 20.0, "Dash module: speed of the dash");
        DASH_COOLDOWN = COMMON.whole("dashCooldown", 30, 0, 72_000, "Dash module: ticks between dashes");
        STOCK_COST = COMMON.real("stockCost", 0.2, 0.0, 10_000.0, "Auto stock and pick craft modules: AE taken from the network for every item brought");
        RECHARGE_FE = COMMON.real("rechargeFe", 20_000.0, 0.0, 1_000_000_000.0, "Recharge module: FE a carried item is charged by per second (2 FE = 1 AE from the network)");
        PICK_CRAFT_AMOUNT = COMMON.whole("pickCraftAmount", 1, 1, 100_000, "Pick craft module: the amount the order screen starts with when the network has none");
        ARMOR_LINK_RANGE = COMMON.flag("armorLinkRange", false, "Armor link: true = the wearer must be within the range of an access point of the network (as a wireless terminal);\nfalse = a linked piece reaches its network from anywhere, in any dimension, as long as the access point it is linked to is loaded");
        SERVER.section("fusion", "Fusion generator");
        FUSION_OUTPUT_LIMIT = SERVER.real("outputLimit", 4.0, 0.0, 1_000_000.0, "The most FE/t it gives, as a multiple of what the recipe gives at just the temperature it needs");
        FUSION_AMBIENT = SERVER.real("ambientTemperature", 1500.0, 0.0, 1_000_000.0, "Temperature (K) of a chamber without power");
        FUSION_KELVIN_PER_FE = SERVER.real("kelvinPerFe", 0.0005, 0.000000001, 1000.0, "Kelvin that every FE/t put in adds to the temperature it settles at. It also sets the FE a recipe gives:\nless here means more FE for the same recipe temperature");
        FUSION_HEATING_RATE = SERVER.real("heatingRate", 0.01, 0.00001, 1.0, "How fast it heats up and cools down: the part of the way to its temperature it goes in a tick");
        SERVER.section("elevator", "Space elevator. Probes, amounts, time and FE are in the ae2_gvt:space_mining recipes, rocks in the ae2_gvt:mining_rock ones");
        ELEVATOR_COMMON = SERVER.real("commonOre", 100.0, 0.0, 1_000_000.0, "Ores with at least this many blocks per chunk in a normal world take the gravity probe (after a change: /reload)");
        ELEVATOR_PRECIOUS = SERVER.real("preciousOre", 10.0, 0.0, 1_000_000.0, "Ores with at least this many take the anti-gravity probe, rarer ones the paradox probe (after a change: /reload)");
        ELEVATOR_SPEEDUP = SERVER.real("speedPerGrade", 2.0, 1.0, 1000.0, "How many times faster a run is for each grade the probe is above what the ore needs");
        ELEVATOR_LINES = SERVER.whole("recipesAtOnce", 8, 1, 64, "Different recipes at once (after a change: load the world again)");
        SERVER.section("factories", "Factories and other multiblock machines");
        PARALLEL_COST = SERVER.whole("parallelCost", 32, 1, 1_000_000, "Large Gravity Factory: gravitons, and as many anti-gravitons, per running tick for each of the first doublings of the parallel");
        PARALLEL_DOUBLING = SERVER.whole("parallelCostDoublesEvery", 16, 1, 1024, "Large Gravity Factory: after this many doublings the next ones cost twice as much each");
        LARGE_FACTORY_ENERGY = SERVER.whole("largeFactoryEnergy", 10_000_000L, 1L, 1_000_000_000_000L, "Large Gravity Factory: FE it holds, times its parallel");
        FACTORY_ENERGY = SERVER.whole("factoryEnergy", 10_000_000L, 1L, 1_000_000_000_000L, "Gravity Processing Factory: FE it holds, times its parallel");
        FACTORY_INPUT = SERVER.whole("factoryInput", 1_000_000L, 1L, 1_000_000_000_000L, "Gravity Processing Factory: FE/t it takes in, times its parallel");
        MULTIBLOCK_ENERGY = SERVER.whole("multiblockEnergy", 2_000_000_000, 1, Integer.MAX_VALUE, "Graviton Collider and Space Elevator: FE they hold");
        SERVER.section("holes", "Black and white holes");
        HOLE_STAGE_GRAVITONS = SERVER.whole("gravitonsPerStage", 16, 0, 1_000_000, "Gravitons (white hole: anti-gravitons) let go by every stage a crystal on it grows");
        HOLE_BLAST_GRAVITONS = SERVER.whole("gravitonsOnExplosion", 128, 0, 1_000_000, "Gravitons (white hole: anti-gravitons) let go when it is blown up");
        HOLE_GROWTH_ODDS = SERVER.whole("growthOneIn", 5, 1, 100_000, "A crystal grows on one in this many random ticks of the hole; 1 is the fastest");
        COLLECTOR_RANGE = SERVER.whole("collectorRange", 16, 1, 512, "Graviton Collector: blocks from a hole, along each axis, within which it catches gravitons");
        DETECTOR_CHUNKS = SERVER.whole("detectorChunks", 64, 1, 512, "Gravity Wave Detector: chunks around the player it looks for black holes in; much more makes it slower");
        SERVER.section("network", "ME network");
        WIRELESS_RANGE = SERVER.whole("machineLinkRange", 64, 1, 4096, "Machine Linker: blocks between a machine and what it is linked to");
        CELL_TYPES = SERVER.whole("universalCellTypes", 256, 1, 4096, "Universal storage cells: types one holds");
        BLACK_HOLE_DISK_DRAIN = SERVER.real("blackHoleDiskDrain", 10.0, 0.0, 1_000_000.0, "Black hole disk: AE/t it takes in a drive");
    }

    private Settings() {
    }

    static void start(Platform game) {
        platform = game;
        read();
        Synced.add("settings", () -> COMMON.tell().put("server", SERVER.tell()), said -> {
            COMMON.told(said);
            SERVER.told(said.getData("server"));
        });
    }

    /** Again too, whenever a world starts. */
    static void read() {
        COMMON.open(platform.configFolder().resolve(GravityTech.ID + "-common.toml"));
        SERVER.open(platform.configFolder().resolve(GravityTech.ID + "-server.toml"));
        ExecutionSettings.set(GUI_POLL_TICKS.number(), TOOL_DELAY_TICKS.number());
        ExecutionSettings.setForced(FORCED_IDLE_MINUTES.number() * 60L, FORCED_MAX_JOBS.number());
        ExecutionSettings.setCpuReport(CPU_PERF_PANEL.on());
        ExecutionSettings.setRealCrafting(REAL_CRAFTING.on());
    }
}
