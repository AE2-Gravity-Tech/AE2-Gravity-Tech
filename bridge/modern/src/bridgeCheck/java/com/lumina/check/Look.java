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
    private static final BlockPos HUB = new BlockPos(8, 101, 12), BESIDE = new BlockPos(4, 101, 12);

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
            case 20, 60 -> mc.getSingleplayerServer().execute(() -> stand(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0)));
            case 100 -> click(mc, BESIDE.above(), Direction.UP);         // the hub in the hand, into the air
            case 120 -> click(mc, BESIDE.above(), Direction.NORTH);
            case 130 -> click(mc, HUB, Direction.NORTH);
            case 160 -> {
                //? if >=26.4 {
                /*Screenshot.grab(mc.gameDirectory, "look.png", mc.gameRenderer.mainRenderTarget(), 1, said -> { });
                *///?} elif >=26.1 {
                /*Screenshot.grab(mc.gameDirectory, "look.png", mc.getMainRenderTarget(), 1, said -> { });
                *///?} else {
                Screenshot.grab(mc.gameDirectory, "look.png", mc.getMainRenderTarget(), said -> { });
                //?}
            }
            case 200 -> mc.stop();
            default -> {
            }
        }
    }

    private static void click(Minecraft mc, BlockPos at, Direction side) {
        System.out.println("look: " + at + " " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).relative(side, 0.5), side, at, false)));
    }

    private static void stand(ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.connection.teleport(6.5, 101.4, 8.5, 0, 12);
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
