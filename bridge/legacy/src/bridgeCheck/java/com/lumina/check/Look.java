package com.lumina.check;

import java.io.File;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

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
    private int ticks, waited;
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
            case 130:
                click(mc, 8, 101, 12, 2);
                break;
            case 160:
                picture(mc, "look.png");
                break;
            case 170:       // the hub on its network, from where its controller looks
                stand(mc, 402, 11.4, 404.5, 180, 12);
                break;
            case 260:
                click(mc, 400, 10, 400, 3);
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
            case 1340:
                mc.shutdown();
                break;
            default:
        }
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
