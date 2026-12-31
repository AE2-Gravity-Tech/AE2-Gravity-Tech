package com.lumina.bridge.modern;

import appeng.items.parts.PartItem;
import appeng.menu.implementations.MenuTypeBuilder;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
//? if >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
//?} else {
/*import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
*///?}

import java.util.ArrayList;
import java.util.List;

/** The mod's {@link TerminalSpec}s as items, and the menu they share. */
public final class Terminals {
    static MenuType<TerminalMenu> menu;
    private static final List<TerminalSpec> SPECS = new ArrayList<>();
    private static final List<Item> PARTS = new ArrayList<>();
    private static final List<appeng.items.tools.powered.WirelessTerminalItem> CARRIED = new ArrayList<>();

    private Terminals() {
    }

    /** Whether AE2 Wireless Terminals is there, for the versions it is known in. */
    public static boolean isUniversal() {
        //? if >=26.1 {
        /*return false;
        *///?} elif >=1.21 {
        return net.neoforged.fml.ModList.get().isLoaded("ae2wtlib");
        //?} else {
        /*return net.minecraftforge.fml.ModList.get().isLoaded("ae2wtlib");
        *///?}
    }

    static void start(IEventBus bus) {
        //? if >=1.21 && <26.1 {
        if (isUniversal())
            UniversalTerminal.start(() -> CARRIED.get(0));
        //?} elif <1.21 {
        /*// after that mod has made its own in this event; a bit later AE2 takes no more keys
        if (isUniversal())
            bus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, (net.minecraftforge.registries.RegisterEvent event) -> {
                if (event.getRegistryKey().equals(net.minecraft.core.registries.Registries.ITEM))
                    UniversalTerminal.started(CARRIED.get(0));
            });
        *///?}
        // what AE2 does for its own: energy cards, the link to a network, charging
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> CARRIED.forEach(item -> {
            appeng.api.upgrades.Upgrades.add(appeng.core.definitions.AEItems.ENERGY_CARD, item, 2, appeng.core.localization.GuiText.WirelessTerminals.getTranslationKey());
            appeng.api.features.GridLinkables.register(item, appeng.items.tools.powered.WirelessTerminalItem.LINKABLE_HANDLER);
        })));
        //? if >=26.1 {
        /*bus.addListener((RegisterCapabilitiesEvent event) -> CARRIED.forEach(item -> event.registerItem(Capabilities.Energy.ITEM,
                (stack, access) -> new appeng.items.tools.powered.powersink.PoweredItemCapabilities(access, item, item), item)));
        *///?} elif >=1.21 {
        bus.addListener((RegisterCapabilitiesEvent event) -> CARRIED.forEach(item -> event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, none) -> new appeng.items.tools.powered.powersink.PoweredItemCapabilities(stack, item), item)));
        //?}
    }

    static void add(TerminalSpec spec) {
        SPECS.add(spec);
    }

    static List<TerminalSpec> all() {
        return SPECS;
    }

    static Item item(TerminalSpec spec, Item.Properties properties) {
        if (spec.wireless()) {
            //? if >=26.1 {
            /*TerminalItem item = new TerminalItem(spec, properties.stacksTo(1));
            *///?} else {
            appeng.items.tools.powered.WirelessTerminalItem item = isUniversal() ? UniversalTerminal.make(spec) : new TerminalItem(spec, properties.stacksTo(1));
            //?}
            CARRIED.add(item);
            return item;
        }
        Item item = new PartItem<>(properties, TerminalPart.class, part -> new TerminalPart(part, spec));
        PARTS.add(item);
        return item;
    }

    static MenuType<TerminalMenu> makeMenu() {
        if (menu != null)
            return menu;
        var of = MenuTypeBuilder.<TerminalMenu, TerminalHost>create(TerminalMenu::new, TerminalHost.class);
        //? if >=1.21 {
        return menu = of.buildUnregistered(ModernScreens.id("pattern_terminal"));
        //?} else {
        /*return menu = of.build("ae2_gvt_pattern_terminal");       // that name is only for AE2's own list, which it has gone through by now
        *///?}
    }

    /** One that is open without a screen, for the checks. */
    public static TerminalMenu open(net.minecraft.server.level.ServerPlayer player, TerminalPart part) {
        TerminalMenu open = new TerminalMenu(menu, 1, player.getInventory(), part);
        player.containerMenu = open;
        return open;
    }

    // ── for the screen on the player's computer ──

    public static MenuType<TerminalMenu> menu() {
        return menu;
    }

    public static Item[] parts() {
        List<Item> all = new ArrayList<>(PARTS);
        all.addAll(Blocks.PART_ITEMS);
        return all.toArray(new Item[0]);
    }

    //? if <26.1 {
    /** What AE2 has to load for the parts. */
    public static List<net.minecraft.resources.ResourceLocation> models() {
        List<net.minecraft.resources.ResourceLocation> out = new ArrayList<>();
        for (TerminalSpec spec : SPECS)
            if (!spec.wireless())
                for (String state : new String[]{"off", "on"})
                    out.add(TerminalPart.picture(spec, state));
        for (com.lumina.bridge.content.PartSpec spec : Blocks.parts())
            out.add(MachinePart.picture(spec));
        return out;
    }
    //?}

    public static TerminalSpec spec(TerminalMenu of) {
        return of.host.spec();
    }

    public static Data shown(TerminalMenu of) {
        return of.shown;
    }

    public static void act(TerminalMenu of, String what, int value) {
        ModernScreens.act(of.containerId, what, value);
    }
}
