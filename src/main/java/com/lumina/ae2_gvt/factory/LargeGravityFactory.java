package com.lumina.ae2_gvt.factory;

import java.util.List;
import java.util.function.Supplier;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.hub.HubUnits;
import com.lumina.ae2_gvt.storage.BlackHoleCell;
import com.lumina.ae2_gvt.storage.FeEnergy;
import com.lumina.lmb.api.MultiblockParts;
import com.lumina.lmb.api.BlockMatchers;
import com.lumina.lmb.api.FormedLooks;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.assembly.Assemblies;
import com.lumina.lmb.assembly.AssemblyContent;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;
import com.lumina.ae2_gvt.reg.DeferredBlock;
import com.lumina.ae2_gvt.reg.DeferredItem;

/**
 * The large gravity factory (大型引力加工工廠) for the lumina-multiblock lib: 3x3 and four high.
 * <ul>
 *   <li>bottom and top layer: paradox machine casing, the controller in the middle of the bottom layer's front;
 *       any casing may be a pattern assembly instead, which is where the orders come in, or a stock assembly, for work
 *       without orders</li>
 *   <li>the two layers between: a ring of paradox windows round two black hole cores</li>
 * </ul>
 * No model of the whole machine: every block keeps its look and the casings and windows join. Once it is
 * complete only the two cores are hidden, and the client draws the black hole between them.
 */
public final class LargeGravityFactory {
    public static final String ID = AE2GravityTech.MODID + ":large_gravity_factory";
    static final int WIDTH = 3, HEIGHT = 4;
    private static final int MID = WIDTH / 2, FRONT = WIDTH - 1;
    private static final String CORE_ROLE = "core";

    public static final DeferredBlock<LargeGravityFactoryBlock> CONTROLLER = AE2GravityTech.BLOCKS.registerBlock("large_gravity_factory",
            LargeGravityFactoryBlock::new, metal().noOcclusion());   // the screen is set back, so it is no full cube
    public static final DeferredBlock<Block> CASING = AE2GravityTech.BLOCKS.registerSimpleBlock("paradox_machine_casing", metal());
    public static final DeferredBlock<ParadoxWindowBlock> WINDOW = AE2GravityTech.BLOCKS.registerBlock("paradox_window",
            ParadoxWindowBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1.5f, 11f).sound(SoundType.GLASS).lightLevel(s -> 15)
                    .noOcclusion()
                    .isValidSpawn((s, l, p, e) -> false)
                    .isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false));

    static {
        MultiblockParts.controller(AE2GravityTech.ITEMS.registerSimpleBlockItem("large_gravity_factory", CONTROLLER));
    }

    public static final DeferredItem<BlockItem> CASING_ITEM = AE2GravityTech.ITEMS.registerSimpleBlockItem("paradox_machine_casing", CASING);
    public static final DeferredItem<BlockItem> WINDOW_ITEM = AE2GravityTech.ITEMS.registerSimpleBlockItem("paradox_window", WINDOW);

    private LargeGravityFactory() {
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.2f, 11f).sound(SoundType.METAL);
    }

    /** Called from mod construction: registers the blocks (static fields), the definition and the commands. */
    public static void register() {
        Role<BlockState> controller = role("controller", CONTROLLER);
        Role<BlockState> casing = Role.of("casing", s -> s.is(CASING.get()) || s.is(AssemblyContent.PATTERN.get()) || s.is(AssemblyContent.STOCK.get())
                ? Match.of(BlockMatchers.id(s)) : null);
        RoleBlocks.prefer(casing, CASING::get);
        Role<BlockState> window = role("window", WINDOW);
        Role<BlockState> core = role(CORE_ROLE, () -> HubUnits.BLACK_HOLE_CORE.get().getBlock());
        RoleField.Builder<BlockState> b = RoleField.builder(WIDTH, HEIGHT, WIDTH);
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    boolean middle = x == MID && z == MID;
                    b.set(x, y, z, y == 0 && x == MID && z == FRONT ? controller
                            : y == 0 || y == HEIGHT - 1 ? casing : middle ? core : window);
                }
            }
        }
        b.anchor(MID, 0, FRONT);

        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(LargeGravityFactoryCommands::register);   // /gvt factory build
        com.lumina.twinstar.api.PushBatchers.register(new PatternAssemblyBatcher());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((MissingMappingsEvent event) -> renamed(event));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(FactoryCircuits::sync);
        Assemblies.register(ID, FactoryRecipes.INSTANCE);
        Assemblies.recoverInto(BlackHoleCell::recover);
        Assemblies.energyAs(FeEnergy::key);
        FormedLooks.hide(ID, CORE_ROLE);
        Multiblocks.register(Definition.builder(ID, Shape.fixed(b.build()))
                // the unturned controller faces south, out of the front
                .facing(new int[]{0, 0, 1}, LargeGravityFactory::frontOf)
                .hatchKinds(AssemblyContent.PATTERN_KIND, AssemblyContent.STOCK_KIND)
                .build());
    }

    /** The two assemblies were blocks of this mod before they became the multiblock lib's. */
    private static void renamed(MissingMappingsEvent event) {
        renamed(event, ForgeRegistries.BLOCKS);
        renamed(event, ForgeRegistries.ITEMS);
        renamed(event, ForgeRegistries.BLOCK_ENTITY_TYPES);
    }

    private static <T> void renamed(MissingMappingsEvent event, IForgeRegistry<T> registry) {
        for (var missing : event.getMappings(registry.getRegistryKey(), AE2GravityTech.MODID)) {
            String now = switch (missing.getKey().getPath()) {
                case "gravity_pattern_assembly" -> AssemblyContent.PATTERN_KIND;
                case "gravity_stock_assembly" -> AssemblyContent.STOCK_KIND;
                default -> null;
            };
            if (now != null)
                missing.remap(registry.getValue(new ResourceLocation(now)));
        }
    }

    private static Role<BlockState> role(String name, Supplier<? extends Block> block) {
        Role<BlockState> role = Role.of(name, s -> s.is(block.get()) ? Match.of(BlockMatchers.id(s)) : null);
        RoleBlocks.prefer(role, block::get);
        return role;
    }

    private static int[] frontOf(BlockState state) {
        if (!state.hasProperty(LargeGravityFactoryBlock.FACING)) return null;
        Direction d = state.getValue(LargeGravityFactoryBlock.FACING);
        return new int[]{d.getStepX(), d.getStepY(), d.getStepZ()};
    }

    /** Where the black hole floats, from the corner of the controller's block: the middle of the machine, between the two cores. */
    public static Vec3 hole(BlockState controller) {
        Direction back = controller.getValue(LargeGravityFactoryBlock.FACING).getOpposite();
        return new Vec3(0.5 + back.getStepX() * MID, HEIGHT / 2.0, 0.5 + back.getStepZ() * MID);
    }

    /** Where casings, or assemblies, are in the machine of that controller. */
    static List<BlockPos> casings(BlockState state, BlockPos controller) {
        BlockPos middle = controller.relative(state.getValue(LargeGravityFactoryBlock.FACING).getOpposite(), MID);
        List<BlockPos> cells = new java.util.ArrayList<>();
        for (int y : new int[] {0, HEIGHT - 1})
            for (int z = -MID; z <= MID; z++)
                for (int x = -MID; x <= MID; x++)
                    if (!middle.offset(x, y, z).equals(controller))
                        cells.add(middle.offset(x, y, z));
        return cells;
    }

    /** The block of a cell given from the middle of the bottom layer, for a controller facing south; null at the controller. */
    static BlockState stateAt(int x, int y, int z) {
        if (x == 0 && y == 0 && z == 1) return null;
        if (x == 0 && y == 0 && z == -1) return AssemblyContent.PATTERN.get().defaultBlockState();    // the back, to be cabled
        if (y == 0 || y == HEIGHT - 1) return CASING.get().defaultBlockState();
        return (x == 0 && z == 0 ? HubUnits.BLACK_HOLE_CORE.get().getBlock() : WINDOW.get()).defaultBlockState();
    }

    public static boolean isFormed(net.minecraft.server.level.ServerLevel level, BlockPos controller) {
        var instance = Multiblocks.at(level, controller);
        return instance != null && instance.isFormed() && instance.definition().id().equals(ID);
    }
}
