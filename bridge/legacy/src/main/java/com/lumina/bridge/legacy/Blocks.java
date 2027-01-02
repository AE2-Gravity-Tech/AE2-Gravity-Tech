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
import com.lumina.bridge.content.PartSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.TabSpec;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.block.Block;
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
    private static final Map<BlockSpec, Block> BY_SPEC = new HashMap<>();
    final List<Block> blocks = new ArrayList<>();
    private final Map<String, Item> items = new LinkedHashMap<>();
    /** Parts of AE2's cables, and wireless terminals of AE2. */
    final List<PartItem> parts = new ArrayList<>();
    final List<TerminalItem> carried = new ArrayList<>();
    private final List<Tab> tabs = new ArrayList<>();
    final Map<String, Command> commands = new LinkedHashMap<>();
    final Map<String, com.lumina.bridge.content.Typed> typed = new LinkedHashMap<>();

    @Override
    public void typed(String words, com.lumina.bridge.content.Typed run) {
        typed.put(words, run);
    }

    static java.util.Collection<Block> all() {
        return BY_SPEC.values();
    }

    static Block named(BlockSpec spec) {
        return BY_SPEC.get(spec);
    }

    @Override
    public void tab(TabSpec spec) {
        tabs.add(new Tab(spec));
    }

    /** The first that lists it, else the one it says it belongs in. */
    private @org.jetbrains.annotations.Nullable CreativeTabs tab(String id, @org.jetbrains.annotations.Nullable String own) {
        Tab out = null;
        for (Tab tab : tabs)
            if (own != null && tab.spec.items().contains(id))
                return tab;
            else if (tab.spec.id().equals(own))
                out = tab;
        return out;
    }

    @Override
    public void block(BlockSpec spec) {
        Block block = Ours.make(spec);
        BY_SPEC.put(spec, block);
        if (spec.tab() != null)
            block.setCreativeTab(tab(spec.id(), spec.tab()));
        blocks.add(block);
        LegacyLooks.ROOM.add(ModId.ID + ":" + spec.id(), spec);
        //? if <1.8 {
        /*if (block instanceof Ours.Slab slab) {
            GameRegistry.registerBlock(slab, SlabItem.class, spec.id());
            GameRegistry.registerBlock(slab.other, SlabItem.class, spec.id() + "_double");
        } else if (spec.tab() == null)
            GameRegistry.registerBlock(block, null, spec.id());
        else
            GameRegistry.registerBlock(block, block instanceof SpecBlock ours && ours.isBud() ? FlatItem.class : ItemBlock.class, spec.id());
        *///?}
    }

    @Override
    public void look(BlockSpec spec) {
        LegacyLooks.ROOM.add(ModId.ID + ":" + spec.id(), spec);
        LegacyLooks.ONLY.add(spec);
    }

    @Override
    public void item(ItemSpec spec) {
        Item item = spec.cell() != null ? new CellItem(spec.cell()) : spec.drawnAs() != null ? new MarkItem(spec.drawnAs()) : spec.tool() == null ? new Item() : spec.tool().isLinked() ? new ToolItem.Linked(spec.tool()) : new ToolItem(spec.tool());
        item.setMaxStackSize(spec.stack());
        add(spec.id(), spec.tab(), item);
        if (spec.drawnAs() != null || spec.tab() == null)
            item.setCreativeTab(null);
    }

    private void add(String id, String tab, Item item) {
        item.setCreativeTab(tab(id, tab));
        items.put(id, item);
        //? if >=1.8 {
        item.setTranslationKey(ModId.ID + "." + id);
        //?} else {
        /*item.setUnlocalizedName(ModId.ID + "." + id).setTextureName(ModId.ID + ":" + id);
        GameRegistry.registerItem(item, id);
        *///?}
    }

    @Override
    public void terminal(TerminalSpec spec) {
        if (spec.wireless()) {
            TerminalItem item = new TerminalItem(spec);
            carried.add(item);
            add(spec.id(), spec.tab(), item);
            return;
        }
        //? if >=1.8 {
        PartItem item = new PartItem(stack -> new TerminalPart(stack, spec));
        //?} else {
        /*PartItem item = new PartItem(stack -> new TerminalPart(stack, spec), TerminalPart.SHADES);
        *///?}
        parts.add(item);
        add(spec.id(), spec.tab(), item);
        //? if >=1.8
        TerminalPart.models(spec);
    }

    @Override
    public void part(PartSpec spec) {
        //? if >=1.8 {
        PartItem item = new PartItem(stack -> new MachinePart(stack, spec));
        MachinePart.models(spec);
        //?} else {
        /*PartItem item = new PartItem(stack -> new MachinePart(stack, spec), MachinePart.PICTURES);
        *///?}
        parts.add(item);
        add(spec.id(), spec.tab(), item);
    }

    final List<OwnController> controllers = new ArrayList<>();

    @Override
    public void controller(com.lumina.bridge.content.ControllerSpec spec) {
        OwnController block = new OwnController(spec);
        controllers.add(block);
        block.setCreativeTab(tab(spec.id(), spec.tab()));
        //? if >=1.8 {
        block.setTranslationKey(ModId.ID + "." + spec.id());
        //?} else {
        /*block.setBlockName(ModId.ID + "." + spec.id());
        GameRegistry.registerBlock(block, spec.id());
        *///?}
    }

    @Override
    public void armor(com.lumina.bridge.content.ArmorSpec spec) {
        add(spec.id(), spec.tab(), new WornItem(spec));
    }

    @Override
    public void key(com.lumina.bridge.content.KeySpec spec) {
        Wearers.KEYS.put(spec.id(), spec);
    }

    java.util.Collection<Item> items() {
        return items.values();
    }

    @Override
    public void screen(ScreenSpec spec) {
        LegacyScreens.add(spec);
    }

    @Override
    public void explosions(com.lumina.bridge.content.ExplosionWatch watch) {
        LegacyLife.watch(watch);
    }

    /** How many of what is matter elsewhere a byte of a cell holds, by its name. */
    static final Map<String, Integer> PER_BYTE = new HashMap<>();

    /** There is nothing in a network here but items and fluids. */
    @Override
    public void matter(com.lumina.bridge.content.MatterSpec spec) {
        add(spec.id(), null, new Item());
        PER_BYTE.put(ModId.ID + ":" + spec.id(), spec.perByte());
    }

    @Override
    public void scene(com.lumina.bridge.effect.SceneSpec spec) {
        LegacyLooks.SCENES.add(spec);
    }

    @Override
    public void natural(com.lumina.bridge.content.NaturalSpec spec) {
        LegacyLand.add(spec);
    }

    @Override
    public void world(com.lumina.bridge.content.OwnWorldSpec spec) {
        LegacyLand.add(spec);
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
    public void blocks(RegistryEvent.Register<Block> event) {
        for (OwnController block : controllers)
            event.getRegistry().register(block.setRegistryName(ModId.ID, block.spec.id()));
        for (Block block : blocks) {
            event.getRegistry().register(block.setRegistryName(ModId.ID, Ours.of(block).id()));
            if (block instanceof Ours.Slab slab)
                event.getRegistry().register(slab.other.setRegistryName(ModId.ID, slab.spec().id() + "_double"));
        }
    }

    @SubscribeEvent
    public void items(RegistryEvent.Register<Item> event) {
        for (OwnController block : controllers)
            event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        for (Block block : blocks)
            if (Ours.of(block).tab() != null)
                event.getRegistry().register((block instanceof Ours.Slab slab ? new net.minecraft.item.ItemSlab(slab, slab, slab.other) : new ItemBlock(block))
                    .setRegistryName(block.getRegistryName()));
        items.forEach((id, item) -> event.getRegistry().register(item.setRegistryName(ModId.ID, id)));
    }
    //?}

    //? if <1.8 {
    /*// made by the game, from the block alone
    public static final class SlabItem extends net.minecraft.item.ItemSlab {
        public SlabItem(Block block) {
            super(block, ((Ours.Slab) block).whole ? ((Ours.Slab) block).other : (Ours.Slab) block, ((Ours.Slab) block).whole ? (Ours.Slab) block : ((Ours.Slab) block).other,
                    ((Ours.Slab) block).whole);
        }
    }
    *///?}

    //? if >=1.8 {
    @SubscribeEvent
    public void recipes(RegistryEvent.Register<net.minecraft.item.crafting.IRecipe> event) {
        Recipes.crafting((name, recipe) -> event.getRegistry().register(recipe.setRegistryName(new ResourceLocation(ModId.ID, name))));
    }
    //?}

    private static @org.jetbrains.annotations.Nullable Item named(String id) {
        //? if >=1.8 {
        return Item.REGISTRY.getObject(new ResourceLocation(ModId.ID, id));
        //?} else {
        /*return GameRegistry.findItem(ModId.ID, id);
        *///?}
    }

    private static final class Tab extends CreativeTabs {
        private final TabSpec spec;

        Tab(TabSpec spec) {
            super(spec.id());
            this.spec = spec;
        }

        /** Those it lists, then those that only say they belong here. */
        private void fill(List<ItemStack> to, List<ItemStack> own) {
            java.util.Set<Item> listed = new java.util.HashSet<>();
            for (String id : spec.items()) {
                Item item = named(id);
                if (item != null && listed.add(item))
                    to.add(new ItemStack(item));
            }
            for (ItemStack each : own)
                if (!listed.contains(each.getItem()))
                    to.add(each);
        }

        //? if >=1.8 {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(named(spec.icon()));
        }

        @Override
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        public void displayAllRelevantItems(net.minecraft.util.NonNullList<ItemStack> to) {
            net.minecraft.util.NonNullList<ItemStack> own = net.minecraft.util.NonNullList.create();
            super.displayAllRelevantItems(own);
            fill(to, own);
        }
        //?} else {
        /*@Override
        public Item getTabIconItem() {
            return named(spec.icon());
        }

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        @SuppressWarnings({"unchecked", "rawtypes"})
        public void displayAllReleventItems(List to) {
            List<ItemStack> own = new ArrayList<>();
            super.displayAllReleventItems(own);
            fill(to, own);
        }
        *///?}
    }
}
