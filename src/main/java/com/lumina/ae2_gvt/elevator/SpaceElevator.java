package com.lumina.ae2_gvt.elevator;

import java.util.function.Supplier;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.hub.HubStructureBlocks;
import com.lumina.lmb.assembly.Assemblies;
import com.lumina.lmb.assembly.AssemblyContent;
import com.lumina.lmb.api.MultiblockParts;
import com.lumina.lmb.api.BlockMatchers;
import com.lumina.lmb.api.FormedLooks;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Pos;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;
import com.lumina.lmb.core.StructureListener;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The space elevator (太空電梯) for the lumina-multiblock lib: shape in {@link SpaceElevatorShape}, 160 tall and 81 across, about
 * 27,600 blocks, all of them our own building blocks.
 * <ul>
 *   <li>shell, legs, ramps: antigravity machine casing; the ramps' half steps: its slab</li>
 *   <li>dark (floors, core): gravity machine casing</li>
 *   <li>frame (openwork of the legs, railings): antigravity frame</li>
 *   <li>light (windows, stripes): antigravity crystal glass, lit once the elevator stands</li>
 * </ul>
 * It mines ({@link MiningRecipes}): any casing of the lowest rows of the outer wall may be a pattern or stock assembly instead,
 * which is how it gets its work.
 * The controller sits on the core's face at the top of a ramp and faces out of it; the rest is the same
 * all round, so it may face any of the four sides (the lib turns the structure to match).
 */
public final class SpaceElevator {
    public static final String ID = AE2GravityTech.MODID + ":space_elevator";

    public static final DeferredBlock<SpaceElevatorBlock> BLOCK = AE2GravityTech.BLOCKS.registerBlock("space_elevator",
            SpaceElevatorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.2f, 11f)
                    .sound(SoundType.METAL).lightLevel(s -> s.getValue(SpaceElevatorBlock.FORMED) ? 12 : 0).noOcclusion());
    public static final DeferredItem<BlockItem> ITEM = MultiblockParts.controller(
            AE2GravityTech.ITEMS.registerSimpleBlockItem("space_elevator", BLOCK));

    private static final String LIGHT_ROLE = SpaceElevatorShape.ROLE_NAMES[SpaceElevatorShape.LIGHT];

    private SpaceElevator() {
    }

    /** Called from mod construction: registers the controller block (static fields) and the definition. */
    public static void register() {
        @SuppressWarnings("unchecked")
        Role<BlockState>[] roles = new Role[SpaceElevatorShape.ROLE_NAMES.length];
        for (int i = 1; i < roles.length; i++) {
            Supplier<? extends Block> block = blockOf(i);
            boolean slab = i == SpaceElevatorShape.SLAB;
            roles[i] = Role.of(SpaceElevatorShape.ROLE_NAMES[i],
                    s -> s.is(block.get()) && (!slab || s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM) ? Match.of(BlockMatchers.id(s)) : null);
            if (i != SpaceElevatorShape.CTRL) RoleBlocks.prefer(roles[i], block);
        }
        Supplier<? extends Block> shell = blockOf(SpaceElevatorShape.SHELL);
        Role<BlockState> port = Role.of("port", s -> s.is(shell.get()) || s.is(AssemblyContent.PATTERN.get()) || s.is(AssemblyContent.STOCK.get())
                ? Match.of(BlockMatchers.id(s)) : null);
        RoleBlocks.prefer(port, shell);
        int r = SpaceElevatorShape.R;
        RoleField.Builder<BlockState> b = RoleField.builder(SpaceElevatorShape.W, SpaceElevatorShape.H, SpaceElevatorShape.W);
        for (int y = 0; y < SpaceElevatorShape.H; y++) {
            for (int z = -r; z <= r; z++) {
                for (int x = -r; x <= r; x++) {
                    int id = SpaceElevatorShape.role(x, y, z);
                    if (id != 0) b.set(x + r, y, z + r, SpaceElevatorShape.takesAssembly(x, y, z) ? port : roles[id]);
                }
            }
        }
        b.anchor(SpaceElevatorShape.CTRL_X + r, SpaceElevatorShape.CTRL_Y, SpaceElevatorShape.CTRL_Z + r);

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SpaceElevatorCommands::register);   // /gvt elevator build
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MiningRecipes::sync);
        Assemblies.register(ID, MiningRecipes.INSTANCE);
        FormedLooks.set(ID, "controller", s -> s.hasProperty(SpaceElevatorBlock.FORMED) ? s.setValue(SpaceElevatorBlock.FORMED, true) : s);
        FormedLooks.set(ID, LIGHT_ROLE, s -> HubStructureBlocks.ANTIGRAVITY_WINDOW_LIT.get().defaultBlockState());
        Multiblocks.register(Definition.builder(ID, Shape.fixed(b.build()))
                // the unturned controller faces south, out of the core's south face
                .facing(new int[]{0, 0, 1}, SpaceElevator::frontOf)
                .hatchKinds(AssemblyContent.PATTERN_KIND, AssemblyContent.STOCK_KIND)
                .listener(new StructureListener<>() {
                    @Override
                    public void formed(Instance<BlockState> s) {
                        log("formed", s);
                    }

                    @Override
                    public void damaged(Instance<BlockState> s) {
                        log("damaged", s);
                    }

                    @Override
                    public void recovered(Instance<BlockState> s) {
                        log("recovered", s);
                    }

                    @Override
                    public void removed(Instance<BlockState> s) {
                        log("removed", s);
                    }
                })
                .build());
    }

    private static void log(String what, Instance<BlockState> s) {
        AE2GravityTech.LOGGER.info("space elevator {} at {}", what, Pos.str(s.anchor()));
    }

    private static int[] frontOf(BlockState state) {
        if (!state.hasProperty(SpaceElevatorBlock.FACING)) return null;
        Direction d = state.getValue(SpaceElevatorBlock.FACING);
        return new int[]{d.getStepX(), d.getStepY(), d.getStepZ()};
    }

    /** The block of a role of {@link SpaceElevatorShape}; also what /gvt elevator build places. */
    static Supplier<? extends Block> blockOf(int role) {
        return switch (role) {
            case SpaceElevatorShape.SHELL -> Blocks.ANTIGRAVITY_MACHINE_CASING;
            case SpaceElevatorShape.DARK -> Blocks.GRAVITY_MACHINE_CASING;
            case SpaceElevatorShape.FRAME -> Blocks.ANTIGRAVITY_FRAME;
            case SpaceElevatorShape.LIGHT -> Blocks.ANTIGRAVITY_WINDOW;
            case SpaceElevatorShape.SLAB -> Blocks.ANTIGRAVITY_MACHINE_CASING_SLAB;
            case SpaceElevatorShape.CTRL -> BLOCK;
            default -> throw new IllegalArgumentException("role " + role);
        };
    }
}
