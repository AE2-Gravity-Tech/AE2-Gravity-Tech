package com.lumina.ae2_gvt.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The balance of the machines and holes. The server sends it to who joins, so screens, JEI and EMI show its numbers (the file is
 * ae2_gvt-server.toml). What a single recipe takes and makes is in the recipe's own JSON.
 */
public final class ServerConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue FUSION_OUTPUT_LIMIT, FUSION_AMBIENT, FUSION_KELVIN_PER_FE, FUSION_HEATING_RATE;
    public static final ForgeConfigSpec.DoubleValue ELEVATOR_COMMON, ELEVATOR_PRECIOUS, ELEVATOR_SPEEDUP;
    public static final ForgeConfigSpec.IntValue ELEVATOR_LINES;
    public static final ForgeConfigSpec.IntValue PARALLEL_COST, PARALLEL_DOUBLING;
    public static final ForgeConfigSpec.LongValue FACTORY_ENERGY, FACTORY_INPUT, LARGE_FACTORY_ENERGY;
    public static final ForgeConfigSpec.IntValue MULTIBLOCK_ENERGY;
    public static final ForgeConfigSpec.IntValue HOLE_STAGE_GRAVITONS, HOLE_BLAST_GRAVITONS, HOLE_GROWTH_ODDS, COLLECTOR_RANGE, DETECTOR_CHUNKS;
    public static final ForgeConfigSpec.IntValue WIRELESS_RANGE, CELL_TYPES;
    public static final ForgeConfigSpec.DoubleValue BLACK_HOLE_DISK_DRAIN;

    static {
        BUILDER.comment("Fusion generator").push("fusion");
        FUSION_OUTPUT_LIMIT = BUILDER.comment("The most FE/t it gives, as a multiple of what the recipe gives at just the temperature it needs")
                .defineInRange("outputLimit", 4.0, 0.0, 1_000_000.0);
        FUSION_AMBIENT = BUILDER.comment("Temperature (K) of a chamber without power")
                .defineInRange("ambientTemperature", 1500.0, 0.0, 1_000_000.0);
        FUSION_KELVIN_PER_FE = BUILDER.comment("Kelvin that every FE/t put in adds to the temperature it settles at. It also sets the FE a recipe gives:",
                "less here means more FE for the same recipe temperature")
                .defineInRange("kelvinPerFe", 0.0005, 0.000000001, 1000.0);
        FUSION_HEATING_RATE = BUILDER.comment("How fast it heats up and cools down: the part of the way to its temperature it goes in a tick")
                .defineInRange("heatingRate", 0.01, 0.00001, 1.0);
        BUILDER.pop();

        BUILDER.comment("Space elevator. Probes, amounts, time and FE are in the ae2_gvt:space_mining recipes, rocks in the ae2_gvt:mining_rock ones")
                .push("elevator");
        ELEVATOR_COMMON = BUILDER.comment("Ores with at least this many blocks per chunk in a normal world take the gravity probe (after a change: /reload)")
                .defineInRange("commonOre", 100.0, 0.0, 1_000_000.0);
        ELEVATOR_PRECIOUS = BUILDER.comment("Ores with at least this many take the anti-gravity probe, rarer ones the paradox probe (after a change: /reload)")
                .defineInRange("preciousOre", 10.0, 0.0, 1_000_000.0);
        ELEVATOR_SPEEDUP = BUILDER.comment("How many times faster a run is for each grade the probe is above what the ore needs")
                .defineInRange("speedPerGrade", 2.0, 1.0, 1000.0);
        ELEVATOR_LINES = BUILDER.comment("Different recipes at once (after a change: load the world again)")
                .defineInRange("recipesAtOnce", 8, 1, 64);
        BUILDER.pop();

        BUILDER.comment("Factories and other multiblock machines").push("factories");
        PARALLEL_COST = BUILDER.comment("Large Gravity Factory: gravitons, and as many anti-gravitons, per running tick for each of the first doublings of the parallel")
                .defineInRange("parallelCost", 32, 1, 1_000_000);
        PARALLEL_DOUBLING = BUILDER.comment("Large Gravity Factory: after this many doublings the next ones cost twice as much each")
                .defineInRange("parallelCostDoublesEvery", 16, 1, 1024);
        LARGE_FACTORY_ENERGY = BUILDER.comment("Large Gravity Factory: FE it holds, times its parallel")
                .defineInRange("largeFactoryEnergy", 10_000_000L, 1L, 1_000_000_000_000L);
        FACTORY_ENERGY = BUILDER.comment("Gravity Processing Factory: FE it holds, times its parallel")
                .defineInRange("factoryEnergy", 10_000_000L, 1L, 1_000_000_000_000L);
        FACTORY_INPUT = BUILDER.comment("Gravity Processing Factory: FE/t it takes in, times its parallel")
                .defineInRange("factoryInput", 1_000_000L, 1L, 1_000_000_000_000L);
        MULTIBLOCK_ENERGY = BUILDER.comment("Graviton Collider and Space Elevator: FE they hold")
                .defineInRange("multiblockEnergy", 2_000_000_000, 1, Integer.MAX_VALUE);
        BUILDER.pop();

        BUILDER.comment("Black and white holes").push("holes");
        HOLE_STAGE_GRAVITONS = BUILDER.comment("Gravitons (white hole: anti-gravitons) let go by every stage a crystal on it grows")
                .defineInRange("gravitonsPerStage", 16, 0, 1_000_000);
        HOLE_BLAST_GRAVITONS = BUILDER.comment("Gravitons (white hole: anti-gravitons) let go when it is blown up")
                .defineInRange("gravitonsOnExplosion", 128, 0, 1_000_000);
        HOLE_GROWTH_ODDS = BUILDER.comment("A crystal grows on one in this many random ticks of the hole; 1 is the fastest")
                .defineInRange("growthOneIn", 5, 1, 100_000);
        COLLECTOR_RANGE = BUILDER.comment("Graviton Collector: blocks from a hole, along each axis, within which it catches gravitons")
                .defineInRange("collectorRange", 16, 1, 512);
        DETECTOR_CHUNKS = BUILDER.comment("Gravity Wave Detector: chunks around the player it looks for black holes in; much more makes it slower")
                .defineInRange("detectorChunks", 64, 1, 512);
        BUILDER.pop();

        BUILDER.comment("ME network").push("network");
        WIRELESS_RANGE = BUILDER.comment("Machine Linker: blocks between a machine and what it is linked to")
                .defineInRange("machineLinkRange", 64, 1, 4096);
        CELL_TYPES = BUILDER.comment("Universal storage cells: types one holds")
                .defineInRange("universalCellTypes", 256, 1, 4096);
        BLACK_HOLE_DISK_DRAIN = BUILDER.comment("Black hole disk: AE/t it takes in a drive")
                .defineInRange("blackHoleDiskDrain", 10.0, 0.0, 1_000_000.0);
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {
    }

    /** The default while no world is loaded. */
    public static <T> T of(ForgeConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}
