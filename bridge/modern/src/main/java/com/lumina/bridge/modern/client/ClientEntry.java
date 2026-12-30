package com.lumina.bridge.modern.client;

import com.lumina.bridge.modern.ScreenSide;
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

    //? if <1.21 {
    /*// here, since a server cannot even look at a class that names it
    public static net.minecraft.world.entity.player.Player player() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }
    *///?}

    //? if >=1.21 {
    /** Those the server this player is on has sent. */
    public static net.minecraft.core.RegistryAccess registries() {
        return net.minecraft.client.Minecraft.getInstance().level.registryAccess();
    }
    //?}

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

    public static void start(IEventBus bus) {
        bus.addListener(DressedModel::wrap);
        EffectRenderer.start(bus);
        //? if >=26.4 {
        /*// by the name of its menu
        MenuScreens.ScreenConstructor<com.lumina.bridge.modern.MachineMenu, MachineScreen> screen = MachineScreen::new;
        bus.addListener((RegisterEvent event) -> event.register(ClientRegistries.MENU_SCREEN, to -> to.register(Identifier.fromNamespaceAndPath(ModId.ID, "machine"), screen)));
        *///?} elif >=1.21 {
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(ScreenSide.type(), MachineScreen::new));
        //?} else {
        /*bus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> MenuScreens.register(ScreenSide.type(), MachineScreen::new)));
        *///?}
    }
}
