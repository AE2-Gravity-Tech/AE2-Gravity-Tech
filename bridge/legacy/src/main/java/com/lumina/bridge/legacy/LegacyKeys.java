package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.KeySpec;
import com.lumina.bridge.content.Wear;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

//? if >=1.8 {
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
//?} else {
/*import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.util.MovingObjectPosition;
*///?}

import java.util.LinkedHashMap;
import java.util.Map;

/** The keys of ours, and what armour does on the player's own computer. */
public final class LegacyKeys {
    private final Map<KeySpec, KeyBinding> keys = new LinkedHashMap<>();
    private boolean picking;

    static void start() {
        LegacyKeys here = new LegacyKeys();
        for (KeySpec spec : Wearers.KEYS.values()) {
            KeyBinding key = new KeyBinding("key." + ModId.ID + "." + spec.id(), Keyboard.getKeyIndex(String.valueOf(spec.letter())), "key.categories.misc");
            here.keys.put(spec, key);
            ClientRegistry.registerKeyBinding(key);
        }
        //? if >=1.8 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(here);
        //?} else {
        /*cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(here);
        *///?}
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        //? if >=1.8 {
        net.minecraft.client.entity.EntityPlayerSP player = mc.player;
        //?} else {
        /*net.minecraft.client.entity.EntityClientPlayerMP player = mc.thePlayer;
        *///?}
        if (event.phase != TickEvent.Phase.END)
            return;
        Held.tick();
        if (player == null)
            return;
        keys.forEach((spec, key) -> {
            while (key.isPressed())
                LegacyScreens.press(spec.id(), null);
        });
        GameSettings keys = mc.gameSettings;
        boolean picks = isDown(keys.keyBindPickBlock);
        if (picks && !picking && mc.currentScreen == null && !player.capabilities.isCreativeMode && Wearers.any(player, Wear::picks)) {
            Pos at = aimed(mc);
            if (at != null)
                LegacyScreens.press(null, at);
        }
        picking = picks;
        // who flies and holds no key stops instead of gliding on
        if (player.capabilities.isFlying && !isDown(keys.keyBindForward) && !isDown(keys.keyBindBack) && !isDown(keys.keyBindLeft) && !isDown(keys.keyBindRight)
                && !isDown(keys.keyBindJump) && !isDown(keys.keyBindSneak) && Wearers.any(player, Wear::stopsInAir)) {
            player.motionX *= 0.5;
            player.motionY *= 0.5;
            player.motionZ *= 0.5;
        }
    }

    private static boolean isDown(KeyBinding key) {
        //? if >=1.8 {
        return key.isKeyDown();
        //?} else {
        /*return key.getIsKeyPressed();
        *///?}
    }

    private static Pos aimed(Minecraft mc) {
        //? if >=1.8 {
        RayTraceResult hit = mc.objectMouseOver;
        return hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK ? null : Pos.of(hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ());
        //?} else {
        /*MovingObjectPosition hit = mc.objectMouseOver;
        return hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK ? null : Pos.of(hit.blockX, hit.blockY, hit.blockZ);
        *///?}
    }
}
