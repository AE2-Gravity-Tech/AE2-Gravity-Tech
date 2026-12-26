package com.lumina.ae2_gvt.blocks;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.budding.BuddingParadox;
import com.lumina.ae2_gvt.blocks.cpu.DummyTwinStarCPU;
import com.lumina.ae2_gvt.annihilation.AnnihilationTntBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Blocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AE2GravityTech.MODID);

    public static final DeferredBlock<GravityConstrainer> GRAVITY_CONSTRAINER = BLOCKS.registerBlock(
            "gravity_constrainer", GravityConstrainer::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<GravitonCollector> GRAVITON_COLLECTOR = BLOCKS.registerBlock(
            "graviton_collector", GravitonCollector::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<AnnihilationTntBlock> ANNIHILATION_TNT = BLOCKS.registerBlock("annihilation_tnt", AnnihilationTntBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instabreak().sound(SoundType.GRASS).ignitedByLava());

    public static final DeferredBlock<MachineAccessBlock> MACHINE_ACCESS_BLOCK = BLOCKS.registerBlock("machine_access_block", MachineAccessBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL));

    public static final DeferredBlock<Block> MACHINE_FRAME = BLOCKS.registerSimpleBlock("machine_frame",
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL));
    public static final DeferredBlock<StructureFrameBlock> STRUCTURE_FRAME = BLOCKS.registerBlock(
            "structure_frame", StructureFrameBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.2f, 11f).sound(SoundType.METAL));

    private static BlockBehaviour.Properties crystalFrame(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.2f, 11f).sound(SoundType.METAL).noOcclusion()
                .isValidSpawn((s, l, p, e) -> false)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false);
    }
    /** Shines, as the vibrant quartz glass it is made of. */
    private static BlockBehaviour.Properties crystalGlass() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1.5f, 11f).sound(SoundType.GLASS).lightLevel(s -> 15).noOcclusion()
                .isValidSpawn((s, l, p, e) -> false)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false);
    }

    /** Building blocks of each crystal. The paradox casing and glass are with the large gravity factory, which is built of them. */
    public static final DeferredBlock<CrystalFrameBlock> GRAVITY_FRAME = BLOCKS.registerBlock("gravity_frame", CrystalFrameBlock::new, crystalFrame(MapColor.COLOR_BLACK));
    public static final DeferredBlock<CrystalFrameBlock> ANTIGRAVITY_FRAME = BLOCKS.registerBlock("antigravity_frame", CrystalFrameBlock::new, crystalFrame(MapColor.QUARTZ));
    public static final DeferredBlock<CrystalFrameBlock> PARADOX_FRAME = BLOCKS.registerBlock("paradox_frame", CrystalFrameBlock::new, crystalFrame(MapColor.COLOR_PURPLE));
    public static final DeferredBlock<Block> GRAVITY_MACHINE_CASING = BLOCKS.registerSimpleBlock("gravity_machine_casing",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.2f, 11f).sound(SoundType.METAL));
    public static final DeferredBlock<Block> ANTIGRAVITY_MACHINE_CASING = BLOCKS.registerSimpleBlock("antigravity_machine_casing",
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.2f, 11f).sound(SoundType.METAL));

    /** The fusion tower's curves. */
    public static final DeferredBlock<StairBlock> ANTIGRAVITY_MACHINE_CASING_STAIRS = BLOCKS.registerBlock("antigravity_machine_casing_stairs",
            p -> new StairBlock(ANTIGRAVITY_MACHINE_CASING.get().defaultBlockState(), p),
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.2f, 11f).sound(SoundType.METAL));
    public static final DeferredBlock<SlabBlock> ANTIGRAVITY_MACHINE_CASING_SLAB = BLOCKS.registerBlock("antigravity_machine_casing_slab", SlabBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.2f, 11f).sound(SoundType.METAL));

    public static final DeferredBlock<BuddingParadox> ALMOST_FLAWLESS_BUDDING_PARADOX = Blocks.BLOCKS.registerBlock(
            "almost_flawless_budding_paradox", BuddingParadox::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 5.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).randomTicks());
    public static final DeferredBlock<BuddingParadox> FLAWED_BUDDING_PARADOX = Blocks.BLOCKS.registerBlock(
            "flawed_budding_paradox", BuddingParadox::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 5.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).randomTicks());
    public static final DeferredBlock<BuddingParadox> CHIPPED_BUDDING_PARADOX = Blocks.BLOCKS.registerBlock(
            "chipped_budding_paradox", BuddingParadox::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 5.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).randomTicks());
    public static final DeferredBlock<BuddingParadox> DAMAGED_BUDDING_PARADOX = Blocks.BLOCKS.registerBlock(
            "damaged_budding_paradox", BuddingParadox::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 5.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).randomTicks());

    public static final DeferredBlock<GravityFactory> GRAVITY_FACTORY = Blocks.BLOCKS.registerBlock(
            "gravity_processing_factory", GravityFactory::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<FusionController> FUSION_CONTROLLER = BLOCKS.registerBlock("fusion_controller",
            FusionController::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL)
                    .lightLevel(s -> s.getValue(FusionController.FORMED) ? 15 : 0).noOcclusion());
    public static final DeferredBlock<CrystalGlassBlock> GRAVITY_WINDOW = BLOCKS.registerBlock("gravity_window", CrystalGlassBlock::new, crystalGlass());
    public static final DeferredBlock<CrystalGlassBlock> ANTIGRAVITY_WINDOW = BLOCKS.registerBlock("antigravity_window", CrystalGlassBlock::new, crystalGlass());

    public static final DeferredBlock<EnergyPortBlock> ENERGY_PORT = BLOCKS.registerBlock("energy_port", EnergyPortBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL));

    public static final DeferredBlock<com.lumina.ae2_gvt.storage.WhiteHoleEnergyCellBlock> WHITE_HOLE_ENERGY_CELL = BLOCKS.registerBlock(
            "white_hole_energy_cell", com.lumina.ae2_gvt.storage.WhiteHoleEnergyCellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL));

    private static BlockBehaviour.Properties generatorProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL);
    }
    public static final DeferredBlock<GeneratorBlock> CRYSTAL_GENERATOR = BLOCKS.registerBlock("crystal_generator",
            p -> new GeneratorBlock(com.lumina.ae2_gvt.blockentities.PowerGeneratorBlockEntity.Kind.CRYSTAL, p), generatorProps());
    /** The flywheel and the cage are not whole cubes: what is behind them is drawn, and light and sight go through. */
    private static BlockBehaviour.Properties openGeneratorProps() {
        return generatorProps().noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)
                .isRedstoneConductor((s, l, p) -> false);
    }
    public static final DeferredBlock<GeneratorBlock> GRAVITON_GENERATOR = BLOCKS.registerBlock("graviton_generator",
            p -> new GeneratorBlock(com.lumina.ae2_gvt.blockentities.PowerGeneratorBlockEntity.Kind.GRAVITON, p), openGeneratorProps());
    public static final DeferredBlock<GeneratorBlock> ACCRETION_GENERATOR = BLOCKS.registerBlock("accretion_generator",
            p -> new GeneratorBlock(com.lumina.ae2_gvt.blockentities.PowerGeneratorBlockEntity.Kind.ACCRETION, p), openGeneratorProps());

    public static final DeferredBlock<DummyTwinStarCPU> TWINSTAR_CPU = Blocks.BLOCKS.registerBlock(
            "dummy_twinstar_cpu", DummyTwinStarCPU::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.2f, 11f).sound(SoundType.METAL));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
