package com.lumina.check;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.key.Key;
import appeng.api.stacks.AEItemKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
//? if >=1.21 {
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
*///?}

import java.util.ArrayList;
import java.util.List;

/** Development only: opens the world the checks left, places a hub and clicks both as a player at the computer does, takes a picture and ends. */
final class Look {
    private static final BlockPos HUB = new BlockPos(8, 101, 12), BESIDE = new BlockPos(4, 101, 12), CONTROLLER = new BlockPos(400, 10, 400);

    private int ticks, late, waited, waiting;

    static void start() {
        Look look = new Look();
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> look.tick(Minecraft.getInstance()));
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END)
                look.tick(Minecraft.getInstance());
        });
        *///?}
    }

    private void tick(Minecraft mc) {
        if (mc.level == null && ++waiting % 200 == 0)
            System.out.println("look: waits at " + (screen(mc) instanceof net.minecraft.client.gui.screens.Screen s ? s.getClass().getSimpleName() + " " + s.getTitle() + s.getNarrationMessage() : null));
        // a world of our own makes the game ask first, as it does with any mod's: yes, and no copy of it
        if (mc.level == null && (screen(mc) instanceof net.minecraft.client.gui.screens.BackupConfirmScreen || screen(mc) instanceof net.minecraft.client.gui.screens.ConfirmScreen)
                && waiting > 200) {
            var asks = (net.minecraft.client.gui.screens.Screen) screen(mc);
            waiting = 0;        // twice would open the world twice
            int yes = asks instanceof net.minecraft.client.gui.screens.BackupConfirmScreen ? 1 : 0;
            List<net.minecraft.client.gui.components.Button> buttons = new ArrayList<>();
            for (Object each : asks.children())
                if (each instanceof net.minecraft.client.gui.components.Button button)
                    buttons.add(button);
            //? if >=26.4 {
            /*buttons.get(yes).onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0, false));
            *///?} elif >=26.1 {
            /*buttons.get(yes).onPress(new net.minecraft.client.input.KeyEvent(0, 0, 0));
            *///?} else {
            buttons.get(yes).onPress();
            //?}
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null)
            return;
        mc.mouseHandler.releaseMouse();
        // what comes next is done in the screen: once the server has opened it
        if ((ticks == 129 || ticks == 154 || ticks == 267) && !(mc.player.containerMenu instanceof com.lumina.bridge.modern.MachineMenu) && ++waited < 400)
            return;
        // LOOK=effects: only the hub as a whole and what it draws
        if ("effects".equals(System.getenv("LOOK")) && (ticks == 60 || ticks == 560))
            ticks = ticks == 60 ? 289 : 900;
        // LOOK=screens: the pattern graph and the machine access interface
        if ("screens".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 1200;
        // LOOK=materials: the crystals, casings, frames and glass, and what there is of items
        if ("materials".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 3000;
        // LOOK=holes: a black and a white hole, their waves, the tear in space and where it leads
        if ("holes".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 4000;
        // LOOK=factories: the gravity factories at work, and their screens
        if ("factories".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 5000;
        // LOOK=power: the generators, and the fusion generator from afar and near
        if ("power".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 6000;
        // LOOK=gravitons: a collector and the collider
        if ("gravitons".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 7000;
        // LOOK=elevator: the space elevator from afar and near, and its screens
        if ("elevator".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 8000;
        // LOOK=wear: the antigravity armour, its modules, the quantum controllers and the detector in a hand
        if ("wear".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 9000;
        // LOOK=viewer, with -Pwith=jei or emi: our pages of recipes
        if ("viewer".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 10000;
        // LOOK=network: what there is to know of a network
        if ("network".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 11000;
        // LOOK=building: what is to be built, and the builder's modes
        if ("building".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 12000;
        // LOOK=wireless, with -Pwith=wtlib: the pattern terminal to carry, and in that mod's universal terminal
        if ("wireless".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 13000;
        // LOOK=extras: the video settings, the pack of old pictures, the guide; with -Pwith=jade what that says, too
        if ("extras".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 14000;
        // LOOK=orders: something picked at a terminal of AE2's, on a network with a hub
        if ("orders".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 15000;
        // LOOK=beside: the three tabs, a controller put into the air, where parts go, and what is added to AE2's screens
        if ("beside".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 16000;
        // LOOK=theory: the test hub full of patterns, what the developers' commands say, the whole theory, and the test storage
        if ("theory".equals(System.getenv("LOOK")) && ticks >= 60) {
            if (theory == null)
                theory = new ShownTheory(game(mc));
            theory.tick();
            return;
        }
        if (ticks >= 16000) {
            beside(mc);
            return;
        }
        if (ticks >= 15000) {
            orders(mc);
            return;
        }
        if (ticks >= 14000) {
            extras(mc);
            return;
        }
        if (ticks >= 13000) {
            wireless(mc);
            return;
        }
        if (ticks >= 12000) {
            building(mc);
            return;
        }
        if (ticks >= 11000) {
            network(mc);
            return;
        }
        if (ticks >= 10000) {
            viewer(mc);
            return;
        }
        if (ticks >= 9000) {
            wear(mc);
            return;
        }
        if (ticks >= 8000) {
            elevator(mc);
            return;
        }
        if (ticks >= 7000) {
            gravitons(mc);
            return;
        }
        if (ticks >= 6000) {
            power(mc);
            return;
        }
        if (ticks >= 5000) {
            factories(mc);
            return;
        }
        if (ticks >= 4000) {
            holes(mc);
            return;
        }
        if (ticks >= 3000) {
            materials(mc);
            return;
        }
        if (ticks > 1200) {
            screens(mc);
            return;
        }
        switch (++ticks) {
            case 20, 60 -> stand(mc, 6.5, 101.4, 8.5, 0, 12);
            case 100 -> click(mc, BESIDE.above(), Direction.UP);         // the hub in the hand, into the air
            case 120 -> click(mc, BESIDE.above(), Direction.NORTH);
            // the screen of the new one: a unit of each kind by shift-click, from the hotbar
            case 130 -> move(mc, 38 + 27 + 1);
            case 135 -> move(mc, 38 + 27 + 2);
            case 145 -> picture(mc, "look.png");
            case 147 -> mc.player.closeContainer();
            // the other one with so many patterns that they have to be scrolled
            case 148 -> mc.getSingleplayerServer().execute(() -> {
                var world = com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld());
                TwinStarHub hub = (TwinStarHub) world.machine(com.lumina.bridge.Positions.of(HUB));
                for (int i = 0; i < 100; i++)
                    world.storage().insert(hub.site().pos(), List.of(com.lumina.bridge.Face.WEST), hub.patterns().get(i % 2), 1);
            });
            case 150 -> click(mc, HUB, Direction.NORTH);
            case 155, 156, 157 -> wheel(mc);
            case 166 -> picture(mc, "screen.png");
            case 168 -> mc.player.closeContainer();
            // the hub on its network, from where its controller looks
            case 170 -> stand(mc, 402, 11.4, 404.5, 180, 12);
            case 260 -> click(mc, CONTROLLER, Direction.SOUTH);
            // the button's own question: patterns from the network
            case 268 -> com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, "migrate", 0);
            case 275 -> mc.player.closeContainer();
            case 280 -> picture(mc, "network.png");
            // and all of it
            case 290 -> stand(mc, 400, 85, 560, 180, 8);
            case 560 -> picture(mc, "structure.png");
            // near to where its rings pass, formed and, with one block of it gone, not
            case 570 -> stand(mc, 401, 54, 468, 180, 30);
            case 690 -> picture(mc, "formed.png");
            case 692 -> top(mc, com.lumina.bridge.content.Structures.Block.AIR);
            case 770 -> picture(mc, "unformed.png");
            case 772 -> top(mc, new com.lumina.bridge.content.Structures.Block("ae2_gvt:hub_pillar", null, com.lumina.bridge.content.Structures.Half.WHOLE));
            case 830 -> picture(mc, "again.png");
            // what shines at night
            case 832 -> command(mc, "time set 18000");
            case 900 -> picture(mc, "night.png");
            // between its rings, both holes in sight: by day, by night, and switched off
            case 902 -> {
                //? if >=26.4 {
                /*if (System.getenv("LOOK_TRANSPARENCY") != null)       // the game puts it back when it is only written in its options
                    mc.options.improvedTransparency().set(true);
                *///?}
                command(mc, "time set 6000");
                stand(mc, 400, 71, 455, 180, 0);
            }
            case 1000 -> {
                picture(mc, "effect.png");
                //? if >=26.4
                //System.out.println("look: improved transparency " + mc.options.improvedTransparency().get());
            }
            case 1002 -> command(mc, "time set 18000");
            case 1040 -> picture(mc, "effect-night.png");
            case 1042 -> stand(mc, 372, 72, 412, 180, 10);
            case 1100 -> picture(mc, "hole.png");
            case 1102 -> com.lumina.ae2_gvt.Options.effects(false);
            case 1110 -> picture(mc, "off.png");
            case 1112 -> com.lumina.ae2_gvt.Options.effects(true);
            case 1130 -> mc.stop();
            default -> {
            }
        }
    }

    private static Object screen(Minecraft mc) {
        //? if >=26.4 {
        /*return mc.gui.screen();
        *///?} else {
        return mc.screen;
        //?}
    }

    private static void dress(Minecraft mc) {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var slots = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                    net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
            var pieces = ShownWear.pieces();
            for (int i = 0; i < pieces.length; i++)
                player.setItemSlot(slots[i], pieces[i].handle(AEItemKey.class).toStack(1));
            for (int slot = 0; slot < 9; slot++)
                player.getInventory().setItem(slot, Hub.items.named("ae2_gvt:gravity_wave_detector").handle(AEItemKey.class).toStack(1));
            player.getInventory().setItem(9, Hub.items.named("ae2_gvt:armor_module_night_vision").handle(AEItemKey.class).toStack(1));
            player.getInventory().setItem(10, Hub.items.named("ae2_gvt:armor_module_strength").handle(AEItemKey.class).toStack(1));
            player.inventoryMenu.broadcastChanges();
            System.out.println("look: dressed, holds " + player.getInventory().getItem(0) + " " + player.gameMode.getGameModeForPlayer());
        });
    }

    private void wear(Minecraft mc) {
        switch (++ticks) {
            case 9001 -> dress(mc);
            case 9020 -> dress(mc);
            case 9002 -> stand(mc, 60.5, 102, 113.5, 180, 0);
            case 9040 -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            case 9060 -> picture(mc, "wear.png");
            case 9061 -> mc.player.getAbilities().flying = true;
            case 9062 -> stand(mc, 60.5, 106, 113.5, 180, 0);
            case 9100 -> picture(mc, "wear-fly.png");
            case 9101 -> mc.player.getAbilities().flying = false;
            case 9102 -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            case 9103 -> stand(mc, 61.5, 102, 115.5, 0, 20);
            case 9135 -> picture(mc, "wear-quantum.png");
            case 9136 -> click(mc, new BlockPos(61, 101, 120), Direction.NORTH);
            case 9165 -> picture(mc, "wear-quantum-screen.png");
            case 9166 -> mc.player.closeContainer();
            case 9170 -> com.lumina.bridge.modern.Wearers.press("armor_modules", null);
            case 9200 -> picture(mc, "wear-modules.png");
            case 9201 -> mc.player.closeContainer();
            case 9202 -> stand(mc, 61.5, 102, 145.5, 0, 20);
            case 9204 -> click(mc, new BlockPos(61, 101, 150), Direction.NORTH);
            case 9240 -> picture(mc, "wear-slave-screen.png");
            case 9250 -> mc.stop();
            default -> {
            }
        }
    }

    private static void viewed(String page) {
        for (String each : new String[]{"com.lumina.bridge.modern.viewer.JeiPages", "com.lumina.bridge.modern.viewer.EmiPages"})
            try {
                Class.forName(each).getMethod("show", String.class).invoke(null, page);
                return;
            } catch (ReflectiveOperationException | LinkageError other) {
                System.out.println("look: " + each + " " + (other.getCause() == null ? other : other.getCause()));
            }
    }

    private void viewer(Minecraft mc) {
        switch (++ticks) {
            case 10001 -> stand(mc, 60.5, 102, 113.5, 180, 0);
            case 10100 -> viewed("gravity_processing");
            case 10130 -> picture(mc, "viewer-gravity_processing.png");
            case 10140 -> viewed("fusion");
            case 10170 -> picture(mc, "viewer-fusion.png");
            case 10180 -> viewed("graviton_collider");
            case 10210 -> picture(mc, "viewer-graviton_collider.png");
            case 10220 -> viewed("space_mining");
            case 10250 -> picture(mc, "viewer-space_mining.png");
            case 10260 -> viewed("world_interaction");
            case 10290 -> picture(mc, "viewer-world_interaction.png");
            case 10300 -> viewed("structures");
            case 10340 -> picture(mc, "viewer-structures.png");
            case 10350 -> mc.stop();
            default -> {
            }
        }
    }

    private ShownTheory theory;

    private static ShownTheory.Game game(Minecraft mc) {
        return new ShownTheory.Game() {
            private ServerPlayer player() {
                return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            }

            @Override
            public com.lumina.bridge.port.World world() {
                return com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld());
            }

            @Override
            public void onServer(Runnable run) {
                mc.getSingleplayerServer().execute(run);
            }

            @Override
            public void stand(double x, double y, double z) {
                Look.stand(mc, x, y, z, 180, 0);
            }

            @Override
            public void click(com.lumina.bridge.Pos at) {
                Look.click(mc, new BlockPos(at.x(), at.y(), at.z()), Direction.SOUTH);
            }

            @Override
            public void command(String line) {
                mc.player.connection.sendCommand(line.substring(1));
            }

            @Override
            public void allow() {
                //? if >=26.4 {
                /*mc.getSingleplayerServer().getPlayerList().op(player().nameAndId());
                *///?} elif >=1.21 {
                mc.getSingleplayerServer().getPlayerList().setAllowCommandsForAllPlayers(true);
                //?} else {
                /*mc.getSingleplayerServer().getPlayerList().setAllowCheatsForAllPlayers(true);
                *///?}
            }

            @Override
            public void ask(String what) {
                com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, what, 0);
            }

            @Override
            public Object screen() {
                return Look.screen(mc);
            }

            @Override
            public void picture(String name) {
                Look.picture(mc, name);
            }

            @Override
            public void mine(com.lumina.bridge.Pos at) {
                onServer(() -> {
                    BlockPos pos = new BlockPos(at.x(), at.y(), at.z());
                    var level = mc.getSingleplayerServer().overworld();
                    level.destroyBlock(pos, true, player());
                    for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2))) {
                        System.out.println("look: fell " + item.getItem());
                        player().getInventory().setItem(0, item.getItem().copy());
                        item.discard();
                    }
                    player().inventoryMenu.broadcastChanges();
                });
            }

            @Override
            public OrderCheck.Stage stage() {
                return new OrderStage(mc.getSingleplayerServer().overworld());
            }

            @Override
            public void put(com.lumina.bridge.Pos beside) {
                Look.click(mc, new BlockPos(beside.x(), beside.y(), beside.z()), Direction.UP);
            }

            @Override
            public void close() {
                mc.player.closeContainer();
            }

            @Override
            public void end() {
                mc.stop();
            }
        };
    }

    private void network(Minecraft mc) {
        switch (++ticks) {
            case 11001 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 11150 -> click(mc, CONTROLLER, Direction.SOUTH);
            case 11172 -> com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, "requests", 0);
            case 11215 -> hand = new PageHand(screen(mc));
            case 11216 -> picture(mc, "network-finder.png");
            case 11217 -> hand.click(40, 60);
            case 11219 -> hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
            case 11242 -> hand.tab(2);
            case 11258 -> hand.click(40, 60);
            case 11272 -> picture(mc, "network-where.png");
            case 11240 -> picture(mc, "network-places.png");
            case 11274 -> hand.tab(3);
            case 11290 -> picture(mc, "network-usage.png");
            case 11291 -> hand.click(40, 100);
            case 11302 -> picture(mc, "network-machine.png");
            case 11303 -> hand.tab(4);
            case 11320 -> hand.click(40, 60);
            case 11345 -> picture(mc, "network-theory.png");
            case 11346 -> hand.tab(5);
            case 11380 -> picture(mc, "network-requests.png");
            case 11390 -> mc.stop();
            default -> {
            }
        }
    }

    private void orders(Minecraft mc) {
        // a busy computer is slower than the steps here
        boolean planned = ticks == 15229 || ticks == 15384;
        if ((planned || ticks == 15164 || ticks == 15334) && !PageHand.isOrder(screen(mc), planned) && ++late < 600)
            return;
        switch (++ticks) {
            case 15001 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 15150, 15320 -> mc.getSingleplayerServer().execute(() -> {
                var player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                appeng.menu.me.crafting.CraftAmountMenu.open(player, appeng.menu.locator.MenuLocators.forBlockEntity(player.level().getBlockEntity(new BlockPos(401, 10, 401))),
                        appeng.api.stacks.AEItemKey.of(net.minecraft.world.item.Items.STICK), 1);
            });
            case 15165, 15335 -> hand = new PageHand(screen(mc));
            case 15170 -> picture(mc, "orders-page.png");
            case 15171 -> hand.type("9999");
            case 15185, 15345 -> hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
            case 15230 -> picture(mc, "orders-missing.png");
            case 15231 -> hand.plan(20, 92);
            case 15245 -> picture(mc, "orders-trace.png");
            case 15246 -> hand.press("plan", 1);
            case 15260 -> picture(mc, "orders-graph.png");
            case 15261 -> hand.escape();
            case 15273 -> hand.press("plan", 5);
            case 15286 -> hand.press("order", 14);      // AE2's own after all
            case 15300 -> picture(mc, "orders-original.png");
            case 15385 -> picture(mc, "orders-plan.png");
            case 15386 -> hand.press("plan", 2);      // started: back at the terminal
            case 15410 -> picture(mc, "orders-started.png");
            case 15420 -> mc.stop();
            default -> {
            }
        }
    }

    private static void hold(Minecraft mc, String id) {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            for (int i = 0; i < 9; i++)
                player.getInventory().setItem(i, Hub.items.named(id).handle(AEItemKey.class).toStack(1));
            player.inventoryMenu.broadcastChanges();
        });
    }

    private static boolean works(Minecraft mc) {
        var hub = (com.lumina.ae2_gvt.hub.TwinStarHub) com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()).machine(com.lumina.bridge.Positions.of(CONTROLLER));
        return hub != null && hub.node() != null && hub.node().service() != null && hub.node().service().hasHub();
    }

    private static com.lumina.twinstar.network.NetworkEngine engine(Minecraft mc) {
        var hub = (com.lumina.ae2_gvt.hub.TwinStarHub) com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()).machine(com.lumina.bridge.Positions.of(CONTROLLER));
        return (com.lumina.twinstar.network.NetworkEngine) hub.node().service();
    }

    private static void open(Minecraft mc, net.minecraft.world.inventory.MenuType<?> type) {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            // without a cell in it a chest is no terminal
            var in = ((appeng.blockentity.AEBaseInvBlockEntity) player.level().getBlockEntity(new BlockPos(401, 10, 401))).getInternalInventory();
            if (in.getStackInSlot(1).isEmpty())
                in.setItemDirect(1, Hub.items.named("ae2_gvt:fe_storage_cell_64k").handle(AEItemKey.class).toStack(1));
            appeng.menu.MenuOpener.open(type, player, appeng.menu.locator.MenuLocators.forBlockEntity(player.level().getBlockEntity(new BlockPos(401, 10, 401))));
        });
    }

    /** As a click on the tab does. */
    private static void tab(Minecraft mc, String name) {
        try {
            for (var method : net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class.getDeclaredMethods())
                if (method.getParameterCount() == 1 && method.getParameterTypes()[0] == net.minecraft.world.item.CreativeModeTab.class && method.getReturnType() == void.class
                        && !java.lang.reflect.Modifier.isStatic(method.getModifiers())) {
                    method.setAccessible(true);
                    for (var tab : net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB)
                        if (net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab).toString().equals("ae2_gvt:" + name)) {
                            method.invoke(screen(mc), tab);
                            System.out.println("look: tab " + name + " has " + tab.getDisplayItems().size() + ": " + tab.getDisplayItems().stream().map(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i.getItem()).getPath()).toList());
                        }
                    return;
                }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static com.lumina.bridge.modern.client.BesideScreen over(Minecraft mc) {
        return com.lumina.bridge.modern.client.BesideScreen.of((net.minecraft.client.gui.screens.Screen) screen(mc));
    }

    /** Where the game believes the mouse is; it is put back with every tick. */
    private static void mouse(Minecraft mc, int x, int y) {
        try {
            for (String name : new String[]{"xpos", "ypos"}) {
                var field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(mc.mouseHandler, mc.getWindow().getGuiScale() * (name.equals("xpos") ? x : y));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void beside(Minecraft mc) {
        if (ticks >= 16340 && ticks < 16371 && screen(mc) != null)
            mouse(mc, over(mc).left() + 50, over(mc).top() + 30);
        // the chunks of the hub come in one by one
        if (ticks == 16199 && (!works(mc)) && ++late < 900)
            return;
        BlockPos air = new BlockPos(700, 151, 704);
        switch (++ticks) {
            case 16001 -> stand(mc, 700.5, 150, 700.5, 0, 0);
            case 16060 -> {
                var creative = new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
                //? if >=26.4 {
                /*mc.gui.setScreen(creative);
                *///?} else {
                mc.setScreen(creative);
                //?}
            }
            case 16065 -> tab(mc, "ae2_gvt");
            case 16070 -> picture(mc, "beside-tab.png");
            case 16071 -> tab(mc, "ae2_gvt.building_blocks");
            case 16076 -> picture(mc, "beside-tab-building.png");
            case 16077 -> tab(mc, "lumina_multiblock");
            case 16082 -> picture(mc, "beside-tab-multiblock.png");
            case 16083 -> mc.player.closeContainer();
            case 16084 -> hold(mc, ShownBeside.PUT);
            case 16100 -> picture(mc, "beside-height.png");
            case 16101 -> System.out.println("look: into the air " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
            case 16112 -> {
                System.out.println("look: there is " + mc.getSingleplayerServer().overworld().getBlockState(air) + ", here " + mc.level.getBlockState(air));
                hold(mc, ShownBeside.PART);
            }
            case 16135 -> picture(mc, "beside-places.png");
            case 16136 -> mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().overworld().removeBlock(air, false));
            case 16137 -> hold(mc, ShownBeside.TALL);
            case 16155 -> picture(mc, "beside-tall.png");
            case 16156 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 16190, 16200 -> open(mc, appeng.menu.me.common.MEStorageMenu.TYPE);        // the chest needs a moment with a new cell
            case 16225 -> picture(mc, "beside-terminal.png");
            case 16226 -> com.lumina.bridge.screen.Beside.Line.all.numbers();
            case 16230 -> picture(mc, "beside-numbers.png");
            case 16231 -> com.lumina.bridge.screen.Beside.Line.all.numbers();
            case 16232 -> ShownBeside.button(over(mc));
            case 16260 -> picture(mc, "beside-network.png");
            case 16261 -> new PageHand(screen(mc)).tab(0);
            case 16285 -> picture(mc, "beside-back.png");
            case 16286 -> mc.getSingleplayerServer().execute(() -> ShownBeside.plan(engine(mc)));
            case 16310 -> mc.getSingleplayerServer().execute(() -> ShownBeside.start(engine(mc), mc.player.getUUID()));
            case 16312 -> open(mc, appeng.menu.me.crafting.CraftingStatusMenu.TYPE);
            case 16370 -> picture(mc, "beside-status.png");
            case 16371 -> {
                int[] at = ShownBeside.first(over(mc));
                System.out.println("look: first in the list " + java.util.Arrays.toString(at));
                if (at != null)
                    ShownBeside.twice(over(mc), at[0], at[1]);
            }
            case 16380 -> mc.player.closeContainer();
            case 16390 -> picture(mc, "beside-sites.png");
            case 16391 -> mc.getSingleplayerServer().execute(() -> ShownBeside.cancel(engine(mc)));
            case 16400 -> mc.stop();
            default -> {
            }
        }
    }

    /** Pages of the guide to have a picture of. */
    private static final String[] PAGES = {"index", "gravity-tech/synthesis_pattern", "gravity-tech/multiblocks/fusion-generator", "gravity-tech/materials/three-crystals", "gravity-tech/gravity_processing_factory", "gravity-tech/holes"};

    private void extras(Minecraft mc) {
        //? if >=26.4 {
        /*if (mc.gui.overlay() != null)
            return;
        *///?} else {
        if (mc.getOverlay() != null)        // it reads its pictures anew
            return;
        //?}
        ++ticks;
        if (ticks >= 14500 && ticks < 14500 + 40 * PAGES.length) {
            int at = (ticks - 14500) / 40;
            if (ticks % 40 == 20)
                GuidePages.open(PAGES[at]);
            if (ticks % 40 == 19 && ticks > 14520)
                picture(mc, "extras-guide" + at + ".png");
            return;
        }
        switch (ticks) {
            case 14001 -> stand(mc, 53.5, 102.9, 24.6, 180, 12);
            case 14020 -> mc.getSingleplayerServer().execute(() -> {
                var world = com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld());
                ShownPower.start(world, new OrderStage(mc.getSingleplayerServer().overworld()));
            });
            // what is looked at, one after another
            case 14040 -> facing(mc, new BlockPos(51, 101, 20));
            case 14080 -> picture(mc, "extras-jade-generator.png");
            case 14081 -> facing(mc, new BlockPos(200, 104, 200));
            case 14130 -> picture(mc, "extras-jade-fusion.png");
            case 14131 -> facing(mc, new BlockPos(199, 103, 200));
            case 14170 -> picture(mc, "extras-jade-port.png");
            case 14171 -> mc.getSingleplayerServer().execute(() -> {
                mc.getSingleplayerServer().overworld().getChunk(new BlockPos(60, 140, 120));
                com.lumina.lmb.world.Multiblocks.game().place(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), com.lumina.bridge.Pos.of(60, 140, 120),
                        new com.lumina.bridge.content.Structures.Block("ae2_gvt:black_hole", null, com.lumina.bridge.content.Structures.Half.WHOLE));
            });
            case 14173 -> facing(mc, new BlockPos(60, 140, 120));
            case 14210 -> picture(mc, "extras-jade-hole.png");
            case 14211 -> mc.getSingleplayerServer().execute(() -> ShownElevator.start(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), new OrderStage(mc.getSingleplayerServer().overworld())));
            case 14212 -> facing(mc, new BlockPos(100, 86, 304));
            case 14260 -> picture(mc, "extras-jade-elevator.png");
            // the button in the game's video settings, and where it leads
            case 14268 -> set(mc, new net.minecraft.client.gui.screens.PauseScreen(true));
            case 14270 -> set(mc, new net.minecraft.client.gui.screens.
                    //? if >=1.21
                    options.
                    VideoSettingsScreen((net.minecraft.client.gui.screens.Screen) screen(mc),
                    //? if >=1.21
                    mc,
                    mc.options));
            case 14285 -> picture(mc, "extras-video.png");
            case 14286 -> {
                var on = (net.minecraft.client.gui.screens.Screen) screen(mc);
                double x = on.width - 40, y = 14;
                //? if >=26.1 {
                /*NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre(on, new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false));
                *///?} elif >=1.21 {
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre(on, x, y, 0));
                //?} else {
                /*MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre(on, x, y, 0));
                *///?}
            }
            case 14300 -> picture(mc, "extras-video-page.png");
            case 14301 -> set(mc, null);
            // new pictures and old ones
            case 14302 -> stand(mc, 60.5, 104.5, 51.5, 0, 24);
            case 14320 -> mc.getSingleplayerServer().execute(() -> ShownMaterials.build(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 14380 -> picture(mc, "extras-new.png");
            case 14381 -> pack(mc, true);
            case 14440 -> picture(mc, "extras-old.png");
            case 14441 -> {
                pack(mc, false);
                GuidePages.check(mc);
            }
            case 14760 -> mc.stop();
            default -> {
            }
        }
    }

    private static void set(Minecraft mc, net.minecraft.client.gui.screens.Screen screen) {
        //? if >=26.4 {
        /*mc.gui.setScreen(screen);
        *///?} else {
        mc.setScreen(screen);
        //?}
    }

    private static void pack(Minecraft mc, boolean on) {
        var packs = mc.getResourcePackRepository();
        String name = packs.getAvailableIds().stream().filter(id -> id.endsWith("classic")).findFirst().orElse(null);
        System.out.println("look: old pictures " + name + " " + (name != null && (on ? packs.addPack(name) : packs.removePack(name))));
        mc.reloadResourcePacks();
    }

    /** Before a side of it that is free, near enough for the block to be the one that is pointed at. */
    private static void facing(Minecraft mc, BlockPos at) {
        mc.getSingleplayerServer().execute(() -> {
            var level = mc.getSingleplayerServer().overworld();
            for (Direction side : new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN}) {
                if (!level.getBlockState(at.relative(side)).isAir())
                    continue;
                Vec3 eye = Vec3.atCenterOf(at).relative(side, level.getBlockState(at.relative(side, 2)).isAir() ? 2 : 0.9);
                float yaw = side.getAxis() == Direction.Axis.Y ? 0 : side.getOpposite().toYRot(), pitch = side == Direction.UP ? 90 : side == Direction.DOWN ? -90 : 0;
                System.out.println("look: at " + level.getBlockState(at) + " from " + side);
                stand(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
                return;
            }
            System.out.println("look: no free side of " + at);
        });
    }

    private void wireless(Minecraft mc) {
        switch (++ticks) {
            case 13001 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 13060 -> give(mc);
            case 13120 -> System.out.println("look: carried " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
            case 13160 -> picture(mc, "wireless.png");
            case 13161 -> mc.player.closeContainer();
            case 13165 -> universal(mc);
            case 13180 -> System.out.println("look: universal " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
            case 13220 -> picture(mc, "wireless-universal.png");
            case 13221, 13261, 13320, 13350 -> {
                try {
                    screen(mc).getClass().getMethod("cycleTerminal").invoke(screen(mc));
                } catch (ReflectiveOperationException e) {
                    System.out.println("look: no next terminal, " + e);
                }
            }
            case 13260 -> picture(mc, "wireless-next.png");
            case 13300 -> picture(mc, "wireless-round.png");
            // without a network it has to come round all the same (in 1.20.1 that mod opens none then)
            case 13301 -> unlink(mc);
            case 13349, 13380 -> System.out.println("look: unlinked " + screen(mc).getClass().getSimpleName());
            case 13390 -> mc.stop();
            default -> {
            }
        }
    }

    private static void unlink(Minecraft mc) {
        //? if >=1.21 && <26.1 {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            player.getInventory().getItem(0).remove(appeng.api.ids.AEComponents.WIRELESS_LINK_TARGET);
            player.inventoryMenu.broadcastChanges();
        });
        //?}
    }

    /** Ours and AE2's crafting terminal made into one, by the recipe. */
    private static void universal(Minecraft mc) {
        //? if <26.1 {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var level = mc.getSingleplayerServer().overworld();
            List<net.minecraft.world.item.ItemStack> in = List.of(player.getInventory().getItem(0).copy(), Hub.items.named("ae2:wireless_crafting_terminal").handle(AEItemKey.class).toStack(1));
            //? if >=1.21 {
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, in);
            var made = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level).map(found -> found.value().assemble(grid, level.registryAccess()));
            //?} else {
            /*var grid = new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu, 2, 1);
            grid.setItem(0, in.get(0));
            grid.setItem(1, in.get(1));
            var made = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level).map(found -> found.assemble(grid, level.registryAccess()));
            *///?}
            System.out.println("look: made " + made);
            made.ifPresent(stack -> player.getInventory().setItem(0, stack));
            player.inventoryMenu.broadcastChanges();
        });
        //?}
    }

    private void building(Minecraft mc) {
        switch (++ticks) {
            case 12001 -> stand(mc, 60.5, 103, 192.5, 180, 10);
            case 12020 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.put(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 12060 -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            case 12064 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.show(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), com.lumina.bridge.modern.ScreenSide.player(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)), com.lumina.bridge.Pos.of(60, 102, 180)));
            case 12090 -> picture(mc, "building.png");
            case 12091 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.show(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), com.lumina.bridge.modern.ScreenSide.player(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)), com.lumina.bridge.Pos.of(60, 102, 180)));
            case 12110 -> picture(mc, "building-layer.png");
            case 12111 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.put(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 12112 -> stand(mc, 300.5, 170, 470.5, 180, 20);
            case 12160 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.show(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), com.lumina.bridge.modern.ScreenSide.player(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)), com.lumina.bridge.Pos.of(300, 150, 300)));
            case 12220 -> picture(mc, "building-hub.png");
            case 12221 -> mc.getSingleplayerServer().execute(() -> ShownBuilding.page(com.lumina.bridge.modern.ScreenSide.player(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0))));
            case 12250 -> picture(mc, "building-page.png");
            case 12260 -> mc.stop();
            default -> {
            }
        }
    }

    private void elevator(Minecraft mc) {
        switch (++ticks) {
            case 8001 -> stand(mc, 175.5, 150, 375.5, 135, 2);
            case 8130 -> picture(mc, "elevator.png");
            case 8131 -> stand(mc, 100.5, 96, 350.5, 180, 8);
            case 8190 -> picture(mc, "elevator-foot.png");
            case 8191 -> stand(mc, 100.5, 87.2, 308.6, 180, 6);
            case 8200 -> mc.getSingleplayerServer().execute(() -> ShownElevator.start(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), new OrderStage(mc.getSingleplayerServer().overworld())));
            case 8215 -> picture(mc, "elevator-core.png");
            case 8216 -> click(mc, new BlockPos(100, 86, 304), Direction.SOUTH);
            case 8245 -> picture(mc, "elevator-screen.png");
            case 8246 -> mc.player.closeContainer();
            case 8250 -> click(mc, new BlockPos(98, 86, 304), Direction.SOUTH);
            case 8275 -> picture(mc, "elevator-stock.png");
            case 8276 -> mc.player.closeContainer();
            case 8277 -> command(mc, "time set 18000");
            case 8278 -> stand(mc, 150.5, 100, 350.5, 135, -20);
            case 8350 -> picture(mc, "elevator-night.png");
            case 8360 -> mc.stop();
            default -> {
            }
        }
    }

    private void gravitons(Minecraft mc) {
        switch (++ticks) {
            case 7001 -> stand(mc, 84.6, 103.2, 44.8, 150, 8);
            case 7070 -> picture(mc, "graviton-tower.png");
            case 7071 -> stand(mc, 82.5, 101.0, 42.6, 180, 18);
            case 7100 -> picture(mc, "graviton-core.png");
            case 7101 -> stand(mc, 110.5, 112, 75.5, 180, 42);
            case 7210 -> mc.getSingleplayerServer().execute(() -> ShownGravitons.start(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), new OrderStage(mc.getSingleplayerServer().overworld())));
            case 7250 -> picture(mc, "graviton-ring.png");
            case 7251 -> stand(mc, 114.5, 105.2, 57.2, 40, 28);
            case 7280 -> mc.getSingleplayerServer().execute(() -> ShownGravitons.empty(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 7283 -> picture(mc, "graviton-middle.png");
            case 7284 -> stand(mc, 110.5, 102.4, 71.0, 180, 8);
            case 7310 -> click(mc, new BlockPos(110, 102, 67), Direction.SOUTH);
            case 7335 -> mc.getSingleplayerServer().execute(() -> ShownGravitons.empty(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 7350 -> picture(mc, "graviton-screen.png");
            case 7351 -> mc.player.closeContainer();
            case 7352 -> command(mc, "time set 18000");
            case 7353 -> stand(mc, 118.5, 107, 71.5, 135, 24);
            case 7380 -> mc.getSingleplayerServer().execute(() -> ShownGravitons.empty(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 7420 -> picture(mc, "graviton-night.png");
            case 7430 -> mc.stop();
            default -> {
            }
        }
    }

    private void power(Minecraft mc) {
        switch (++ticks) {
            case 6001 -> stand(mc, 53.5, 102.9, 24.6, 180, 12);
            case 6040 -> mc.getSingleplayerServer().execute(() -> ShownPower.start(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), new OrderStage(mc.getSingleplayerServer().overworld())));
            case 6100 -> picture(mc, "power.png");
            case 6101 -> click(mc, new BlockPos(51, 101, 20), Direction.SOUTH);
            case 6130 -> picture(mc, "power-screen.png");
            case 6131 -> mc.player.closeContainer();
            case 6132 -> click(mc, new BlockPos(54, 101, 20), Direction.SOUTH);
            case 6160 -> picture(mc, "power-plain.png");
            case 6161 -> mc.player.closeContainer();
            case 6162 -> stand(mc, 200.5, 125, 275, 180, 0);
            case 6400 -> picture(mc, "fusion.png");
            case 6401 -> stand(mc, 214.5, 136, 222.5, 147, 8);
            case 6430 -> mc.getSingleplayerServer().execute(() -> ShownPower.heat(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), 9000));
            case 6540 -> picture(mc, "fusion-star.png");
            case 6541 -> stand(mc, 204.5, 107.2, 209.5, 155, 20);
            case 6575 -> picture(mc, "fusion-near.png");
            case 6576 -> stand(mc, 200.5, 105.2, 203.6, 180, 8);
            case 6590 -> click(mc, new BlockPos(200, 104, 200), Direction.SOUTH);
            case 6620 -> picture(mc, "fusion-screen.png");
            case 6621 -> com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, "open", 0);
            case 6650 -> picture(mc, "fusion-target.png");
            case 6652 -> mc.player.closeContainer();
            case 6653 -> mc.getSingleplayerServer().execute(() -> ShownPower.heat(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), 200000));
            case 6654 -> stand(mc, 200.5, 125, 255, 180, 0);
            case 6655 -> command(mc, "time set 18000");
            case 6780 -> picture(mc, "fusion-night.png");
            case 6790 -> mc.stop();
            default -> {
            }
        }
    }

    private void factories(Minecraft mc) {
        switch (++ticks) {
            case 5001 -> stand(mc, 43.6, 103.6, 57.0, 152, 14);
            case 5060 -> mc.getSingleplayerServer().execute(() -> ShownFactories.start(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), new OrderStage(mc.getSingleplayerServer().overworld())));
            case 5130 -> picture(mc, "factory.png");
            case 5131 -> stand(mc, 41.4, 101.9, 54.6, 158, 8);
            case 5165 -> picture(mc, "factory-near.png");
            case 5166 -> stand(mc, 36.6, 103.4, 47.4, -37, 14);
            case 5200 -> picture(mc, "factory-back.png");
            case 5201 -> stand(mc, 26.5, 101.6, 43.4, 180, 20);
            case 5230 -> picture(mc, "factory-small.png");
            case 5231 -> click(mc, new BlockPos(26, 101, 40), Direction.SOUTH);
            case 5262 -> picture(mc, "factory-screen.png");
            case 5263 -> mc.player.closeContainer();
            case 5264 -> stand(mc, 40.5, 102.2, 55.2, 180, 14);
            case 5290 -> click(mc, new BlockPos(40, 101, 52), Direction.SOUTH);
            case 5325 -> picture(mc, "factory-large-screen.png");
            case 5326 -> mc.player.closeContainer();
            case 5327 -> stand(mc, 40.5, 106.5, 53.6, 180, 70);
            case 5350 -> click(mc, new BlockPos(40, 104, 51), Direction.UP);
            case 5385 -> picture(mc, "factory-stock-screen.png");
            case 5386 -> mc.player.closeContainer();
            case 5387 -> stand(mc, 38.2, 102.6, 47.2, -37, 20);
            case 5415 -> click(mc, new BlockPos(40, 101, 50), Direction.NORTH);
            case 5450 -> picture(mc, "factory-pattern-screen.png");
            case 5460 -> mc.stop();
            default -> {
            }
        }
    }

    private void holes(Minecraft mc) {
        switch (++ticks) {
            case 4001 -> stand(mc, 60.5, 104, 80.5, 0, 0);
            case 4040 -> mc.getSingleplayerServer().execute(() -> ShownHoles.holes(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 4120 -> picture(mc, "holes.png");
            case 4121 -> stand(mc, 63.5, 104, 83.5, 0, 0);
            case 4150 -> picture(mc, "holes-near.png");
            case 4151 -> stand(mc, 60.5, 104, 80.5, 0, 0);
            case 4170 -> mc.getSingleplayerServer().execute(() -> ShownHoles.bang(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), 48));
            case 4173 -> picture(mc, "holes-wave.png");
            case 4240 -> mc.getSingleplayerServer().execute(() -> ShownHoles.bang(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()), 160));
            case 4248 -> picture(mc, "holes-flash.png");
            case 4300 -> mc.getSingleplayerServer().execute(() -> ShownHoles.tear(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 4360 -> picture(mc, "tear.png");
            case 4361 -> stand(mc, 60.5, 104, 90.5, 0, 0);
            case 4600 -> picture(mc, "starfield.png");
            case 4601 -> {
                mc.player.setYRot(135);
                mc.player.setXRot(-35);
            }
            case 4640 -> picture(mc, "starfield-up.png");
            case 4650 -> mc.stop();
            default -> {
            }
        }
    }

    private void materials(Minecraft mc) {
        switch (++ticks) {
            case 3001 -> stand(mc, 60.5, 104.5, 51.5, 0, 24);
            case 3040 -> mc.getSingleplayerServer().execute(() -> ShownMaterials.build(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld())));
            case 3140 -> picture(mc, "materials.png");
            case 3141 -> stand(mc, 56.5, 102.6, 54, 0, 20);
            case 3180 -> picture(mc, "materials-near.png");
            case 3181 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                List<Key> items = ShownMaterials.items();
                player.setGameMode(GameType.SURVIVAL);
                for (int i = 0; i < 36; i++)
                    player.getInventory().setItem(i, i < items.size() ? items.get(i).handle(AEItemKey.class).toStack(1) : net.minecraft.world.item.ItemStack.EMPTY);
                player.inventoryMenu.broadcastChanges();
            });
            case 3195 ->
                //? if >=26.4 {
                /*mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                *///?} else {
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                //?}
            case 3210 -> picture(mc, "materials-items.png");
            case 3220 -> mc.stop();
            default -> {
            }
        }
    }

    private PageHand hand;

    private int held;

    /** The hub has started on its network. */
    private static boolean running(Minecraft mc) {
        var world = com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld());
        return world.machine(com.lumina.bridge.Pos.of(400, 10, 400)) instanceof com.lumina.ae2_gvt.hub.TwinStarHub hub && hub.node() != null
                && hub.node().service() instanceof com.lumina.twinstar.network.NetworkEngine engine && engine.hasHub();
    }

    private void screens(Minecraft mc) {
        boolean page = screen(mc) instanceof com.lumina.bridge.modern.client.PageScreen;
        if ((ticks == 1290 && !(mc.player.containerMenu instanceof com.lumina.bridge.modern.MachineMenu) || ticks == 1300 && !page
                || ticks == 1430 && !(mc.player.containerMenu instanceof com.lumina.bridge.modern.MachineMenu)) && ++waited < 400)
            return;
        switch (++ticks) {
            case 1202 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 1279 -> {
                if (!running(mc) && ++held < 1200)
                    ticks--;
            }
            case 1280 -> click(mc, CONTROLLER, Direction.SOUTH);
            case 1292 -> picture(mc, "hub.png");
            case 1294 -> com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, "graph", 0);
            case 1301 -> hand = new PageHand(screen(mc));
            case 1330 -> picture(mc, "graph-list.png");
            case 1332 -> hand.type("玻");
            case 1345 -> picture(mc, "graph-search.png");
            case 1346 -> hand.click(40, 72);
            case 1360 -> picture(mc, "graph.png");
            case 1361 -> hand.click(40, 76);
            case 1375 -> System.out.println("look: " + hand.said());
            case 1376 -> hand.chip(1);
            case 1380 -> hand.type("鐵");
            case 1390 -> picture(mc, "graph-item.png");
            case 1391 -> hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
            case 1405 -> picture(mc, "graph-node.png");
            case 1406 -> hand.key(com.lumina.bridge.screen.Page.Press.UNDO);
            case 1415 -> hand.key(com.lumina.bridge.screen.Page.Press.UNDO);
            case 1424 -> System.out.println("look: " + hand.said());
            case 1425 -> hand.click(20, 12);
            case 1431 -> mc.player.closeContainer();
            case 1440 -> stand(mc, 401.5, 12.4, 402.5, 180, 20);
            case 1480 -> click(mc, new BlockPos(401, 12, 400), Direction.SOUTH);
            case 1500 -> picture(mc, "access.png");
            // our pattern terminal: on its cable, open, with a machine, the way to the graph; and the one to carry
            case 1501 -> mc.player.closeContainer();
            case 1505 -> stand(mc, 401.5, 10.4, 403.2, 180, 10);
            case 1507 -> give(mc);
            case 1540 -> picture(mc, "terminal-part.png");
            case 1541 -> System.out.println("look: " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(401.5, 11.5, 400.95), Direction.SOUTH, new BlockPos(401, 11, 400), false)));
            case 1560 -> picture(mc, "terminal.png");
            case 1561 -> pick(mc, "minecraft:furnace");
            case 1563 -> press(mc, 20, -150);
            case 1564 -> pick(mc, null);
            case 1575 -> picture(mc, "terminal-machine.png");
            case 1576 -> press(mc, 20, -114);
            case 1600 -> picture(mc, "terminal-graph.png");
            case 1601 -> new PageHand(screen(mc)).click(20, 12);
            case 1620 -> {
                System.out.println("look: back " + screen(mc).getClass().getSimpleName());
                mc.player.closeContainer();
            }
            case 1625 -> System.out.println("look: carried " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
            case 1650 -> picture(mc, "terminal-carried.png");
            // the interface on the cable, what the linker in the hand shows, its screen as an ME interface, and a machine shown from there
            case 1652 -> mc.player.closeContainer();
            case 1655 -> stand(mc, 402.9, 10.4, 397.9, 35, 5);
            case 1657 -> linker(mc);
            case 1700 -> picture(mc, "marks.png");
            case 1701 -> System.out.println("look: " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(new Vec3(401.5, 11.5, 400.05), Direction.NORTH, new BlockPos(401, 11, 400), false)));
            case 1718 -> pick(mc, "minecraft:furnace");        // no hint in the way
            case 1730 -> picture(mc, "access-stock.png");
            case 1731 -> pick(mc, null);
            case 1734, 1736 -> press(mc, 16, 38 - 222);
            case 1739 -> mc.player.closeContainer();
            case 1760 -> picture(mc, "point.png");
            // what is to be in stock, and a pattern whose product is a mark
            case 1762 -> stand(mc, 402, 11.4, 403.5, 180, 12);
            case 1800 -> click(mc, CONTROLLER, Direction.SOUTH);
            case 1815 -> com.lumina.bridge.modern.ScreenSide.act((com.lumina.bridge.modern.MachineMenu) mc.player.containerMenu, "requests", 0);
            case 1840 -> hand = new PageHand(screen(mc));
            case 1841 -> hand.click(60, 66);
            case 1850 -> picture(mc, "requests.png");
            case 1851 -> hand.clickRight(20, 12);
            case 1860 -> picture(mc, "requests-add.png");
            case 1861 -> hand.escape();
            case 1862 -> hand.click(20, 12);
            case 1885 -> {
                System.out.println("look: back " + screen(mc).getClass().getSimpleName());
                mc.player.closeContainer();
            }
            case 1886 -> stand(mc, 401.5, 10.4, 403.2, 180, 10);
            case 1920 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(401.5, 11.5, 400.95), Direction.SOUTH, new BlockPos(401, 11, 400), false));
            case 1940 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                ((com.lumina.bridge.modern.Talks) player.containerMenu).act(player, "mark", 0);
            });
            case 1960 -> picture(mc, "terminal-mark.png");
            case 1970 -> mc.stop();
            default -> {
            }
        }
    }

    /** A furnace to put into the terminal; and in the hand the one to carry, charged, linked to an access point that stands on the provider now. */
    private static void give(Minecraft mc) {
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            var level = mc.getSingleplayerServer().overworld();
            BlockPos provider = new BlockPos(403, 10, 400);
            // a network without a controller has no more than 8 channels: two that are done make room
            level.removeBlock(new BlockPos(402, 11, 400), false);
            level.removeBlock(new BlockPos(401, 10, 401), false);
            Hub.items.named("ae2:wireless_access_point").handle(AEItemKey.class).toStack(1).useOn(new net.minecraft.world.item.context.UseOnContext(level, player,
                    InteractionHand.MAIN_HAND, Hub.items.named("ae2:wireless_access_point").handle(AEItemKey.class).toStack(1),
                    new BlockHitResult(Vec3.atCenterOf(provider).relative(Direction.UP, 0.5), Direction.UP, provider, false)));
            var terminal = Hub.items.named("ae2_gvt:wireless_twin_star_pattern_terminal").handle(AEItemKey.class).toStack(1);
            ((appeng.items.tools.powered.WirelessTerminalItem) terminal.getItem()).injectAEPower(terminal, 1e9, appeng.api.config.Actionable.MODULATE);
            appeng.items.tools.powered.WirelessTerminalItem.LINKABLE_HANDLER.link(terminal, net.minecraft.core.GlobalPos.of(level.dimension(), provider.above()));
            player.getInventory().setItem(0, terminal);
            player.getInventory().setItem(9, Hub.items.named("minecraft:furnace").handle(AEItemKey.class).toStack(1));
            player.inventoryMenu.broadcastChanges();
            System.out.println("look: access point " + level.getBlockState(provider.above()));
        });
    }

    private static void linker(Minecraft mc) {
        mc.getSingleplayerServer().execute(() -> {
            var world = com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld());
            Key picked = world.actions().click(com.lumina.bridge.Pos.of(401, 12, 400), com.lumina.bridge.Face.UP, Hub.items.named("ae2_gvt:machine_link_tool"), false, true, (k, n) -> { });
            Shown.prepare(world, Hub.items.named("minecraft:oak_planks"), Hub.items.named("minecraft:iron_ingot"), Hub.items.named("minecraft:glass"));
            ServerPlayer player = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            player.getInventory().setItem(0, picked.handle(AEItemKey.class).toStack(1));
            player.getInventory().setItem(1, Hub.items.named("ae2_gvt:machine_access_interface").handle(AEItemKey.class).toStack(1));
            player.getInventory().setItem(2, Hub.items.named("ae2_gvt:twin_star_pattern_terminal").handle(AEItemKey.class).toStack(1));
            player.inventoryMenu.broadcastChanges();
        });
    }

    /** Takes it onto the mouse, or puts back what is there. */
    private static void pick(Minecraft mc, String id) {
        for (var slot : mc.player.containerMenu.slots)
            if (id == null ? slot.container == mc.player.getInventory() && !slot.hasItem() : slot.getItem().is(Hub.items.named(id).handle(AEItemKey.class).getItem())) {
                //? if >=26.1 {
                /*mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot.index, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player);
                *///?} else {
                mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot.index, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
                //?}
                return;
            }
    }

    /** A click on the screen, from its lower left corner. */
    private static void press(Minecraft mc, int x, int up) {
        var screen = (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) screen(mc);
        //? if >=26.1 {
        /*double left = screen.getLeftPos() + x, top = screen.getTopPos() + screen.getImageHeight() + up;
        System.out.println("look: pressed " + screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(left, top, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false));
        *///?} else {
        System.out.println("look: pressed " + screen.mouseClicked(screen.getGuiLeft() + x, screen.getGuiTop() + screen.getYSize() + up, 0));
        //?}
    }

    private static void command(Minecraft mc, String words) {
        mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().getCommands().performPrefixedCommand(mc.getSingleplayerServer().createCommandSourceStack(), words));
    }

    /** The hub's highest block. */
    private static void top(Minecraft mc, com.lumina.bridge.content.Structures.Block block) {
        mc.getSingleplayerServer().execute(() -> com.lumina.lmb.world.Multiblocks.game().place(com.lumina.bridge.modern.Worlds.of(mc.getSingleplayerServer().overworld()),
                com.lumina.bridge.Positions.of(CONTROLLER.above(120)), block));
    }

    private static void move(Minecraft mc, int slot) {
        //? if >=26.1 {
        /*mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player);
        *///?} else {
        mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
        //?}
    }

    /** In the middle of the window, towards the player. */
    private static void wheel(Minecraft mc) {
        double x = mc.getWindow().getGuiScaledWidth() / 2.0, y = mc.getWindow().getGuiScaledHeight() / 2.0;
        //? if >=26.4 {
        /*mc.gui.screen().mouseScrolled(x, y, 0, -1);
        *///?} elif >=1.21 {
        mc.screen.mouseScrolled(x, y, 0, -1);
        //?} else {
        /*mc.screen.mouseScrolled(x, y, -1);
        *///?}
    }

    private static void picture(Minecraft mc, String name) {
        //? if >=26.4 {
        /*Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, said -> { });
        *///?} elif >=26.1 {
        /*Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, said -> { });
        *///?} else {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), said -> { });
        //?}
    }

    private static void click(Minecraft mc, BlockPos at, Direction side) {
        System.out.println("look: " + at + " " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).relative(side, 0.5), side, at, false)));
    }

    private static void stand(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        mc.getSingleplayerServer().execute(() -> stand(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), x, y, z, yaw, pitch));
    }

    private static void stand(ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.connection.teleport(x, y, z, yaw, pitch);
        List<Key> bar = new ArrayList<>();
        bar.add(Hub.items.named("ae2_gvt:twin_star_hub"));
        for (int tier = 0; tier < 4; tier++) {
            bar.add(Hub.craftingUnit(tier));
            bar.add(Hub.computingUnit(tier));
        }
        for (int i = 0; i < 9; i++)
            player.getInventory().setItem(i, bar.get(i).handle(AEItemKey.class).toStack(1));
        player.inventoryMenu.broadcastChanges();
    }
}
