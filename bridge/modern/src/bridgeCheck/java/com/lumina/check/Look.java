package com.lumina.check;

import com.lumina.ae2_gvt.hub.Hub;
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

    private int ticks;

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
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null)
            return;
        mc.mouseHandler.releaseMouse();
        switch (++ticks) {
            case 20, 60 -> stand(mc, 6.5, 101.4, 8.5, 0, 12);
            case 100 -> click(mc, BESIDE.above(), Direction.UP);         // the hub in the hand, into the air
            case 120 -> click(mc, BESIDE.above(), Direction.NORTH);
            case 130 -> click(mc, HUB, Direction.NORTH);
            case 160 -> picture(mc, "look.png");
            // the hub on its network, from where its controller looks
            case 170 -> stand(mc, 402, 11.4, 404.5, 180, 12);
            case 260 -> click(mc, CONTROLLER, Direction.SOUTH);
            case 280 -> picture(mc, "network.png");
            // and all of it
            case 290 -> stand(mc, 400, 85, 560, 180, 8);
            case 560 -> picture(mc, "structure.png");
            case 600 -> mc.stop();
            default -> {
            }
        }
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
