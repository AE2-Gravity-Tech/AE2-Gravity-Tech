package com.maixr.ae2_gvt.ore;

import com.lumina.ae2_gvt.AE2GravityTech;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ore blocks and dust items of the Shattered Starfield. The ores replace sky stone there (see the
 * configured/placed features under data/ae2_gvt/worldgen) and drop crystals or dust with silk touch
 * and fortune support.
 */
public final class CrystalOres {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AE2GravityTech.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AE2GravityTech.MODID);

    public static final DeferredBlock<CrystalOreBlock> GRAVITY_ORE = ore("gravity_ore", 8);
    public static final DeferredBlock<CrystalOreBlock> ANTIGRAVITY_ORE = ore("antigravity_ore", 12);
    public static final DeferredBlock<CrystalOreBlock> PARADOX_ORE = ore("paradox_ore", 15);
    public static final DeferredBlock<CrystalOreBlock> STARDUST_ORE = ore("stardust_ore", 15);
    public static final DeferredBlock<CrystalOreBlock> ETHEREAL_ORE = ore("ethereal_ore", 15);

    public static final DeferredItem<BlockItem> GRAVITY_ORE_ITEM = ITEMS.registerSimpleBlockItem(GRAVITY_ORE);
    public static final DeferredItem<BlockItem> ANTIGRAVITY_ORE_ITEM = ITEMS.registerSimpleBlockItem(ANTIGRAVITY_ORE);
    public static final DeferredItem<BlockItem> PARADOX_ORE_ITEM = ITEMS.registerSimpleBlockItem(PARADOX_ORE);
    public static final DeferredItem<BlockItem> STARDUST_ORE_ITEM = ITEMS.registerSimpleBlockItem(STARDUST_ORE);
    public static final DeferredItem<BlockItem> ETHEREAL_ORE_ITEM = ITEMS.registerSimpleBlockItem(ETHEREAL_ORE);

    public static final DeferredItem<Item> STARDUST = ITEMS.registerSimpleItem("stardust");
    public static final DeferredItem<Item> ETHEREAL_DUST = ITEMS.registerSimpleItem("ethereal_dust");

    private CrystalOres() {
    }

    private static DeferredBlock<CrystalOreBlock> ore(String name, int lightLevel) {
        return BLOCKS.registerBlock(name, CrystalOreBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(5.0F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .lightLevel(state -> lightLevel));
    }

    /** Registers the ore blocks (and their block items) and the two dust items on the mod event bus. */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }

    /** Adds the five ore items and two dusts to the mod's creative tab. */
    public static void addToCreativeTab(CreativeModeTab.Output output) {
        output.accept(GRAVITY_ORE_ITEM);
        output.accept(ANTIGRAVITY_ORE_ITEM);
        output.accept(PARADOX_ORE_ITEM);
        output.accept(STARDUST_ORE_ITEM);
        output.accept(ETHEREAL_ORE_ITEM);
        output.accept(STARDUST);
        output.accept(ETHEREAL_DUST);
    }
}
