package com.lumina.check;

import java.io.File;

import java.util.Collections;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.hub.TwinStarHub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.legacy.Worlds;
import com.lumina.bridge.port.World;
import com.lumina.lmb.world.Multiblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
//? if >=1.8 {
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
//?} else {
/*import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldSettings.GameType;
*///?}

/** Development only: opens the world the checks left, places a hub and clicks both as a player at the computer does, takes a picture and ends. */
public final class Look {
    private int ticks, late, waited, held;
    private boolean opened;

    static void start() {
        //? if >=1.8 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Look());
        //?} else {
        /*FMLCommonHandler.instance().bus().register(new Look());
        *///?}
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END)
            return;
        if (!opened) {
            if (!(mc.currentScreen instanceof GuiMainMenu) || ++waited < 20)
                return;
            opened = true;
            mc.gameSettings.pauseOnLostFocus = false;
            mc.launchIntegratedServer("world", "world", null);
            return;
        }
        //? if >=1.8 {
        if (mc.world == null || mc.player == null)
            return;
        //?} else {
        /*if (mc.theWorld == null || mc.thePlayer == null)
            return;
        *///?}
        if (mc.inGameHasFocus)
            mc.setIngameNotInFocus();
        // what comes next is done in the screen: once the server has opened it
        if ((ticks == 129 || ticks == 154 || ticks == 267) && !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer) && ++held < 400)
            return;
        // LOOK=effects: only the hub as a whole and what it draws
        if ("effects".equals(System.getenv("LOOK")) && (ticks == 60 || ticks == 1300))
            ticks = ticks == 60 ? 289 : 1900;
        // LOOK=screens: the pattern graph and the machine access interface
        if ("screens".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 2200;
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
        // LOOK=extras: the button in the video settings, and where it leads
        if ("extras".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 14000;
        // LOOK=items: everything of ours in the slots of a pack, and a block that has a front in the hand
        if ("items".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 13000;
        if (ticks >= 13000 && ticks < 14000) {
            items(mc);
            return;
        }
        // LOOK=orders: something picked at a terminal of AE2's, on a network with a hub
        if ("orders".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 15000;
        // LOOK=beside: the three tabs, a controller put into the air, where parts go, and what is added to AE2's screens
        if ("beside".equals(System.getenv("LOOK")) && ticks == 60)
            ticks = 16000;
        // LOOK=theory: the test hub full of patterns, what the developers' commands say, the whole theory, and the test storage
        if ("theory".equals(System.getenv("LOOK")) && ticks >= 60) {
            if (theory == null)
                theory = new ShownTheory(new TheoryGame(mc));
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
        if (ticks > 2200) {
            screens(mc);
            return;
        }
        switch (++ticks) {
            case 20:
            case 60:
                stand(mc, 6.5, 101.4, 8.5, 0, 12);
                break;
            case 100:
                click(mc, 4, 102, 12, 1);       // the hub in the hand, into the air
                break;
            case 120:
                click(mc, 4, 102, 12, 2);
                break;
            case 130:       // the screen of the new one: a unit of each kind by shift-click, from the hotbar
                move(mc, 38 + 27 + 1);
                break;
            case 135:
                move(mc, 38 + 27 + 2);
                break;
            case 145:
                picture(mc, "look.png");
                break;
            case 147:
                close(mc);
                break;
            case 148:       // the other one with so many patterns that they have to be scrolled
                //? if >=1.8 {
                mc.getIntegratedServer().addScheduledTask(() -> fill(Worlds.of(mc.getIntegratedServer().getWorld(0))));
                //?} else {
                /*fill(Worlds.of(mc.getIntegratedServer().worldServerForDimension(0)));
                *///?}
                break;
            case 150:
                click(mc, 8, 101, 12, 2);
                break;
            case 155:
            case 156:
            case 157:
                wheel(mc);
                break;
            case 166:
                picture(mc, "screen.png");
                break;
            case 168:
                close(mc);
                break;
            case 170:       // the hub on its network, from where its controller looks
                stand(mc, 402, 11.4, 404.5, 180, 12);
                break;
            case 260:
                click(mc, 400, 10, 400, 3);
                break;
            case 275:
                close(mc);
                break;
            case 280:
                picture(mc, "network.png");
                break;
            case 290:       // and all of it
                stand(mc, 400, 85, 560, 180, 8);
                break;
            case 1300:
                picture(mc, "structure.png");
                break;
            case 1310:      // near to where its rings pass, formed and, with one block of it gone, not
                stand(mc, 401, 54, 468, 180, 30);
                break;
            case 1500:
                picture(mc, "formed.png");
                break;
            case 1502:
                top(mc, Structures.Block.AIR);
                break;
            case 1650:
                picture(mc, "unformed.png");
                break;
            case 1652:
                top(mc, new Structures.Block("ae2_gvt:hub_pillar", null, Structures.Half.WHOLE));
                break;
            case 1800:
                picture(mc, "again.png");
                break;
            case 1802:      // what shines at night
                time(mc, 18000);
                break;
            case 1870:
                picture(mc, "night.png");
                break;
            case 1902:      // between its rings, both holes in sight: by day, by night, and switched off
                time(mc, 6000);
                stand(mc, 400, 71, 455, 180, 0);
                break;
            case 2000:
                picture(mc, "effect.png");
                break;
            case 2002:
                time(mc, 18000);
                break;
            case 2050:
                picture(mc, "effect-night.png");
                break;
            case 2052:
                stand(mc, 372, 72, 412, 180, 10);
                break;
            case 2110:
                picture(mc, "hole.png");
                break;
            case 2112:
                com.lumina.ae2_gvt.Options.effects(false);
                break;
            case 2120:
                picture(mc, "off.png");
                break;
            case 2122:
                com.lumina.ae2_gvt.Options.effects(true);
                break;
            case 2140:
                mc.shutdown();
                break;
            default:
        }
    }

    private PageHand hand;

    private static void dress(EntityPlayerMP player) {
        com.lumina.bridge.key.Key[] pieces = ShownWear.pieces();
        for (int i = 0; i < pieces.length; i++) {
            net.minecraft.item.ItemStack stack = pieces[i].handle(Keys.ItemHandle.class).toStack(1);
            //? if >=1.8 {
            player.inventory.armorInventory.set(3 - i, stack);
            //?} else {
            /*player.inventory.armorInventory[3 - i] = stack;
            *///?}
        }
        for (int slot = 0; slot < 9; slot++)
            player.inventory.setInventorySlotContents(slot, Hub.items.named("ae2_gvt:gravity_wave_detector").handle(Keys.ItemHandle.class).toStack(1));
        player.inventory.setInventorySlotContents(9, Hub.items.named("ae2_gvt:armor_module_night_vision").handle(Keys.ItemHandle.class).toStack(1));
        player.inventory.setInventorySlotContents(10, Hub.items.named("ae2_gvt:armor_module_strength").handle(Keys.ItemHandle.class).toStack(1));
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void fly(Minecraft mc, boolean flies) {
        //? if >=1.8 {
        mc.player.capabilities.isFlying = flies;
        //?} else {
        /*mc.thePlayer.capabilities.isFlying = flies;
        *///?}
    }

    private void wear(Minecraft mc) {
        switch (++ticks) {
            case 9001:
                onServer(mc, () -> dress(onServer(mc)));
                break;
            case 9020:
                onServer(mc, () -> dress(onServer(mc)));
                break;
            case 9002:
                stand(mc, 60.5, 102, 113.5, 180, 0);
                break;
            case 9040:
                mc.gameSettings.thirdPersonView = 2;
                break;
            case 9060:
                picture(mc, "wear.png");
                break;
            case 9061:
                fly(mc, true);
                break;
            case 9062:
                stand(mc, 60.5, 106, 113.5, 180, 0);
                break;
            case 9100:
                picture(mc, "wear-fly.png");
                break;
            case 9101:
                fly(mc, false);
                break;
            case 9102:
                mc.gameSettings.thirdPersonView = 0;
                break;
            case 9103:
                stand(mc, 61.5, 102, 115.5, 0, 20);
                break;
            case 9135:
                picture(mc, "wear-quantum.png");
                break;
            case 9136:
                click(mc, 61, 101, 120, 2);
                break;
            case 9165:
                picture(mc, "wear-quantum-screen.png");
                break;
            case 9166:
                close(mc);
                break;
            case 9170:
                net.minecraft.client.settings.KeyBinding.onTick(org.lwjgl.input.Keyboard.KEY_M);
                break;
            case 9200:
                picture(mc, "wear-modules.png");
                break;
            case 9201:
                close(mc);
                break;
            case 9202:
                stand(mc, 61.5, 102, 145.5, 0, 20);
                break;
            case 9204:
                click(mc, 61, 101, 150, 2);
                break;
            case 9240:
                picture(mc, "wear-slave-screen.png");
                break;
            case 9250:
                mc.shutdown();
                break;
            default:
        }
    }

    private static void viewed(String page) {
        for (String each : new String[]{"com.lumina.bridge.legacy.JeiPages", "com.lumina.bridge.legacy.NEILuminaConfig"})
            try {
                Class.forName(each).getMethod("show", String.class).invoke(null, page);
                return;
            } catch (ReflectiveOperationException | LinkageError other) {
                System.out.println("look: " + each + " " + (other.getCause() == null ? other : other.getCause()));
            }
    }

    private void viewer(Minecraft mc) {
        switch (++ticks) {
            case 10001:
                stand(mc, 60.5, 102, 113.5, 180, 0);
                break;
            case 10100:
                viewed("gravity_processing");
                break;
            case 10130:
                picture(mc, "viewer-gravity_processing.png");
                break;
            case 10140:
                viewed("fusion");
                break;
            case 10170:
                picture(mc, "viewer-fusion.png");
                break;
            case 10180:
                viewed("graviton_collider");
                break;
            case 10210:
                picture(mc, "viewer-graviton_collider.png");
                break;
            case 10220:
                viewed("space_mining");
                break;
            case 10250:
                picture(mc, "viewer-space_mining.png");
                break;
            case 10260:
                viewed("world_interaction");
                break;
            case 10290:
                picture(mc, "viewer-world_interaction.png");
                break;
            case 10300:
                viewed("structures");
                break;
            case 10340:
                picture(mc, "viewer-structures.png");
                break;
            case 10350:
                mc.shutdown();
                break;
            default:
        }
    }

    private ShownTheory theory;

    //? if <1.8 {
    /*private static java.util.Queue<Runnable> waiting;

    public static final class ServerSide {
        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void tick(cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent event) {
            for (Runnable next = waiting.poll(); next != null; next = waiting.poll())
                next.run();
        }
    }
    *///?}

    private static final class TheoryGame implements ShownTheory.Game {
        private final Minecraft mc;

        TheoryGame(Minecraft mc) {
            this.mc = mc;
        }

        //? if >=1.8 {
        private net.minecraft.world.WorldServer level() {
            return mc.getIntegratedServer().getWorld(0);
        }

        private EntityPlayerMP player() {
            return mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
        }

        @Override
        public void onServer(Runnable run) {
            mc.getIntegratedServer().addScheduledTask(run);
        }

        @Override
        public void command(String line) {
            mc.player.sendChatMessage(line);
        }

        @Override
        public void allow() {
            mc.getIntegratedServer().getPlayerList().setCommandsAllowedForAll(true);
        }

        private void destroy(com.lumina.bridge.Pos at) {
            level().destroyBlock(new BlockPos(at.x(), at.y(), at.z()), true);
        }

        private static ItemStack stack(net.minecraft.entity.item.EntityItem of) {
            return of.getItem();
        }

        private static net.minecraft.util.math.AxisAlignedBB around(com.lumina.bridge.Pos at) {
            return new net.minecraft.util.math.AxisAlignedBB(new BlockPos(at.x(), at.y(), at.z())).grow(2);
        }
        //?} else {
        /*private net.minecraft.world.WorldServer level() {
            return mc.getIntegratedServer().worldServerForDimension(0);
        }

        private EntityPlayerMP player() {
            return (EntityPlayerMP) mc.getIntegratedServer().getConfigurationManager().playerEntityList.get(0);
        }

        @Override
        public void onServer(Runnable run) {
            if (waiting == null) {
                waiting = new java.util.concurrent.ConcurrentLinkedQueue<>();
                cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new ServerSide());
            }
            waiting.add(run);
        }

        @Override
        public void command(String line) {
            mc.thePlayer.sendChatMessage(line);
        }

        @Override
        public void allow() {
            mc.getIntegratedServer().getConfigurationManager().setCommandsAllowedForAll(true);
        }

        private void destroy(com.lumina.bridge.Pos at) {
            level().func_147480_a(at.x(), at.y(), at.z(), true);
        }

        private static ItemStack stack(net.minecraft.entity.item.EntityItem of) {
            return of.getEntityItem();
        }

        private static net.minecraft.util.AxisAlignedBB around(com.lumina.bridge.Pos at) {
            return net.minecraft.util.AxisAlignedBB.getBoundingBox(at.x() - 2, at.y() - 2, at.z() - 2, at.x() + 3, at.y() + 3, at.z() + 3);
        }
        *///?}

        @Override
        public World world() {
            return Look.world(mc);
        }

        @Override
        public void stand(double x, double y, double z) {
            Look.stand(mc, x, y, z, 180, 0);
        }

        @Override
        public void click(com.lumina.bridge.Pos at) {
            Look.click(mc, at.x(), at.y(), at.z(), 3);
        }

        @Override
        public void ask(String what) {
            com.lumina.bridge.legacy.MachineGui.ask(mc.currentScreen, what);
        }

        @Override
        public Object screen() {
            return mc.currentScreen;
        }

        @Override
        public void picture(String name) {
            Look.picture(mc, name);
        }

        @Override
        public void mine(com.lumina.bridge.Pos at) {
            onServer(() -> {
                destroy(at);
                for (Object each : level().getEntitiesWithinAABB(net.minecraft.entity.item.EntityItem.class, around(at))) {
                    net.minecraft.entity.item.EntityItem item = (net.minecraft.entity.item.EntityItem) each;
                    System.out.println("look: fell " + stack(item) + " " + stack(item).getTagCompound());
                    player().inventory.setInventorySlotContents(0, stack(item).copy());
                    item.setDead();
                }
                player().inventoryContainer.detectAndSendChanges();
            });
        }

        @Override
        public OrderCheck.Stage stage() {
            return new OrderStage(level());
        }

        @Override
        public void put(com.lumina.bridge.Pos beside) {
            Look.click(mc, beside.x(), beside.y(), beside.z(), 1);
        }

        @Override
        public void close() {
            Look.close(mc);
        }

        @Override
        public void end() {
            mc.shutdown();
        }
    }

    private void network(Minecraft mc) {
        switch (++ticks) {
            case 11001:
                stand(mc, 402, 11.4, 403.5, 180, 12);
                break;
            case 11150:
                click(mc, 400, 10, 400, 3);
                break;
            case 11172:
                com.lumina.bridge.legacy.MachineGui.ask(mc.currentScreen, "requests");
                break;
            case 11215:
                hand = new PageHand(mc.currentScreen);
                break;
            case 11216:
                picture(mc, "network-finder.png");
                break;
            case 11217:
                hand.click(40, 60);
                break;
            case 11219:
                hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
                break;
            case 11242:
                hand.tab(2);
                break;
            case 11258:
                hand.click(40, 60);
                break;
            case 11272:
                picture(mc, "network-where.png");
                break;
            case 11240:
                picture(mc, "network-places.png");
                break;
            case 11274:
                hand.tab(3);
                break;
            case 11290:
                picture(mc, "network-usage.png");
                break;
            case 11291:
                hand.click(40, 100);
                break;
            case 11302:
                picture(mc, "network-machine.png");
                break;
            case 11303:
                hand.tab(4);
                break;
            case 11320:
                hand.click(40, 60);
                break;
            case 11345:
                picture(mc, "network-theory.png");
                break;
            case 11346:
                hand.tab(5);
                break;
            case 11380:
                picture(mc, "network-requests.png");
                break;
            case 11390:
                mc.shutdown();
                break;
            default:
        }
    }

    private void extras(Minecraft mc) {
        switch (++ticks) {
            case 14001:
                stand(mc, 60.5, 104.5, 51.5, 0, 24);
                break;
            case 14060:
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiVideoSettings(null, mc.gameSettings));
                break;
            case 14080:
                picture(mc, "extras-video.png");
                break;
            case 14081:
                com.lumina.bridge.legacy.VideoButton.press(mc.currentScreen);
                break;
            case 14100:
                picture(mc, "extras-video-page.png");
                break;
            case 14110:
                mc.shutdown();
                break;
            default:
        }
    }

    private void building(Minecraft mc) {
        switch (++ticks) {
            case 12001:
                stand(mc, 60.5, 103, 192.5, 180, 10);
                break;
            case 12020:
                onServer(mc, () -> ShownBuilding.put(world(mc)));
                break;
            case 12060:
                mc.gameSettings.thirdPersonView = 0;
                break;
            case 12064:
                onServer(mc, () -> ShownBuilding.show(world(mc), com.lumina.bridge.legacy.MachineGui.player(onServer(mc)), com.lumina.bridge.Pos.of(60, 102, 180)));
                break;
            case 12090:
                picture(mc, "building.png");
                break;
            case 12091:
                onServer(mc, () -> ShownBuilding.show(world(mc), com.lumina.bridge.legacy.MachineGui.player(onServer(mc)), com.lumina.bridge.Pos.of(60, 102, 180)));
                break;
            case 12110:
                picture(mc, "building-layer.png");
                break;
            case 12111:
                onServer(mc, () -> ShownBuilding.put(world(mc)));
                break;
            case 12112:
                stand(mc, 300.5, 170, 470.5, 180, 20);
                break;
            case 12160:
                onServer(mc, () -> ShownBuilding.show(world(mc), com.lumina.bridge.legacy.MachineGui.player(onServer(mc)), com.lumina.bridge.Pos.of(300, 150, 300)));
                break;
            case 12220:
                picture(mc, "building-hub.png");
                break;
            case 12221:
                onServer(mc, () -> ShownBuilding.page(com.lumina.bridge.legacy.MachineGui.player(onServer(mc))));
                break;
            case 12250:
                picture(mc, "building-page.png");
                break;
            case 12260:
                mc.shutdown();
                break;
            default:
        }
    }

    private void elevator(Minecraft mc) {
        //? if <1.8 {
        /*if ((ticks == 8128 || ticks == 8188) && ++held % 500 != 0)       // it takes its time to draw so much
            return;
        *///?}
        switch (++ticks) {
            case 8001:
                stand(mc, 175.5, 150, 375.5, 135, 2);
                break;
            case 8130:
                picture(mc, "elevator.png");
                break;
            case 8131:
                stand(mc, 100.5, 96, 350.5, 180, 8);
                break;
            case 8190:
                picture(mc, "elevator-foot.png");
                break;
            case 8191:
                stand(mc, 100.5, 87.2, 308.6, 180, 6);
                break;
            case 8200:
                onServer(mc, () -> ShownElevator.start(world(mc), stage(mc)));
                break;
            case 8215:
                picture(mc, "elevator-core.png");
                break;
            case 8216:
                click(mc, 100, 86, 304, 3);
                break;
            case 8245:
                picture(mc, "elevator-screen.png");
                break;
            case 8246:
                close(mc);
                break;
            case 8250:
                click(mc, 98, 86, 304, 3);
                break;
            case 8275:
                picture(mc, "elevator-stock.png");
                break;
            case 8276:
                close(mc);
                break;
            case 8277:
                time(mc, 18000);
                break;
            case 8278:
                stand(mc, 150.5, 100, 350.5, 135, -20);
                break;
            case 8350:
                picture(mc, "elevator-night.png");
                break;
            case 8360:
                mc.shutdown();
                break;
            default:
        }
    }

    private void gravitons(Minecraft mc) {
        switch (++ticks) {
            case 7001:
                stand(mc, 84.6, 103.2, 44.8, 150, 8);
                break;
            case 7070:
                picture(mc, "graviton-tower.png");
                break;
            case 7071:
                stand(mc, 82.5, 101.0, 42.6, 180, 18);
                break;
            case 7100:
                picture(mc, "graviton-core.png");
                break;
            case 7101:
                stand(mc, 110.5, 112, 75.5, 180, 42);
                break;
            case 7210:
                onServer(mc, () -> ShownGravitons.start(world(mc), stage(mc)));
                break;
            case 7250:
                picture(mc, "graviton-ring.png");
                break;
            case 7251:
                stand(mc, 114.5, 105.2, 57.2, 40, 28);
                break;
            case 7280:
                onServer(mc, () -> ShownGravitons.empty(world(mc)));
                break;
            case 7283:
                picture(mc, "graviton-middle.png");
                break;
            case 7284:
                stand(mc, 110.5, 102.4, 71.0, 180, 8);
                break;
            case 7310:
                click(mc, 110, 102, 67, 3);
                break;
            case 7335:
                onServer(mc, () -> ShownGravitons.empty(world(mc)));
                break;
            case 7350:
                picture(mc, "graviton-screen.png");
                break;
            case 7351:
                close(mc);
                break;
            case 7352:
                time(mc, 18000);
                break;
            case 7353:
                stand(mc, 118.5, 107, 71.5, 135, 24);
                break;
            case 7380:
                onServer(mc, () -> ShownGravitons.empty(world(mc)));
                break;
            case 7420:
                picture(mc, "graviton-night.png");
                break;
            case 7430:
                mc.shutdown();
                break;
            default:
        }
    }

    private void power(Minecraft mc) {
        switch (++ticks) {
            case 6001:
                stand(mc, 53.5, 102.9, 24.6, 180, 12);
                break;
            case 6040:
                onServer(mc, () -> ShownPower.start(world(mc), stage(mc)));
                break;
            case 6100:
                picture(mc, "power.png");
                break;
            case 6101:
                click(mc, 51, 101, 20, 3);
                break;
            case 6130:
                picture(mc, "power-screen.png");
                break;
            case 6131:
                close(mc);
                break;
            case 6132:
                click(mc, 54, 101, 20, 3);
                break;
            case 6160:
                picture(mc, "power-plain.png");
                break;
            case 6161:
                close(mc);
                break;
            case 6162:
                stand(mc, 200.5, 125, 275, 180, 0);
                break;
            case 6400:
                picture(mc, "fusion.png");
                break;
            case 6401:
                stand(mc, 214.5, 136, 222.5, 147, 8);
                break;
            case 6430:
                onServer(mc, () -> ShownPower.heat(world(mc), 9000));
                break;
            case 6540:
                picture(mc, "fusion-star.png");
                break;
            case 6541:
                stand(mc, 204.5, 107.2, 209.5, 155, 20);
                break;
            case 6575:
                picture(mc, "fusion-near.png");
                break;
            case 6576:
                stand(mc, 200.5, 105.2, 203.6, 180, 8);
                break;
            case 6590:
                click(mc, 200, 104, 200, 3);
                break;
            case 6620:
                picture(mc, "fusion-screen.png");
                break;
            case 6621:
                com.lumina.bridge.legacy.MachineGui.ask(mc.currentScreen, "open");
                break;
            case 6650:
                picture(mc, "fusion-target.png");
                break;
            case 6652:
                close(mc);
                break;
            case 6653:
                onServer(mc, () -> ShownPower.heat(world(mc), 200_000));
                break;
            case 6654:
                stand(mc, 200.5, 125, 255, 180, 0);
                break;
            case 6655:
                time(mc, 18000);
                break;
            case 6780:
                picture(mc, "fusion-night.png");
                break;
            case 6790:
                mc.shutdown();
                break;
            default:
        }
    }

    private void factories(Minecraft mc) {
        switch (++ticks) {
            case 5001:
                stand(mc, 43.6, 103.6, 57.0, 152, 14);
                break;
            case 5060:
                onServer(mc, () -> ShownFactories.start(world(mc), stage(mc)));
                break;
            case 5130:
                picture(mc, "factory.png");
                break;
            case 5131:
                stand(mc, 41.4, 101.9, 54.6, 158, 8);
                break;
            case 5165:
                picture(mc, "factory-near.png");
                break;
            case 5166:
                stand(mc, 36.6, 103.4, 47.4, -37, 14);
                break;
            case 5200:
                picture(mc, "factory-back.png");
                break;
            case 5201:
                stand(mc, 26.5, 101.6, 43.4, 180, 20);
                break;
            case 5230:
                picture(mc, "factory-small.png");
                break;
            case 5231:
                click(mc, 26, 101, 40, 3);
                break;
            case 5262:
                picture(mc, "factory-screen.png");
                break;
            case 5263:
                close(mc);
                break;
            case 5264:
                stand(mc, 40.5, 102.2, 55.2, 180, 14);
                break;
            case 5290:
                click(mc, 40, 101, 52, 3);
                break;
            case 5325:
                picture(mc, "factory-large-screen.png");
                break;
            case 5326:
                close(mc);
                break;
            case 5327:
                stand(mc, 40.5, 106.5, 53.6, 180, 70);
                break;
            case 5350:
                click(mc, 40, 104, 51, 1);
                break;
            case 5385:
                picture(mc, "factory-stock-screen.png");
                break;
            case 5386:
                close(mc);
                break;
            case 5387:
                stand(mc, 38.2, 102.6, 47.2, -37, 20);
                break;
            case 5415:
                click(mc, 40, 101, 50, 2);
                break;
            case 5450:
                picture(mc, "factory-pattern-screen.png");
                break;
            case 5460:
                mc.shutdown();
                break;
            default:
                break;
        }
    }

    private static OrderStage stage(Minecraft mc) {
        //? if >=1.8 {
        return new OrderStage(mc.getIntegratedServer().getWorld(0));
        //?} else {
        /*return new OrderStage(mc.getIntegratedServer().worldServerForDimension(0));
        *///?}
    }

    private void holes(Minecraft mc) {
        switch (++ticks) {
            case 4001:
                stand(mc, 60.5, 104, 80.5, 0, 0);
                break;
            case 4060:
                onServer(mc, () -> ShownHoles.holes(world(mc)));
                break;
            case 4180:
                picture(mc, "holes.png");
                break;
            case 4181:
                stand(mc, 63.5, 104, 83.5, 0, 0);
                break;
            case 4210:
                picture(mc, "holes-near.png");
                break;
            case 4211:
                stand(mc, 60.5, 104, 80.5, 0, 0);
                break;
            case 4230:
                onServer(mc, () -> ShownHoles.bang(world(mc), 48));
                break;
            case 4233:
                picture(mc, "holes-wave.png");
                break;
            case 4300:
                onServer(mc, () -> ShownHoles.bang(world(mc), 160));
                break;
            case 4308:
                picture(mc, "holes-flash.png");
                break;
            case 4360:
                onServer(mc, () -> ShownHoles.tear(world(mc)));
                break;
            case 4420:
                picture(mc, "tear.png");
                break;
            case 4421:
                stand(mc, 60.5, 104, 90.5, 0, 0);
                break;
            case 4700:
                picture(mc, "starfield.png");
                break;
            case 4701:
                //? if >=1.8 {
                mc.player.rotationYaw = 135;
                mc.player.rotationPitch = -35;
                //?} else {
                /*mc.thePlayer.rotationYaw = 135;
                mc.thePlayer.rotationPitch = -35;
                *///?}
                break;
            case 4740:
                picture(mc, "starfield-up.png");
                break;
            case 4750:
                mc.shutdown();
                break;
            default:
        }
    }

    private void orders(Minecraft mc) {
        // a busy computer is slower than the steps here
        boolean planned = ticks == 15229 || ticks == 15384;
        if ((planned || ticks == 15164 || ticks == 15334) && !PageHand.isOrder(mc.currentScreen, planned) && ++late < 600)
            return;
        switch (++ticks) {
            case 15001:
                stand(mc, 402, 11.4, 403.5, 180, 12);
                break;
            case 15150:
            case 15320:
                served(mc, () -> pick(onServer(mc)));
                break;
            case 15165:
            case 15335:
                hand = new PageHand(mc.currentScreen);
                break;
            case 15170:
                picture(mc, "orders-page.png");
                break;
            case 15171:
                hand.type("9999");
                break;
            case 15185:
            case 15345:
                hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
                break;
            case 15230:
                picture(mc, "orders-missing.png");
                break;
            case 15231:
                hand.plan(20, 92);
                break;
            case 15245:
                picture(mc, "orders-trace.png");
                break;
            case 15246:
                hand.press("plan", 1);
                break;
            case 15260:
                picture(mc, "orders-graph.png");
                break;
            case 15261:
                hand.escape();
                break;
            case 15273:
                hand.press("plan", 5);
                break;
            case 15286:
                hand.press("order", 14);      // AE2's own after all
                break;
            case 15300:
                picture(mc, "orders-original.png");
                break;
            case 15385:
                picture(mc, "orders-plan.png");
                break;
            case 15386:
                hand.press("plan", 2);      // started: back at the terminal
                break;
            case 15410:
                picture(mc, "orders-started.png");
                break;
            case 15420:
                mc.shutdown();
                break;
            default:
        }
    }

    private static void hold(Minecraft mc, String id) {
        onServer(mc, () -> {
            EntityPlayerMP player = onServer(mc);
            for (int i = 0; i < 9; i++)
                player.inventory.setInventorySlotContents(i, Hub.items.named(id).handle(Keys.ItemHandle.class).toStack(1));
            player.inventoryContainer.detectAndSendChanges();
        });
    }

    private static void open(Minecraft mc, appeng.core.sync.GuiBridge screen) {
        served(mc, () -> {
            EntityPlayerMP player = onServer(mc);
            // without a cell in it a chest is no terminal
            ItemStack cell = Hub.items.named("ae2_gvt:fe_storage_cell_64k").handle(Keys.ItemHandle.class).toStack(1);
            //? if >=1.8 {
            net.minecraftforge.items.IItemHandlerModifiable in = (net.minecraftforge.items.IItemHandlerModifiable) ((appeng.tile.storage.TileChest) player.world.getTileEntity(new BlockPos(401, 10, 401))).getInternalInventory();
            if (in.getStackInSlot(1).isEmpty())
                in.setStackInSlot(1, cell);
            appeng.util.Platform.openGUI(player, player.world.getTileEntity(new BlockPos(401, 10, 401)), appeng.api.util.AEPartLocation.UP, screen);
            //?} else {
            /*net.minecraft.inventory.IInventory in = (net.minecraft.inventory.IInventory) player.worldObj.getTileEntity(401, 10, 401);
            if (in.getStackInSlot(1) == null)
                in.setInventorySlotContents(1, cell);
            appeng.util.Platform.openGUI(player, player.worldObj.getTileEntity(401, 10, 401), net.minecraftforge.common.util.ForgeDirection.UP, screen);
            *///?}
        });
    }

    /** As a click on the tab does. */
    private static void tab(Minecraft mc, String name) {
        try {
            for (java.lang.reflect.Method method : net.minecraft.client.gui.inventory.GuiContainerCreative.class.getDeclaredMethods())
                if (method.getParameterCount() == 1 && method.getParameterTypes()[0] == net.minecraft.creativetab.CreativeTabs.class && method.getReturnType() == void.class
                        && !java.lang.reflect.Modifier.isStatic(method.getModifiers())) {
                    method.setAccessible(true);
                    //? if >=1.8 {
                    net.minecraft.creativetab.CreativeTabs[] all = net.minecraft.creativetab.CreativeTabs.CREATIVE_TAB_ARRAY;
                    //?} else {
                    /*net.minecraft.creativetab.CreativeTabs[] all = net.minecraft.creativetab.CreativeTabs.creativeTabArray;
                    *///?}
                    // the game goes back to the first of the page it is on
                    java.lang.reflect.Field page = net.minecraft.client.gui.inventory.GuiContainerCreative.class.getDeclaredField("tabPage");
                    page.setAccessible(true);
                    page.setInt(null, 1);
                    for (net.minecraft.creativetab.CreativeTabs tab : all)
                        if (tab != null && tab.getTabLabel().equals(name)) {
                            method.invoke(mc.currentScreen, tab);
                            //? if >=1.8 {
                            net.minecraft.util.NonNullList<ItemStack> in = net.minecraft.util.NonNullList.create();
                            tab.displayAllRelevantItems(in);
                            //?} else {
                            /*java.util.List<ItemStack> in = new java.util.ArrayList<>();
                            tab.displayAllReleventItems(in);
                            *///?}
                            System.out.println("look: tab " + name + " has " + in.size() + ": " + in.stream().map(ItemStack::getDisplayName).collect(java.util.stream.Collectors.toList()));
                        }
                    return;
                }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void into(Minecraft mc) {
        //? if >=1.8 {
        System.out.println("look: into the air " + mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND));
        //?} else {
        /*System.out.println("look: into the air " + mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.getCurrentEquippedItem()));
        *///?}
    }

    private static void mouse(Minecraft mc, int x, int y) {
        int scale = mc.displayWidth / mc.currentScreen.width;
        org.lwjgl.input.Mouse.setCursorPosition(x * scale, mc.displayHeight - 1 - y * scale);
    }

    private void beside(Minecraft mc) {
        // the chunks of the hub come in one by one
        if (ticks == 16199 && (engine(mc) == null || !engine(mc).hasHub()) && ++late < 900)
            return;
        Pos air = Pos.of(700, 151, 704);
        switch (++ticks) {
            case 16001:
                stand(mc, 700.5, 150, 700.5, 0, 0);
                break;
            case 16060:
                //? if >=1.8 {
                mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiContainerCreative(mc.player));
                //?} else {
                /*mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiContainerCreative(mc.thePlayer));
                *///?}
                break;
            case 16065:
                tab(mc, "ae2_gvt");
                break;
            case 16070:
                picture(mc, "beside-tab.png");
                break;
            case 16071:
                tab(mc, "ae2_gvt.building_blocks");
                break;
            case 16076:
                picture(mc, "beside-tab-building.png");
                break;
            case 16077:
                tab(mc, "lumina_multiblock");
                break;
            case 16082:
                picture(mc, "beside-tab-multiblock.png");
                break;
            case 16083:
                close(mc);
                break;
            case 16084:
                hold(mc, ShownBeside.PUT);
                break;
            case 16100:
                picture(mc, "beside-height.png");
                break;
            case 16101:
                into(mc);
                break;
            case 16112:
                System.out.println("look: there is " + world(mc).machine(air));
                hold(mc, ShownBeside.PART);
                break;
            case 16135:
                picture(mc, "beside-places.png");
                break;
            case 16136:
                onServer(mc, () -> com.lumina.lmb.world.Multiblocks.game().erase(world(mc), air));
                break;
            case 16137:
                hold(mc, ShownBeside.TALL);
                break;
            case 16155:
                picture(mc, "beside-tall.png");
                break;
            case 16156:
                stand(mc, 402, 11.4, 403.5, 180, 12);
                break;
            case 16200:
                open(mc, appeng.core.sync.GuiBridge.GUI_ME);
                break;
            case 16225:
                picture(mc, "beside-terminal.png");
                break;
            case 16226:
            case 16231:
                com.lumina.bridge.screen.Beside.Line.all.numbers();
                break;
            case 16230:
                picture(mc, "beside-numbers.png");
                break;
            case 16232:
                ShownBeside.button(com.lumina.bridge.legacy.BesideScreen.over(mc.currentScreen));
                break;
            case 16260:
                picture(mc, "beside-network.png");
                break;
            case 16261:
                new PageHand(mc.currentScreen).tab(0);
                break;
            case 16285:
                picture(mc, "beside-back.png");
                break;
            case 16190:         // the chest needs a moment with a new cell
                open(mc, appeng.core.sync.GuiBridge.GUI_ME);
                break;
            case 16286:
                onServer(mc, () -> ShownBeside.plan(engine(mc)));
                break;
            case 16310:
                onServer(mc, () -> ShownBeside.start(engine(mc), onServer(mc).getUniqueID()));
                break;
            case 16312:
                open(mc, appeng.core.sync.GuiBridge.GUI_CRAFTING_STATUS);
                break;
            case 16360:
                mouse(mc, com.lumina.bridge.legacy.BesideScreen.over(mc.currentScreen).left() + 30, com.lumina.bridge.legacy.BesideScreen.over(mc.currentScreen).top() + 30);
                break;
            case 16370:
                picture(mc, "beside-status.png");
                break;
            case 16371:
                System.out.println("look: under the mouse " + com.lumina.bridge.legacy.BesideScreen.over(mc.currentScreen).under(0, 0));
                ShownBeside.twice(com.lumina.bridge.legacy.BesideScreen.over(mc.currentScreen), 0, 0);
                break;
            case 16380:
                close(mc);
                break;
            case 16390:
                picture(mc, "beside-sites.png");
                break;
            case 16391:
                onServer(mc, () -> ShownBeside.cancel(engine(mc)));
                break;
            case 16400:
                mc.shutdown();
                break;
            default:
        }
    }

    /** As AE2 does when a player picks something that can be made. */
    private static void pick(EntityPlayerMP player) {
        //? if >=1.8 {
        appeng.util.Platform.openGUI(player, player.world.getTileEntity(new BlockPos(401, 10, 401)), appeng.api.util.AEPartLocation.UP, appeng.core.sync.GuiBridge.GUI_CRAFTING_AMOUNT);
        appeng.container.implementations.ContainerCraftAmount open = (appeng.container.implementations.ContainerCraftAmount) player.openContainer;
        open.setItemToCraft(appeng.api.AEApi.instance().storage().getStorageChannel(appeng.api.storage.channels.IItemStorageChannel.class).createStack(GameCheck.stack("minecraft:stick", 0)));
        //?} else {
        /*net.minecraft.tileentity.TileEntity chest = player.worldObj.getTileEntity(401, 10, 401);
        appeng.util.Platform.openGUI(player, chest, net.minecraftforge.common.util.ForgeDirection.UP, appeng.core.sync.GuiBridge.GUI_CRAFTING_AMOUNT, 0);
        appeng.container.implementations.ContainerCraftAmount open = (appeng.container.implementations.ContainerCraftAmount) player.openContainer;
        open.setPrimaryGui(new appeng.container.PrimaryGui(appeng.core.sync.GuiBridge.GUI_ME, new ItemStack(net.minecraft.init.Blocks.chest), chest, net.minecraftforge.common.util.ForgeDirection.UP));
        open.setItemToCraft(appeng.api.AEApi.instance().storage().createItemStack(GameCheck.stack("minecraft:stick", 0)));
        *///?}
    }

    private static final int PACK = 36, PAGE = 40;

    //? if >=1.8 {
    private static final ItemStack NONE = ItemStack.EMPTY;
    //?} else {
    /*private static final ItemStack NONE = null;
    *///?}

    private void items(Minecraft mc) {
        java.util.List<ItemStack> all = new java.util.ArrayList<>();
        //? if >=1.8 {
        for (Item item : Item.REGISTRY)
            if (item.getRegistryName().getNamespace().equals(com.lumina.bridge.ModId.ID))
                all.add(new ItemStack(item));
        //?} else {
        /*for (Object item : Item.itemRegistry)
            if (Item.itemRegistry.getNameForObject(item).startsWith(com.lumina.bridge.ModId.ID + ":"))
                all.add(new ItemStack((Item) item));
        *///?}
        int pages = (all.size() + PACK - 1) / PACK, at = ++ticks - 13001, page = at / PAGE;
        if (at == 0) {
            stand(mc, 60.5, 104.5, 51.5, 0, 24);
            for (int i = 0; i < all.size(); i++)
                System.out.println("look: item " + i / PACK + "/" + i % PACK + " " + Keys.of(all.get(i)).id());
        }
        if (page < pages && at % PAGE == 1)
            onServer(mc, () -> {
                EntityPlayerMP player = onServer(mc);
                player.setGameType(GameType.SURVIVAL);
                player.capabilities.disableDamage = true;       // it falls
                for (int i = 0; i < PACK; i++)
                    player.inventory.setInventorySlotContents(i, page * PACK + i < all.size() ? all.get(page * PACK + i) : NONE);
                player.inventoryContainer.detectAndSendChanges();
            });
        if (page < pages && at % PAGE == 20)
            //? if >=1.8 {
            mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.player));
            //?} else {
            /*mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.thePlayer));
            *///?}
        if (page < pages && at % PAGE == 35)
            picture(mc, "items-" + page + ".png");
        if (at == pages * PAGE) {
            mc.displayGuiScreen(null);
            onServer(mc, () -> {
                EntityPlayerMP player = onServer(mc);
                player.inventory.setInventorySlotContents(player.inventory.currentItem, GameCheck.stack("ae2_gvt:fusion_controller", 0));
                player.inventoryContainer.detectAndSendChanges();
            });
        }
        if (at == pages * PAGE + 30)
            picture(mc, "items-hand.png");
        if (at == pages * PAGE + 31)
            mc.gameSettings.thirdPersonView = 2;
        if (at == pages * PAGE + 50)
            picture(mc, "items-other-hand.png");
        if (at == pages * PAGE + 60)
            mc.shutdown();
    }

    private void materials(Minecraft mc) {
        switch (++ticks) {
            case 3001:
                stand(mc, 60.5, 104.5, 51.5, 0, 24);
                break;
            case 3060:
                onServer(mc, () -> ShownMaterials.build(world(mc)));
                break;
            case 3200:
                picture(mc, "materials.png");
                break;
            case 3201:
                stand(mc, 56.5, 102.6, 54, 0, 20);
                break;
            case 3260:
                picture(mc, "materials-near.png");
                break;
            case 3261:
                onServer(mc, () -> {
                    java.util.List<Key> items = ShownMaterials.items();
                    EntityPlayerMP player = onServer(mc);
                    player.setGameType(GameType.SURVIVAL);
                    for (int i = 0; i < 36 && i < items.size(); i++)
                        player.inventory.setInventorySlotContents(i, items.get(i).handle(Keys.ItemHandle.class).toStack(1));
                    player.inventoryContainer.detectAndSendChanges();
                });
                break;
            case 3280:
                //? if >=1.8 {
                mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.player));
                //?} else {
                /*mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.thePlayer));
                *///?}
                break;
            case 3300:
                picture(mc, "materials-items.png");
                break;
            case 3310:
                mc.shutdown();
                break;
            default:
        }
    }

    private static void onServer(Minecraft mc, Runnable does) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(does);
        //?} else {
        /*does.run();
        *///?}
    }

    private static World world(Minecraft mc) {
        //? if >=1.8 {
        return Worlds.of(mc.getIntegratedServer().getWorld(0));
        //?} else {
        /*return Worlds.of(mc.getIntegratedServer().worldServerForDimension(0));
        *///?}
    }

    private static com.lumina.twinstar.network.NetworkEngine engine(Minecraft mc) {
        TwinStarHub hub = (TwinStarHub) world(mc).machine(Pos.of(400, 10, 400));
        return hub == null || hub.node() == null ? null : (com.lumina.twinstar.network.NetworkEngine) hub.node().service();
    }

    private static boolean running(Minecraft mc) {
        return engine(mc) != null && engine(mc).hasHub();
    }

    private static String access(Minecraft mc) {
        com.lumina.ae2_gvt.access.MachineAccess access = (com.lumina.ae2_gvt.access.MachineAccess) world(mc).machine(Pos.of(401, 12, 400));
        StringBuilder out = new StringBuilder();
        for (com.lumina.ae2_gvt.access.MachineAccess.Linked l : access.machines())
            out.append(world(mc).blockVariety(l.getMachinePos())).append(' ').append(engine(mc).look(l));
        for (com.lumina.twinstar.network.NetworkEngine.Seen p : engine(mc).patterns())
            out.append("; ").append(p.pattern().outputs()).append(p.inHub()).append(p.nodes());
        return out.toString();
    }

    private void screens(Minecraft mc) {
        boolean page = mc.currentScreen instanceof com.lumina.bridge.legacy.PageGui, slots = mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer;
        if ((ticks == 2290 && !slots || ticks == 2300 && !page || ticks == 2430 && !slots) && ++held < 400)
            return;
        switch (++ticks) {
            case 2202:
                stand(mc, 402, 11.4, 403.5, 180, 12);
                break;
            case 2279:
                if (!running(mc) && ++held < 1200)
                    ticks--;
                break;
            case 2280:
                click(mc, 400, 10, 400, 3);
                break;
            case 2292:
                picture(mc, "hub.png");
                break;
            case 2294:
                com.lumina.bridge.legacy.MachineGui.ask(mc.currentScreen, "graph");
                break;
            case 2301:
                hand = new PageHand(mc.currentScreen);
                break;
            case 2330:
                picture(mc, "graph-list.png");
                break;
            case 2332:
                hand.type("玻");
                break;
            case 2345:
                picture(mc, "graph-search.png");
                break;
            case 2346:
                hand.click(40, 72);
                break;
            case 2360:
                picture(mc, "graph.png");
                break;
            case 2361:
                hand.click(40, 76);
                break;
            case 2375:
                System.out.println("look: " + hand.said());
                break;
            case 2376:
                hand.chip(1);
                break;
            case 2380:
                hand.type("鐵");
                break;
            case 2390:
                picture(mc, "graph-item.png");
                break;
            case 2391:
                hand.key(com.lumina.bridge.screen.Page.Press.ENTER);
                break;
            case 2405:
                picture(mc, "graph-node.png");
                break;
            case 2406:
            case 2415:
                hand.key(com.lumina.bridge.screen.Page.Press.UNDO);
                break;
            case 2424:
                System.out.println("look: " + hand.said());
                picture(mc, "graph-undone.png");
                break;
            case 2425:
                hand.click(20, 12);
                break;
            case 2431:
                close(mc);
                break;
            case 2440:
                stand(mc, 401.5, 12.4, 402.5, 180, 20);
                break;
            case 2480:
                click(mc, 401, 12, 400, 3);
                break;
            case 2500:
                picture(mc, "access.png");
                break;
            case 2502:
                System.out.println("look: " + access(mc));
                break;
            // our pattern terminal: on its cable, open, with a machine, the way to the graph; and the one to carry
            case 2505:
                close(mc);
                stand(mc, 401.5, 10.4, 403.2, 180, 10);
                break;
            case 2510:
                give(mc);
                break;
            case 2540:
                picture(mc, "terminal-part.png");
                break;
            case 2541:
                part(mc, 3, 400.95);
                break;
            case 2560:
                picture(mc, "terminal.png");
                break;
            case 2561:
                hold(mc, true);
                break;
            case 2563:
                System.out.println("look: held " + onServer(mc).inventory.getItemStack());
                press(mc, 82, -111);
                break;
            case 2564:
                hold(mc, false);
                break;
            case 2575:
                System.out.println("look: " + ((com.lumina.bridge.legacy.TerminalPart) ((appeng.api.parts.IPartHost) onServer(mc).getEntityWorld().getTileEntity(
                        //? if >=1.8 {
                        new BlockPos(401, 11, 400))).getPart(appeng.api.util.AEPartLocation.SOUTH)).kept().raw());
                        //?} else {
                        /*401, 11, 400)).getPart(net.minecraftforge.common.util.ForgeDirection.SOUTH)).kept().raw());
                        *///?}
                picture(mc, "terminal-machine.png");
                break;
            case 2576:
                press(mc, 100, -111);
                break;
            case 2600:
                picture(mc, "terminal-graph.png");
                break;
            case 2601:
                new PageHand(mc.currentScreen).click(20, 12);
                break;
            case 2620:
                System.out.println("look: back " + mc.currentScreen);
                close(mc);
                break;
            case 2625:
                //? if >=1.8 {
                System.out.println("look: carried " + mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND));
                //?} else {
                /*System.out.println("look: carried " + mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.getCurrentEquippedItem()));
                *///?}
                break;
            case 2650:
                picture(mc, "terminal-carried.png");
                break;
            // the interface on the cable, what the linker in the hand shows, its screen as an ME interface, and a machine shown from there
            case 2652:
                close(mc);
                break;
            case 2655:
                stand(mc, 402.9, 10.4, 397.9, 35, 5);
                break;
            case 2657:
                linker(mc);
                break;
            case 2700:
                picture(mc, "marks.png");
                break;
            case 2701:
                part(mc, 2, 400.05);
                break;
            case 2718:
                hold(mc, true);
                break;
            case 2731:
                hold(mc, false);
                break;
            case 2730:
                picture(mc, "access-stock.png");
                break;
            case 2734:
            case 2736:
                press(mc, 16, 38 - 222);
                break;
            case 2739:
                close(mc);
                break;
            case 2760:
                picture(mc, "point.png");
                break;
            // what is to be in stock, and a pattern whose product is a mark
            case 2762:
                stand(mc, 402, 11.4, 403.5, 180, 12);
                break;
            case 2800:
                click(mc, 400, 10, 400, 3);
                break;
            case 2815:
                com.lumina.bridge.legacy.MachineGui.ask(mc.currentScreen, "requests");
                break;
            case 2840:
                hand = new PageHand(mc.currentScreen);
                break;
            case 2841:
                hand.click(60, 66);
                break;
            case 2850:
                picture(mc, "requests.png");
                break;
            case 2851:
                hand.clickRight(20, 12);
                break;
            case 2860:
                picture(mc, "requests-add.png");
                break;
            case 2861:
                hand.escape();
                break;
            case 2862:
                hand.click(20, 12);
                break;
            case 2885:
                System.out.println("look: back " + mc.currentScreen);
                close(mc);
                break;
            case 2886:
                stand(mc, 401.5, 10.4, 403.2, 180, 10);
                break;
            case 2920:
                part(mc, 3, 400.95);
                break;
            case 2940:
                mark(mc);
                break;
            case 2960:
                picture(mc, "terminal-mark.png");
                break;
            case 2970:
                mc.shutdown();
                break;
            default:
        }
    }

    private static void time(Minecraft mc, long time) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(() -> mc.getIntegratedServer().getWorld(0).setWorldTime(time));
        //?} else {
        /*mc.getIntegratedServer().worldServerForDimension(0).setWorldTime(time);
        *///?}
    }

    /** The hub's highest block. */
    private static void top(Minecraft mc, Structures.Block block) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(() -> Multiblocks.game().place(Worlds.of(mc.getIntegratedServer().getWorld(0)), Pos.of(400, 130, 400), block));
        //?} else {
        /*Multiblocks.game().place(Worlds.of(mc.getIntegratedServer().worldServerForDimension(0)), Pos.of(400, 130, 400), block);
        *///?}
    }

    private static void fill(World world) {
        TwinStarHub hub = (TwinStarHub) world.machine(Pos.of(8, 101, 12));
        for (int i = 0; i < 100; i++)
            world.storage().insert(hub.site().pos(), Collections.singletonList(Face.WEST), hub.patterns().get(i % 2), 1);
    }

    private static void move(Minecraft mc, int slot) {
        //? if >=1.8 {
        mc.playerController.windowClick(mc.player.openContainer.windowId, slot, 0, net.minecraft.inventory.ClickType.QUICK_MOVE, mc.player);
        //?} else {
        /*mc.playerController.windowClick(mc.thePlayer.openContainer.windowId, slot, 0, 1, mc.thePlayer);
        *///?}
    }

    /** In the middle of the window, towards the player: as if the mouse had just told of it. */
    private static void wheel(Minecraft mc) {
        try {
            for (Object[] event : new Object[][]{{"event_dwheel", -120}, {"event_x", mc.displayWidth / 2}, {"event_y", mc.displayHeight / 2}, {"eventButton", -1}}) {
                java.lang.reflect.Field field = org.lwjgl.input.Mouse.class.getDeclaredField((String) event[0]);
                field.setAccessible(true);
                field.setInt(null, (Integer) event[1]);
            }
            mc.currentScreen.handleMouseInput();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void close(Minecraft mc) {
        //? if >=1.8 {
        mc.player.closeScreen();
        //?} else {
        /*mc.thePlayer.closeScreen();
        *///?}
    }

    private static void picture(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private static void click(Minecraft mc, int x, int y, int z, int side) {
        //? if >=1.8 {
        System.out.println("look: " + mc.playerController.processRightClickBlock(mc.player, mc.world, new BlockPos(x, y, z), EnumFacing.values()[side],
                new Vec3d(x + 0.5, y + 0.5, z + 0.5), EnumHand.MAIN_HAND));
        //?} else {
        /*System.out.println("look: " + mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, mc.thePlayer.getCurrentEquippedItem(), x, y, z, side,
                Vec3.createVectorHelper(x + 0.5, y + 0.5, z + 0.5)));
        *///?}
    }

    //? if <1.8 {
    /*private static final java.util.Queue<Runnable> NEXT = new java.util.concurrent.ConcurrentLinkedQueue<>();

    @SubscribeEvent
    public void served(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !NEXT.isEmpty())
            NEXT.remove().run();
    }
    *///?}

    /** On the server's own thread: 1.7.10 opens a screen from nowhere else. */
    private static void served(Minecraft mc, Runnable does) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(does);
        //?} else {
        /*NEXT.add(does);
        *///?}
    }

    private static EntityPlayerMP onServer(Minecraft mc) {
        //? if >=1.8 {
        return mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
        //?} else {
        /*return (EntityPlayerMP) mc.getIntegratedServer().getConfigurationManager().playerEntityList.get(0);
        *///?}
    }

    private static void mark(Minecraft mc) {
        Runnable press = () -> ((com.lumina.bridge.legacy.Talks) onServer(mc).openContainer).act(onServer(mc), "mark", 0);
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(press);
        //?} else {
        /*press.run();
        *///?}
    }

    private static void linker(Minecraft mc) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(() -> linker(onServer(mc)));
        //?} else {
        /*linker(onServer(mc));
        *///?}
    }

    private static void linker(EntityPlayerMP player) {
        com.lumina.bridge.port.World world = com.lumina.bridge.legacy.Worlds.of((net.minecraft.world.WorldServer) player.getEntityWorld());
        Key picked = world.actions().click(Pos.of(401, 12, 400), com.lumina.bridge.Face.UP, Hub.items.named("ae2_gvt:machine_link_tool"), false, true, (k, n) -> { });
        Shown.prepare(world, Hub.items.named("minecraft:planks"), Hub.items.named("minecraft:iron_ingot"), Hub.items.named("minecraft:glass"));
        player.inventory.setInventorySlotContents(0, picked.handle(Keys.ItemHandle.class).toStack(1));
        player.inventory.setInventorySlotContents(1, Hub.items.named("ae2_gvt:machine_access_interface").handle(Keys.ItemHandle.class).toStack(1));
        player.inventory.setInventorySlotContents(2, Hub.items.named("ae2_gvt:twin_star_pattern_terminal").handle(Keys.ItemHandle.class).toStack(1));
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void part(Minecraft mc, int side, double z) {
        //? if >=1.8 {
        System.out.println("look: " + mc.playerController.processRightClickBlock(mc.player, mc.world, new BlockPos(401, 11, 400), EnumFacing.values()[side],
                new Vec3d(401.5, 11.5, z), EnumHand.MAIN_HAND));
        //?} else {
        /*System.out.println("look: " + mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, mc.thePlayer.getCurrentEquippedItem(), 401, 11, 400, side,
                Vec3.createVectorHelper(401.5, 11.5, z)));
        *///?}
    }

    /** The mouse in the open screen takes the furnace, or puts it back. */
    private static void hold(Minecraft mc, boolean take) {
        //? if >=1.8 {
        net.minecraft.entity.player.EntityPlayer player = mc.player;
        //?} else {
        /*net.minecraft.entity.player.EntityPlayer player = mc.thePlayer;
        *///?}
        for (Object o : player.openContainer.inventorySlots) {
            net.minecraft.inventory.Slot slot = (net.minecraft.inventory.Slot) o;
            boolean furnace = slot.getHasStack() && slot.getStack().getItem() == net.minecraft.item.Item.getItemFromBlock(FURNACE);
            if (take ? furnace : !slot.getHasStack() && slot.isItemValid(new net.minecraft.item.ItemStack(FURNACE)) && slot.getClass().getSimpleName().startsWith("SlotPlayer")) {
                //? if >=1.8 {
                mc.playerController.windowClick(player.openContainer.windowId, slot.slotNumber, 0, net.minecraft.inventory.ClickType.PICKUP, player);
                //?} else {
                /*mc.playerController.windowClick(player.openContainer.windowId, slot.slotNumber, 0, 0, player);
                *///?}
                return;
            }
        }
        System.out.println("look: nothing to " + (take ? "take" : "put it into"));
    }

    //? if >=1.8 {
    private static final net.minecraft.block.Block FURNACE = net.minecraft.init.Blocks.FURNACE;
    //?} else {
    /*private static final net.minecraft.block.Block FURNACE = net.minecraft.init.Blocks.furnace;
    *///?}

    private static Object part(Object of, Class<?> in, String... names) throws ReflectiveOperationException {
        for (String name : names)
            try {
                java.lang.reflect.Field field = in.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(of);
            } catch (NoSuchFieldException e) {
                // the other name
            }
        throw new NoSuchFieldException(names[0]);
    }

    /** A click on the screen, from its lower left corner. */
    private static void press(Minecraft mc, int x, int up) {
        try {
            Class<?> in = net.minecraft.client.gui.inventory.GuiContainer.class;
            int left = (Integer) part(mc.currentScreen, in, "guiLeft"), top = (Integer) part(mc.currentScreen, in, "guiTop"), height = (Integer) part(mc.currentScreen, in, "ySize");
            java.lang.reflect.Method click = mc.currentScreen.getClass().getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
            click.setAccessible(true);
            click.invoke(mc.currentScreen, left + x, top + height + up, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A furnace to put into the terminal; and in the hand the one to carry, charged, linked to the security station that is on the network now. */
    private static void give(Minecraft mc) {
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(() -> {
            EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
            net.minecraft.world.World world = player.world;
            BlockPos wireless = new BlockPos(403, 11, 400), security = new BlockPos(404, 11, 400);
            // a network without a controller has no more than 8 channels: two that are done make room
            world.setBlockToAir(new BlockPos(402, 11, 400));
            world.setBlockToAir(new BlockPos(401, 10, 401));
            world.setBlockState(wireless, net.minecraft.block.Block.getBlockFromName("appliedenergistics2:wireless_access_point").getDefaultState());
            ((appeng.tile.AEBaseTile) world.getTileEntity(wireless)).setOrientation(EnumFacing.UP, EnumFacing.SOUTH);
            world.setBlockState(security, net.minecraft.block.Block.getBlockFromName("appliedenergistics2:security_station").getDefaultState());
            appeng.tile.misc.TileSecurityStation station = (appeng.tile.misc.TileSecurityStation) world.getTileEntity(security);
            station.setOrientation(EnumFacing.UP, EnumFacing.SOUTH);
            // whoever placed the rest of the network may do all: a card for everybody
            net.minecraft.item.ItemStack card = appeng.api.AEApi.instance().definitions().items().biometricCard().maybeStack(1).get();
            for (appeng.api.config.SecurityPermissions p : appeng.api.config.SecurityPermissions.values())
                ((appeng.api.implementations.items.IBiometricCard) card.getItem()).addPermission(card, p);
            net.minecraft.nbt.NBTTagCompound saved = station.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
            net.minecraft.nbt.NBTTagCompound stored = new net.minecraft.nbt.NBTTagCompound();
            stored.setTag("0", card.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
            saved.setTag("storedItems", stored);
            station.readFromNBT(saved);
            net.minecraft.item.ItemStack terminal = Hub.items.named("ae2_gvt:wireless_twin_star_pattern_terminal").handle(Keys.ItemHandle.class).toStack(1);
            appeng.items.tools.powered.ToolWirelessTerminal item = (appeng.items.tools.powered.ToolWirelessTerminal) terminal.getItem();
            item.injectAEPower(terminal, 1e9, appeng.api.config.Actionable.MODULATE);
            item.setEncryptionKey(terminal, String.valueOf(station.getLocatableSerial()), "");
            player.inventory.setInventorySlotContents(0, terminal);
            player.inventory.setInventorySlotContents(9, new net.minecraft.item.ItemStack(FURNACE));
            player.inventoryContainer.detectAndSendChanges();
        });
        //?} else {
        /*cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new Giving());
        *///?}
    }

    //? if <1.8 {
    /*// on the server's own thread, once
    public static final class Giving {
        private boolean done;

        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void tick(cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent event) {
            if (!done)
                give((EntityPlayerMP) net.minecraft.server.MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0));
            done = true;
        }
    }

    private static void give(EntityPlayerMP player) {
        net.minecraft.world.World world = player.worldObj;
        net.minecraftforge.common.util.ForgeDirection up = net.minecraftforge.common.util.ForgeDirection.UP, south = net.minecraftforge.common.util.ForgeDirection.SOUTH;
        // a network without a controller has no more than 8 channels: two that are done make room
        world.setBlockToAir(402, 11, 400);
        world.setBlockToAir(401, 10, 401);
        world.setBlock(403, 11, 400, net.minecraft.block.Block.getBlockFromName("appliedenergistics2:tile.BlockWireless"));
        ((appeng.tile.AEBaseTile) world.getTileEntity(403, 11, 400)).setOrientation(up, south);
        world.setBlock(404, 11, 400, net.minecraft.block.Block.getBlockFromName("appliedenergistics2:tile.BlockSecurity"));
        appeng.tile.misc.TileSecurity station = (appeng.tile.misc.TileSecurity) world.getTileEntity(404, 11, 400);
        station.setOrientation(up, south);
        // whoever placed the rest of the network may do all: a card for everybody
        net.minecraft.item.ItemStack card = appeng.api.AEApi.instance().definitions().items().biometricCard().maybeStack(1).get();
        for (appeng.api.config.SecurityPermissions p : appeng.api.config.SecurityPermissions.values())
            ((appeng.api.implementations.items.IBiometricCard) card.getItem()).addPermission(card, p);
        net.minecraft.nbt.NBTTagCompound saved = new net.minecraft.nbt.NBTTagCompound(), stored = new net.minecraft.nbt.NBTTagCompound();
        station.writeToNBT(saved);
        stored.setTag("0", card.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        saved.setTag("storedItems", stored);
        station.readFromNBT(saved);
        net.minecraft.item.ItemStack terminal = Hub.items.named("ae2_gvt:wireless_twin_star_pattern_terminal").handle(Keys.ItemHandle.class).toStack(1);
        appeng.items.tools.powered.ToolWirelessTerminal item = (appeng.items.tools.powered.ToolWirelessTerminal) terminal.getItem();
        item.injectAEPower(terminal, 1e9);
        item.setEncryptionKey(terminal, String.valueOf(station.getLocatableSerial()), "");
        player.inventory.setInventorySlotContents(0, terminal);
        player.inventory.setInventorySlotContents(9, new net.minecraft.item.ItemStack(FURNACE));
        player.inventoryContainer.detectAndSendChanges();
    }
    *///?}

    private static void stand(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        Key[] bar = new Key[9];
        bar[0] = Hub.items.named("ae2_gvt:twin_star_hub");
        for (int tier = 0; tier < 4; tier++) {
            bar[1 + tier * 2] = Hub.craftingUnit(tier);
            bar[2 + tier * 2] = Hub.computingUnit(tier);
        }
        //? if >=1.8 {
        mc.getIntegratedServer().addScheduledTask(() -> {
            EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
            player.setGameType(GameType.CREATIVE);
            player.connection.setPlayerLocation(x, y, z, yaw, pitch);
            for (int i = 0; i < 9; i++)
                player.inventory.setInventorySlotContents(i, bar[i].handle(Keys.ItemHandle.class).toStack(1));
            player.capabilities.isFlying = true;
            player.sendPlayerAbilities();
            player.inventoryContainer.detectAndSendChanges();
        });
        //?} else {
        /*EntityPlayerMP player = (EntityPlayerMP) mc.getIntegratedServer().getConfigurationManager().playerEntityList.get(0);
        player.setGameType(GameType.CREATIVE);
        player.playerNetServerHandler.setPlayerLocation(x, y, z, yaw, pitch);
        for (int i = 0; i < 9; i++)
            player.inventory.setInventorySlotContents(i, bar[i].handle(Keys.ItemHandle.class).toStack(1));
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.inventoryContainer.detectAndSendChanges();
        *///?}
    }
}
