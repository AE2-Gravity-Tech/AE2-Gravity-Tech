package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;

//? if >=1.8 {
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import java.lang.reflect.Type;

import com.gtnewhorizon.gtnhlib.blockstate.core.BlockProperty;
import com.gtnewhorizon.gtnhlib.blockstate.core.BlockPropertyTrait;
import com.gtnewhorizon.gtnhlib.blockstate.registry.BlockPropertyRegistry;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelRegistry;
import com.lumina.bridge.Face;
import com.lumina.bridge.content.BlockSpec;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
*///?}

/** How the blocks look; only on a player's computer. */
public final class BlockPictures {
    private final Blocks blocks;

    private BlockPictures(Blocks blocks) {
        this.blocks = blocks;
    }

    //? if >=1.8 {
    static void start(Blocks blocks) {
        EffectRenderer.start();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Marks());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new VideoButton());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new BesideScreen());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new SceneRenderer());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new BlockPictures(blocks));
    }

    @SubscribeEvent
    public void models(ModelRegistryEvent event) {
        for (OwnController controller : blocks.controllers)
            net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(controller), 0, new ModelResourceLocation(controller.getRegistryName(), "inventory"));
        for (net.minecraft.block.Block block : blocks.blocks) {
            if (Ours.of(block).tab() != null)
                ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0, new ModelResourceLocation(block.getRegistryName(), "inventory"));
            if (block instanceof SpecBlock)
                continue;
            // stairs and slabs have one look for all their ways to stand: what they are drawn as is worked out
            net.minecraft.client.renderer.block.statemap.StateMapperBase one = new net.minecraft.client.renderer.block.statemap.StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(net.minecraft.block.state.IBlockState state) {
                    return new ModelResourceLocation(block.getRegistryName(), "normal");
                }
            };
            ModelLoader.setCustomStateMapper(block, one);
            if (block instanceof Ours.Slab slab)
                ModelLoader.setCustomStateMapper(slab.other, one);
        }
        for (Item item : blocks.items())
            if (item instanceof ToolItem tool && tool.isNeedle())
                item.addPropertyOverride(new net.minecraft.util.ResourceLocation(ModId.ID, "points"), (stack, world, by) -> tool.picture(stack, by) / 64f);
        for (Item item : blocks.items()) {
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
            if (item instanceof MarkItem mark) {        // as the game draws that block
                net.minecraft.item.ItemStack as = new net.minecraft.item.ItemStack(Item.REGISTRY.getObject(new ResourceLocation(mark.drawnAs)));
                item.setTileEntityItemStackRenderer(new net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer() {
                    @Override
                    public void renderByItem(net.minecraft.item.ItemStack stack, float partial) {
                        instance.renderByItem(as, partial);
                    }
                });
            }
        }
    }

    @SubscribeEvent
    public void pictures(TextureStitchEvent.Pre event) {
        for (String picture : LegacyLooks.ROOM.pictures())
            event.getMap().registerSprite(new ResourceLocation(ModId.ID, "block/" + picture));
    }

    /** AE2 colours its own the same way. */
    @SubscribeEvent
    public void colours(net.minecraftforge.client.event.ColorHandlerEvent.Item event) {
        event.getItemColors().registerItemColorHandler(new appeng.client.render.StaticItemColor(appeng.api.util.AEColor.TRANSPARENT), blocks.parts.toArray(new Item[0]));
    }

    @SubscribeEvent
    public void baked(ModelBakeEvent event) {
        for (ModelResourceLocation name : event.getModelRegistry().getKeys())
            if (name.getNamespace().equals(ModId.ID) && !name.getVariant().equals("inventory"))
                event.getModelRegistry().putObject(name, new DressedModel(event.getModelRegistry().getObject(name)));
    }
    //?} else {
    /*// 1.7.10 has no models: GTNHLib, which AE2 needs too, draws those of newer versions
    static void start(Blocks blocks) {
        EffectRenderer.start();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Marks());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new VideoButton());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new BesideScreen());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new SceneRenderer());
        ModelRegistry.registerModid(ModId.ID);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new BlockPictures(blocks));
        blocks.parts.forEach(appeng.api.AEApi.instance().partHelper()::setItemBusRenderer);
        for (Item item : blocks.items())
            if (item instanceof MarkItem mark)
                net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(item, new MarkPicture((Block) Block.blockRegistry.getObject(mark.drawnAs)));
        for (OwnController controller : blocks.controllers) {
            property(controller, new Named("state", "offline") {
                @Override
                public String getValue(IBlockAccess world, int x, int y, int z) {
                    return new String[]{"offline", "online", "conflicted"}[world.getBlockMetadata(x, y, z) % 3];
                }
            });
            property(controller, new Named("type", "block") {
                @Override
                public String getValue(IBlockAccess world, int x, int y, int z) {
                    return controller.look(world, x, y, z);
                }
            });
        }
        for (Block each : blocks.blocks) {
            if (!(each instanceof SpecBlock block))
                continue;
            if (block.points())
                property(block, new Named("facing", "up") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        return Face.values()[world.getBlockMetadata(x, y, z) % 6].getName();
                    }
                });
            if (block.spec.turn() == BlockSpec.Turn.FRONT)
                property(block, new Named("facing", "north") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        return SpecBlock.front(world.getBlockMetadata(x, y, z)).getName();
                    }
                });
            if (block.hasAxis())
                property(block, new Named("axis", "y") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        Face up = SpecBlock.axis(world.getBlockMetadata(x, y, z));
                        return up == Face.UP ? "y" : up == Face.NORTH ? "z" : "x";
                    }
                });
            if (block.spec.band())
                property(block, new Named("part", "single") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        int number = world.getBlockMetadata(x, y, z);
                        Face up = SpecBlock.axis(number);
                        return SpecBlock.part(isSame(world, x + up.dx, y + up.dy, z + up.dz, number), isSame(world, x - up.dx, y - up.dy, z - up.dz, number));
                    }

                    private boolean isSame(IBlockAccess world, int x, int y, int z, int number) {
                        return world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == number;
                    }
                });
            if (block.isTower())
                property(block, new Named("part", "0") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        return String.valueOf(block.part(world.getBlockMetadata(x, y, z)));
                    }
                });
            if (block.spec.nature().works())
                property(block, new Named("working", "false") {
                    @Override
                    public String getValue(IBlockAccess world, int x, int y, int z) {
                        return String.valueOf((world.getBlockMetadata(x, y, z) & SpecBlock.WORKS) != 0);
                    }
                });
            if (block.spec.formed())
                property(block, new Named("formed", "false"));      // only its picture is another one, never the world: see DressedModel
        }
    }

    // GTNHLib gives every block that has a model its own way to draw the item, each time all is read again; a
    // crystal's item is a picture, which the game draws itself. To be called when GTNHLib listens already
    static void flat(Blocks blocks) {
        ((net.minecraft.client.resources.IReloadableResourceManager) net.minecraft.client.Minecraft.getMinecraft().getResourceManager()).registerReloadListener(read -> {
            for (Block each : blocks.blocks)
                if (each instanceof SpecBlock block && block.isBud())
                    net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(Item.getItemFromBlock(block), null);
        });
    }

    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void pictures(net.minecraftforge.client.event.TextureStitchEvent.Pre event) {
        String[] shades = {"bright", "medium", "dark"};
        if (event.map.getTextureType() != 0)
            return;
        LegacyLooks.ONLY.forEach(look -> DressedModel.pictures(look, event.map));
        for (int i = 0; i < shades.length; i++)
            TerminalPart.SHADES[i] = event.map.registerIcon(ModId.ID + ":part/twin_star_pattern_terminal_" + shades[i]);
        MachinePart.PICTURES[0] = event.map.registerIcon(ModId.ID + ":part/machine_access_interface");
        MachinePart.PICTURES[1] = event.map.registerIcon(ModId.ID + ":part/machine_access_interface_back");
    }

    private static void property(Block block, Named property) {
        if (Item.getItemFromBlock(block) == null)       // one that nobody holds
            BlockPropertyRegistry.registerProperty(block, property);
        else
            BlockPropertyRegistry.registerBlockItemProperty(block, property);
    }

    // a value of a block's state, by the name the pictures' files use; an item shows the standard one
    private static class Named implements BlockProperty<String> {
        private final String name, standard;

        Named(String name, String standard) {
            this.name = name;
            this.standard = standard;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public Type getType() {
            return String.class;
        }

        @Override
        public boolean hasTrait(BlockPropertyTrait trait) {
            return trait == BlockPropertyTrait.SupportsWorld || trait == BlockPropertyTrait.SupportsStacks;
        }

        @Override
        public String stringify(String value) {
            return value;
        }

        @Override
        public String getValue(IBlockAccess world, int x, int y, int z) {
            return standard;
        }

        @Override
        public String getValue(ItemStack stack) {
            return standard;
        }
    }
    *///?}
}
