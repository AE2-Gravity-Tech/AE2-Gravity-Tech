package com.lumina.bridge.modern.client;

import com.lumina.bridge.modern.ScreenSide;
import com.lumina.bridge.modern.Terminals;
//? if >=26.4 {
/*import com.lumina.bridge.ModId;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?} elif >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
//?} else {
/*import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
*///?}

/** What only a player's computer has. */
public final class ClientEntry {
    private ClientEntry() {
    }

    /** Here, since a server cannot even look at a class that names it. */
    public static net.minecraft.world.entity.player.Player player() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }

    //? if >=1.21 {
    /** Those the server this player is on has sent. */
    public static net.minecraft.core.RegistryAccess registries() {
        return net.minecraft.client.Minecraft.getInstance().level.registryAccess();
    }
    //?}

    public static boolean isCtrlDown() {
        //? if >=26.1 {
        /*return net.minecraft.client.Minecraft.getInstance().hasControlDown();
        *///?} else {
        return net.minecraft.client.gui.screens.Screen.hasControlDown();
        //?}
    }

    public static void told(com.lumina.bridge.Pos at, com.lumina.bridge.data.Data what) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null)
            com.lumina.bridge.modern.ModernLooks.SCENES.forEach(spec -> spec.scene().told(at, what, level.getGameTime()));
    }

    /** Draws the chunks between two corners anew. */
    public static void redraw(int[] c) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null)
            return;
        //? if >=26.4 {
        /*mc.levelExtractor.setBlocksDirty(c[0], c[1], c[2], c[3], c[4], c[5]);
        *///?} else {
        mc.levelRenderer.setBlocksDirty(c[0], c[1], c[2], c[3], c[4], c[5]);
        //?}
    }

    private static final String POINTS = "points";

    /** Those that point somewhere have a picture for each way. */
    private static void needles() {
        //? if <26.1 {
        for (com.lumina.bridge.modern.ToolItem item : com.lumina.bridge.modern.ToolItem.needles())
            net.minecraft.client.renderer.item.ItemProperties.register(item,
                    //? if >=1.21 {
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.lumina.bridge.ModId.ID, POINTS),
                    //?} else {
                    /*new net.minecraft.resources.ResourceLocation(com.lumina.bridge.ModId.ID, POINTS),
                    *///?}
                    (stack, level, by, seed) -> item.picture(stack, by) / 64f);
        //?}
    }

    /** What they look like in a drive. */
    private static void cells() {
        for (com.lumina.bridge.modern.CellItem cell : com.lumina.bridge.modern.CellItem.all())
            //? if >=26.1 {
            /*appeng.api.client.StorageCellModels.registerModel(cell, appeng.core.AppEng.makeId("block/drive_" + cell.look() + "_item_cell"));
            *///?} else {
            appeng.api.client.StorageCellModels.registerModel(cell, appeng.core.AppEng.makeId("block/drive/cells/" + cell.look() + "_item_cell"));
            //?}
    }

    //? if <26.1 {
    private static final appeng.client.render.StaticItemColor UNCOLOURED = new appeng.client.render.StaticItemColor(appeng.api.util.AEColor.TRANSPARENT);

    /** As AE2 colours its own; opaque, which newer versions ask for. */
    private static int cellColour(net.minecraft.world.item.ItemStack stack, int layer) {
        var cell = layer != 1 ? null : appeng.api.storage.StorageCells.getCellInventory(stack, null);
        return cell == null ? -1 : 0xFF000000 | cell.getStatus().getStateColor();
    }

    private static int partColour(net.minecraft.world.item.ItemStack stack, int layer) {
        return 0xFF000000 | UNCOLOURED.getColor(stack, layer);
    }
    //?}

    //? if >=26.1 {
    /*private record Points() implements net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty {
        static final com.mojang.serialization.MapCodec<Points> CODEC = com.mojang.serialization.MapCodec.unit(new Points());

        @Override
        public float get(net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.@org.jetbrains.annotations.Nullable ClientLevel level, net.minecraft.world.entity.@org.jetbrains.annotations.Nullable ItemOwner by, int seed) {
            return stack.getItem() instanceof com.lumina.bridge.modern.ToolItem item ? item.picture(stack, by == null ? null : by.asLivingEntity()) : 0;
        }

        @Override
        public com.mojang.serialization.MapCodec<Points> type() {
            return CODEC;
        }
    }
    *///?}

    public static void start(IEventBus bus) {
        bus.addListener(DressedModel::wrap);
        EffectRenderer.start(bus);
        StillRenderer.start(bus);
        Marks.start();
        Keys.start(bus);
        //? if >=26.4 {
        /*bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, to -> to.register(Identifier.fromNamespaceAndPath(ModId.ID, POINTS), Points.CODEC)));
        *///?} elif >=26.1 {
        /*bus.addListener((net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(com.lumina.bridge.ModId.ID, POINTS), Points.CODEC));
        *///?}
        //? if >=1.21 {
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) ->
                com.lumina.bridge.modern.WornItem.all().forEach(item -> event.registerItem(WornLook.of(item), item)));
        //?}
        SceneRenderer.start(bus);
        VideoButton.start();
        BesideScreen.start(bus);
        ClassicPack.start(bus);
        //? if >=1.21 {
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            //? if <26.1
            com.lumina.bridge.modern.compat.CrystalScience.pictures();
            MatterPicture.start();
            cells();
            needles();
        }));
        //?} else {
        /*bus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            MatterPicture.start();
            cells();
            needles();
        }));
        *///?}
        //? if >=26.4 {
        /*// by the name of its menu
        MenuScreens.ScreenConstructor<com.lumina.bridge.modern.MachineMenu, MachineScreen> screen = MachineScreen::new;
        bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.MENU_SCREEN, to -> to.register(Identifier.fromNamespaceAndPath(ModId.ID, "machine"), screen)));
        bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.MENU_SCREEN, to -> appeng.client.InitScreens.register(
                (type, made) -> to.register(net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(type), made), Terminals.menu(), TerminalScreen::new, TerminalScreen.STYLE)));
        *///?} elif >=1.21 {
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(ScreenSide.type(), MachineScreen::new));
        //? if >=26.1 {
        /*bus.addListener((RegisterMenuScreensEvent event) -> appeng.client.InitScreens.register(event, Terminals.menu(), TerminalScreen::new, TerminalScreen.STYLE));
        *///?} else {
        bus.addListener((RegisterMenuScreensEvent event) -> {
            if (Terminals.isUniversal())
                appeng.init.client.InitScreens.register(event, Terminals.menu(), UniversalTerminalScreen::of, UniversalTerminalScreen.STYLE);
            else
                appeng.init.client.InitScreens.register(event, Terminals.menu(), TerminalScreen::new, TerminalScreen.STYLE);
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) -> {
            event.register(ClientEntry::partColour, Terminals.parts());
            event.register(ClientEntry::cellColour, com.lumina.bridge.modern.CellItem.all().toArray(new net.minecraft.world.level.ItemLike[0]));
        });
        appeng.api.parts.PartModels.registerModels(Terminals.models());
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) ->
                com.lumina.bridge.modern.MarkItem.ALL.forEach(mark -> event.registerItem(MarkPicture.of(mark), mark)));
        //?}
        //?} else {
        /*bus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            MenuScreens.register(ScreenSide.type(), MachineScreen::new);
            if (Terminals.isUniversal())
                appeng.init.client.InitScreens.register(Terminals.menu(), UniversalTerminalScreen::of, UniversalTerminalScreen.STYLE);
            else
                appeng.init.client.InitScreens.register(Terminals.menu(), TerminalScreen::new, TerminalScreen.STYLE);
        }));
        bus.addListener((net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) -> {
            event.register(ClientEntry::partColour, Terminals.parts());
            event.register(ClientEntry::cellColour, com.lumina.bridge.modern.CellItem.all().toArray(new net.minecraft.world.level.ItemLike[0]));
        });
        appeng.api.parts.PartModels.registerModels(Terminals.models());
        *///?}
    }
}
