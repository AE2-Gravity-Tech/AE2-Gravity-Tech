package com.lumina.ae2_gvt.structure;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.blocks.StructureFrameBlock;
import com.lumina.ae2_gvt.factory.LargeGravityFactory;
import com.lumina.ae2_gvt.hub.HexagramHub;
import com.lumina.ae2_gvt.hub.HubStructureBlocks;
import com.lumina.ae2_gvt.recipes.FusionReactions;
import com.lumina.lmb.api.BlockMatchers;
import com.lumina.lmb.api.FormedLooks;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.assembly.Assemblies;
import com.lumina.lmb.assembly.AssemblyContent;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Matcher;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;
import com.lumina.lmb.core.Transform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The fusion generator: a tower of machine casings round a star (shape in {@link FusionTowerShape}), which took the place of
 * the 9x9x9 chamber on 2026-12-24. The id stays the chamber's, so saves carry on.
 * <ul>
 *   <li>frame: antigravity machine casing, its stairs and slabs; side walls and foot plate: gravity machine casing;
 *       base: paradox machine casing; lights: antigravity crystal glass, lit once the tower stands</li>
 *   <li>the four arms of the cross under the controller and the floor round it may be a structure port, an energy port, a
 *       pattern assembly or a stock assembly instead; at least one port or assembly, to reach the network through</li>
 *   <li>the controller stands on that cross in the middle of the base and may face any way; the star and its rings are drawn by the
 *       client</li>
 * </ul>
 */
public final class FusionStructure {
    public static final String ID = AE2GravityTech.MODID + ":fusion_chamber";
    /** The kind of an energy port among the tower's members. */
    public static final String ENERGY_PORT_KIND = AE2GravityTech.MODID + ":energy_port";
    private static final String LIGHT_ROLE = "light";
    /** The old chamber's size, for {@link #resetOldFrames}. */
    private static final int OLD_SIZE = 9;

    private FusionStructure() {
    }

    /** Registers the tower with the multiblock lib (during mod construction). */
    public static void register() {
        @SuppressWarnings("unchecked")
        Role<BlockState>[] roles = new Role[FusionTowerShape.ROLES];
        roles[FusionTowerShape.CTRL] = Role.of("controller", block(Blocks.FUSION_CONTROLLER));
        roles[FusionTowerShape.FRAME] = whole("frame", Blocks.ANTIGRAVITY_MACHINE_CASING);
        roles[FusionTowerShape.SIDE] = whole("side", Blocks.GRAVITY_MACHINE_CASING);
        roles[FusionTowerShape.BASE] = whole("base", LargeGravityFactory.CASING);
        roles[FusionTowerShape.LIGHT] = whole(LIGHT_ROLE, Blocks.ANTIGRAVITY_WINDOW);
        roles[FusionTowerShape.PART] = Role.of("part", block(Blocks.ANTIGRAVITY_MACHINE_CASING, () -> HubStructureBlocks.PORT_BLOCK.get(), Blocks.ENERGY_PORT,
                AssemblyContent.PATTERN, AssemblyContent.STOCK));
        RoleBlocks.prefer(roles[FusionTowerShape.PART], Blocks.ANTIGRAVITY_MACHINE_CASING);
        for (int i = FusionTowerShape.SLAB_BOTTOM; i < roles.length; i++)
            roles[i] = shaped(i);

        int r = FusionTowerShape.R;
        RoleField.Builder<BlockState> b = RoleField.builder(FusionTowerShape.W, FusionTowerShape.H, FusionTowerShape.W);
        for (int y = 0; y < FusionTowerShape.H; y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) {
                    int role = FusionTowerShape.role(x, y, z);
                    if (role != 0) b.set(x + r, y, z + r, roles[role]);
                }
        b.anchor(r, FusionTowerShape.CTRL_Y, r);
        Assemblies.register(ID, FusionReactions.INSTANCE);
        FormedLooks.set(ID, LIGHT_ROLE, s -> HubStructureBlocks.ANTIGRAVITY_WINDOW_LIT.get().defaultBlockState());
        FormedLooks.hatch(Blocks.ENERGY_PORT, ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "block/energy_port_overlay"));
        Multiblocks.register(Definition.builder(ID, Shape.fixed(b.build()))
                // the same from every side, and stairs are not turned with a structure
                .transforms(List.of(Transform.IDENTITY))
                .hatchKinds(HexagramHub.PORT_KIND, ENERGY_PORT_KIND, AssemblyContent.PATTERN_KIND, AssemblyContent.STOCK_KIND)
                // an assembly does the work of a port
                .limit(List.of(HexagramHub.PORT_KIND, AssemblyContent.PATTERN_KIND, AssemblyContent.STOCK_KIND), 1, Integer.MAX_VALUE)
                .build());
    }

    private static Role<BlockState> whole(String name, Supplier<? extends Block> block) {
        Role<BlockState> role = Role.of(name, block(block));
        RoleBlocks.prefer(role, block);
        return role;
    }

    /** Slabs and stairs count only the right way up and round; how stairs meet at a corner is theirs to decide. */
    private static Role<BlockState> shaped(int id) {
        Role<BlockState> role = Role.of("frame#" + id, s -> {
            BlockState wanted = stateOf(id);
            boolean right = s.is(wanted.getBlock()) && (wanted.getBlock() instanceof SlabBlock
                    ? s.getValue(SlabBlock.TYPE) == wanted.getValue(SlabBlock.TYPE)
                    : s.getValue(StairBlock.HALF) == wanted.getValue(StairBlock.HALF) && s.getValue(StairBlock.FACING) == wanted.getValue(StairBlock.FACING));
            return right ? Match.of(BlockMatchers.id(s)) : null;
        });
        RoleBlocks.place(role, () -> stateOf(id));
        return role;
    }

    /** The block of a role of {@link FusionTowerShape}. */
    static BlockState stateOf(int role) {
        return switch (role) {
            case FusionTowerShape.FRAME, FusionTowerShape.PART -> Blocks.ANTIGRAVITY_MACHINE_CASING.get().defaultBlockState();
            case FusionTowerShape.SIDE -> Blocks.GRAVITY_MACHINE_CASING.get().defaultBlockState();
            case FusionTowerShape.BASE -> LargeGravityFactory.CASING.get().defaultBlockState();
            case FusionTowerShape.LIGHT -> Blocks.ANTIGRAVITY_WINDOW.get().defaultBlockState();
            case FusionTowerShape.CTRL -> Blocks.FUSION_CONTROLLER.get().defaultBlockState();
            case FusionTowerShape.SLAB_BOTTOM -> Blocks.ANTIGRAVITY_MACHINE_CASING_SLAB.get().defaultBlockState();
            case FusionTowerShape.SLAB_TOP -> Blocks.ANTIGRAVITY_MACHINE_CASING_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
            default -> Blocks.ANTIGRAVITY_MACHINE_CASING_STAIRS.get().defaultBlockState()
                    .setValue(StairBlock.HALF, role - FusionTowerShape.STAIRS >= 4 ? Half.TOP : Half.BOTTOM)
                    .setValue(StairBlock.FACING, switch (role - FusionTowerShape.STAIRS & 3) {
                        case 0 -> Direction.WEST;
                        case 1 -> Direction.EAST;
                        case 2 -> Direction.NORTH;
                        default -> Direction.SOUTH;
                    });
        };
    }

    @SafeVarargs
    private static Matcher<BlockState> block(Supplier<? extends Block>... blocks) {
        return s -> Arrays.stream(blocks).anyMatch(b -> s.is(b.get())) ? Match.of(BlockMatchers.id(s)) : null;
    }

    /** The 9x9x9 chamber set its frames' formed look in the world: takes it off a chamber that was formed before the tower replaced it. */
    public static void resetOldFrames(Level level, BlockPos min) {
        for (BlockPos p : BlockPos.betweenClosed(min, min.offset(OLD_SIZE - 1, OLD_SIZE - 1, OLD_SIZE - 1))) {
            BlockState state = level.getBlockState(p);
            if (StructureFrameBlock.isFormedFrame(state))
                level.setBlock(p, state.setValue(StructureFrameBlock.FORMED, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
