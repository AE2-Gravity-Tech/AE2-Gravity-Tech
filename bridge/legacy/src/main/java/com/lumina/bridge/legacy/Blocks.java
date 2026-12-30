package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Command;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
//? if >=1.8 {
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
//?} else {
/*import cpw.mods.fml.common.registry.GameRegistry;
*///?}

/** The mod's blocks, made of their {@link BlockSpec}s. */
public final class Blocks implements Registrar {
    private static final Map<BlockSpec, SpecBlock> BY_SPEC = new HashMap<>();
    final List<SpecBlock> blocks = new ArrayList<>();
    private final Map<ItemSpec, Item> items = new LinkedHashMap<>();
    private final Map<String, CreativeTabs> tabs = new HashMap<>();
    final Map<String, Command> commands = new LinkedHashMap<>();

    static SpecBlock named(BlockSpec spec) {
        return BY_SPEC.get(spec);
    }

    @Override
    public void block(BlockSpec spec) {
        SpecBlock block = SpecBlock.of(spec);
        BY_SPEC.put(spec, block);
        block.setCreativeTab(tabs.computeIfAbsent(spec.tab(), tab -> new Tab(tab, block)));
        blocks.add(block);
        LegacyLooks.ROOM.add(ModId.ID + ":" + spec.id(), spec);
        //? if <1.8
        /*GameRegistry.registerBlock(block, spec.id());*/
    }

    @Override
    public void item(ItemSpec spec) {
        Item item = spec.tool() == null ? new Item() : new ToolItem(spec.tool());
        item.setMaxStackSize(spec.stack()).setCreativeTab(tabs.get(spec.tab()));       // a tab begins with a block
        items.put(spec, item);
        //? if >=1.8 {
        item.setTranslationKey(ModId.ID + "." + spec.id());
        //?} else {
        /*item.setUnlocalizedName(ModId.ID + "." + spec.id()).setTextureName(ModId.ID + ":" + spec.id());
        GameRegistry.registerItem(item, spec.id());
        *///?}
    }

    java.util.Collection<Item> items() {
        return items.values();
    }

    @Override
    public void screen(ScreenSpec spec) {
        LegacyScreens.add(spec);
    }

    @Override
    public void command(String words, Command run) {
        commands.put(words, run);
    }

    /** After the last block. */
    void done() {
        //? if >=1.8 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
        GameRegistry.registerTileEntity(MachineTile.class, new ResourceLocation(ModId.ID, "machine"));
        //?} else {
        /*GameRegistry.registerTileEntity(MachineTile.class, ModId.ID + ":machine");
        *///?}
    }

    //? if >=1.8 {
    @SubscribeEvent
    public void blocks(RegistryEvent.Register<net.minecraft.block.Block> event) {
        for (SpecBlock block : blocks)
            event.getRegistry().register(block.setRegistryName(ModId.ID, block.spec.id()));
    }

    @SubscribeEvent
    public void items(RegistryEvent.Register<Item> event) {
        for (SpecBlock block : blocks)
            event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        items.forEach((spec, item) -> event.getRegistry().register(item.setRegistryName(ModId.ID, spec.id())));
    }
    //?}

    /** A tab's picture is its first block. */
    private static final class Tab extends CreativeTabs {
        private final SpecBlock first;

        Tab(String name, SpecBlock first) {
            super(name);
            this.first = first;
        }

        //? if >=1.8 {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(first);
        }
        //?} else {
        /*@Override
        public Item getTabIconItem() {
            return Item.getItemFromBlock(first);
        }
        *///?}
    }
}
