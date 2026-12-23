package com.maixr.ae2_gvt.hole;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.items.Items;
import com.maixr.ae2_gvt.lgate.LGateBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the two Stellaris-inspired visual black-hole blocks, the blue Astral Rift and the green
 * L-Gate. They live under {@code com.maixr} like the ore additions, use the mod's shared block/item
 * registers and the existing {@code gravity_hole} block entity type, and deliberately have no
 * recipes, world generation, loot or gameplay logic: they are creative-only visual blocks.
 */
public final class StellarHoles {
    public static final DeferredBlock<StellarHoleBlock> ASTRAL_RIFT = Blocks.BLOCKS.registerBlock("astral_rift",
            p -> new StellarHoleBlock(HoleVariant.ASTRAL, p), properties(MapColor.COLOR_BLUE));
    public static final DeferredBlock<StellarHoleBlock> L_GATES = Blocks.BLOCKS.registerBlock("l_gates",
            p -> new StellarHoleBlock(HoleVariant.L_GATE, p), properties(MapColor.COLOR_GREEN));
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,
            AE2GravityTech.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LGateBlockEntity>> L_GATE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("l_gate", () -> BlockEntityType.Builder.of(LGateBlockEntity::new, L_GATES.get()).build(null));
    /** Invisible cells that make the two visual holes occupy their agreed 2x2x2 / 3x3x3 footprints. */
    public static final DeferredBlock<StellarHolePartBlock> PART = Blocks.BLOCKS.registerBlock("stellar_hole_part",
            StellarHolePartBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5f, 0.0f)
                    .noLootTable().noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)
                    .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.BLOCK).forceSolidOn());
    /** New colored holes are created by the matching core item with their auxiliary volume cells. */
    public static BlockState createCoreState(HoleVariant variant) {
        return (variant == HoleVariant.L_GATE ? L_GATES.get() : ASTRAL_RIFT.get()).defaultBlockState();
    }
    public static HoleVariant variantOf(StellarHoleBlock block) {
        return block.variant();
    }
    public static DeferredBlock<StellarHoleBlock> block(HoleVariant variant) {
        return variant == HoleVariant.L_GATE ? L_GATES : ASTRAL_RIFT;
    }
    public static final DeferredItem<BlockItem> ASTRAL_RIFT_ITEM = Items.ITEMS.registerItem("astral_rift",
            p -> new StellarHoleBlockItem(ASTRAL_RIFT.get(), HoleVariant.ASTRAL, p));
    public static final DeferredItem<BlockItem> L_GATES_ITEM = Items.ITEMS.registerItem("l_gates",
            p -> new StellarHoleBlockItem(L_GATES.get(), HoleVariant.L_GATE, p));

    private StellarHoles() {
    }

    /**
     * Forces this class to initialize during mod construction, before the registry events, so its
     * block and item entries are in the shared deferred registers in time.
     */
    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }

    /** Same block properties as the original black hole: unbreakable by hand, solid core, explosion-sensitive. */
    private static BlockBehaviour.Properties properties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.5f, 0.0f).noOcclusion()
                .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)
                .pushReaction(PushReaction.BLOCK).randomTicks().forceSolidOn();
    }
}
