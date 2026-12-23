package com.maixr.ae2_gvt.lgate;

import com.lumina.ae2_gvt.blocks.Blocks;
import com.lumina.ae2_gvt.items.Items;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** L-Gate frame, node and constrainer blocks plus the detector-upgrade item. */
public final class LGateBlocks {
    public static final DeferredBlock<Block> FRAME = Blocks.BLOCKS.registerBlock("l_gate_frame", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.0f, 12.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL));
    public static final DeferredBlock<Block> NODE = Blocks.BLOCKS.registerBlock("l_gate_node", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4.5f, 14.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 8));
    public static final DeferredBlock<Block> CONSTRAINER = Blocks.BLOCKS.registerBlock("l_gate_constrainer", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4.0f, 12.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 13));

    public static final DeferredItem<BlockItem> FRAME_ITEM = Items.ITEMS.registerSimpleBlockItem(FRAME);
    public static final DeferredItem<BlockItem> NODE_ITEM = Items.ITEMS.registerSimpleBlockItem(NODE);
    public static final DeferredItem<BlockItem> CONSTRAINER_ITEM = Items.ITEMS.registerSimpleBlockItem(CONSTRAINER);
    public static final DeferredItem<Item> DETECTOR_UPGRADE = Items.ITEMS.registerItem("l_gate_detector_upgrade",
            LGateDetectorUpgradeItem::new, new Item.Properties());

    private LGateBlocks() {
    }

    /** Calling this during mod construction makes sure the shared deferred registers see these entries. */
    public static void register(IEventBus modEventBus) {
    }

    public static void addToCreativeTab(CreativeModeTab.Output output) {
        output.accept(FRAME_ITEM);
        output.accept(NODE_ITEM);
        output.accept(CONSTRAINER_ITEM);
        output.accept(DETECTOR_UPGRADE);
    }
}
