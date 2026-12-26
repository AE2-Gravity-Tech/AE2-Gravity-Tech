package com.lumina.ae2_gvt.collider;

import java.util.function.Supplier;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.factory.LargeGravityFactory;
import com.lumina.ae2_gvt.hub.HubUnits;
import com.lumina.lmb.api.MultiblockParts;
import com.lumina.lmb.api.BlockMatchers;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.assembly.Assemblies;
import com.lumina.lmb.assembly.AssemblyContent;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 引力子對撞機: makes gravitons and anti-gravitons out of crystal dust, singularities and energy. A ring 15 across and 3 high:
 * <ul>
 *   <li>bottom: gravity machine casing; top: antigravity machine casing; any of these may be a pattern or stock assembly
 *       instead, which is how the machine gets its work (as in the large gravity factory)</li>
 *   <li>between: a tube of paradox machine casing and glass, two black and two white hole cores in it, and the controller in
 *       the middle of its front, facing out</li>
 * </ul>
 */
public final class GravitonCollider {
    public static final String ID = AE2GravityTech.MODID + ":graviton_collider";
    /** The machine's name, a translation key. */
    public static final String NAME = "multiblock.ae2_gvt.graviton_collider";
    /** Across, and where the controller is: the middle of the last row of the layer between. */
    static final int WIDTH = 15, MID = WIDTH / 2, FRONT = WIDTH - 1, CONTROLLER_Y = 1;

    private static final String[] RING = {
            "...............",
            "......CCC......",
            "....CC...CC....",
            "...C.......C...",
            "..C.........C..",
            "..C.........C..",
            ".C...........C.",
            ".C...........C.",
            ".C...........C.",
            "..C.........C..",
            "..C.........C..",
            "...C.......C...",
            "....CC...CC....",
            "......CCC......",
            "...............",
    };
    /** P casing, G glass, B and W the cores, X the controller. */
    private static final String[] TUBE = {
            "......PGP......",
            "....GG...GG....",
            "...P..PGP..P...",
            "..PWPG...GPBP..",
            ".G.P.......P.G.",
            ".G.G.......G.G.",
            "P.P.........P.P",
            "G.G.........G.G",
            "P.P.........P.P",
            ".G.G.......G.G.",
            ".G.P.......P.G.",
            "..PBPG...GPWP..",
            "...P..PGP..P...",
            "....GG...GG....",
            "......PXP......",
    };
    static final int HEIGHT = 3;

    public static final DeferredBlock<GravitonColliderBlock> CONTROLLER = AE2GravityTech.BLOCKS.registerBlock("graviton_collider",
            GravitonColliderBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.2f, 11f)
                    .sound(SoundType.METAL).noOcclusion());   // the screen is set back, so it is no full cube
    public static final DeferredItem<BlockItem> ITEM = MultiblockParts.controller(
            AE2GravityTech.ITEMS.registerSimpleBlockItem("graviton_collider", CONTROLLER));

    private GravitonCollider() {
    }

    /** Called from mod construction: registers the block (static fields), the definition and the command. */
    public static void register() {
        Role<BlockState> controller = role("controller", CONTROLLER);
        Role<BlockState> bottom = role("bottom", Blocks.GRAVITY_MACHINE_CASING), top = role("top", Blocks.ANTIGRAVITY_MACHINE_CASING);
        Role<BlockState> bottomPart = part("bottom_part", Blocks.GRAVITY_MACHINE_CASING), topPart = part("top_part", Blocks.ANTIGRAVITY_MACHINE_CASING);
        Role<BlockState> casingPart = part("casing_part", LargeGravityFactory.CASING);
        Role<BlockState> casing = role("casing", LargeGravityFactory.CASING), glass = role("glass", LargeGravityFactory.WINDOW);
        Role<BlockState> black = role("black_core", () -> HubUnits.BLACK_HOLE_CORE.get().getBlock());
        Role<BlockState> white = role("white_core", () -> HubUnits.WHITE_HOLE_CORE.get().getBlock());
        RoleField.Builder<BlockState> b = RoleField.builder(WIDTH, HEIGHT, WIDTH);
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    Role<BlockState> role = switch (cell(x, y, z)) {
                        case 'C' -> y == 0 ? near(x, z) ? bottomPart : bottom : near(x, z) ? topPart : top;
                        case 'P' -> near(x, z) ? casingPart : casing;
                        case 'G' -> glass;
                        case 'B' -> black;
                        case 'W' -> white;
                        case 'X' -> controller;
                        default -> null;
                    };
                    if (role != null) b.set(x, y, z, role);
                }
            }
        }
        b.anchor(MID, CONTROLLER_Y, FRONT);

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GravitonColliderCommands::register);   // /gvt collider build
        Assemblies.register(ID, ColliderRecipes.INSTANCE);
        Multiblocks.register(Definition.builder(ID, Shape.fixed(b.build()))
                // the unturned controller faces south, out of the front
                .facing(new int[]{0, 0, 1}, GravitonCollider::frontOf)
                .hatchKinds(AssemblyContent.PATTERN_KIND, AssemblyContent.STOCK_KIND)
                .build());
    }

    /** What belongs in a cell, as in {@link #TUBE}; C is the ring's casing, '.' nothing. */
    static char cell(int x, int y, int z) {
        return (y == CONTROLLER_Y ? TUBE : RING)[z].charAt(x);
    }

    /** Whether an assembly may stand in for a casing there: beside the controller and above and below it. */
    private static boolean near(int x, int z) {
        return Math.abs(x - MID) <= 3 && z >= FRONT - 2;
    }

    /** The block of a cell, for a controller facing south; null for none and for the controller. */
    static BlockState stateAt(int x, int y, int z) {
        Block block = switch (cell(x, y, z)) {
            case 'C' -> y == 0 ? Blocks.GRAVITY_MACHINE_CASING.get() : Blocks.ANTIGRAVITY_MACHINE_CASING.get();
            case 'P' -> LargeGravityFactory.CASING.get();
            case 'G' -> LargeGravityFactory.WINDOW.get();
            case 'B' -> HubUnits.BLACK_HOLE_CORE.get().getBlock();
            case 'W' -> HubUnits.WHITE_HOLE_CORE.get().getBlock();
            default -> null;
        };
        return block == null ? null : block.defaultBlockState();
    }

    private static Role<BlockState> role(String name, Supplier<? extends Block> block) {
        Role<BlockState> role = Role.of(name, s -> s.is(block.get()) ? Match.of(BlockMatchers.id(s)) : null);
        RoleBlocks.prefer(role, block);
        return role;
    }

    /** That casing, or an assembly. */
    private static Role<BlockState> part(String name, Supplier<? extends Block> casing) {
        Role<BlockState> role = Role.of(name, s -> s.is(casing.get()) || s.is(AssemblyContent.PATTERN.get()) || s.is(AssemblyContent.STOCK.get())
                ? Match.of(BlockMatchers.id(s)) : null);
        RoleBlocks.prefer(role, casing);
        return role;
    }

    private static int[] frontOf(BlockState state) {
        if (!state.hasProperty(GravitonColliderBlock.FACING)) return null;
        Direction d = state.getValue(GravitonColliderBlock.FACING);
        return new int[]{d.getStepX(), d.getStepY(), d.getStepZ()};
    }
}
