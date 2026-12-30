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
    private int ticks, waited, held;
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
        for (com.lumina.ae2_gvt.access.MachineAccess.Linked l : access.linked())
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
            case 2520:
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
