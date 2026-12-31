package com.lumina.bridge.modern.client;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.KeySpec;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.modern.Wearers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
//? if >=1.21 {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
//?} else {
/*import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}

import java.util.LinkedHashMap;
import java.util.Map;

/** The keys of ours, and what armour does on the player's own computer. */
final class Keys {
    private static final Map<KeySpec, KeyMapping> KEYS = new LinkedHashMap<>();
    private static boolean picking;

    private Keys() {
    }

    static void start(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            for (KeySpec spec : Wearers.keys()) {
                //? if >=26.1 {
                /*KeyMapping key = new KeyMapping("key." + ModId.ID + "." + spec.id(), spec.letter(), KeyMapping.Category.MISC);
                *///?} else {
                KeyMapping key = new KeyMapping("key." + ModId.ID + "." + spec.id(), spec.letter(), "key.categories.misc");
                //?}
                KEYS.put(spec, key);
                event.register(key);
            }
        });
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick(Minecraft.getInstance()));
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END)
                tick(Minecraft.getInstance());
        });
        *///?}
    }

    private static void tick(Minecraft mc) {
        KEYS.forEach((spec, key) -> {
            while (key.consumeClick())
                if (mc.player != null && ScreenOpen.none(mc))
                    Wearers.press(spec.id(), null);
        });
        if (mc.player == null)
            return;
        boolean picks = mc.options.keyPickItem.isDown();
        if (picks && !picking && !mc.player.isCreative() && ScreenOpen.none(mc) && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && Wearers.any(mc.player, Wear::picks)) {
            Pos at = Positions.of(hit.getBlockPos());
            Wearers.press(null, at);
        }
        picking = picks;
        // who flies and holds no key stops instead of gliding on
        if (mc.player.getAbilities().flying && !mc.options.keyUp.isDown() && !mc.options.keyDown.isDown() && !mc.options.keyLeft.isDown() && !mc.options.keyRight.isDown()
                && !mc.options.keyJump.isDown() && !mc.options.keyShift.isDown() && Wearers.any(mc.player, Wear::stopsInAir))
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().scale(0.5));
    }

    private static final class ScreenOpen {
        static boolean none(Minecraft mc) {
            //? if >=26.4 {
            /*return mc.gui.screen() == null;
            *///?} else {
            return mc.screen == null;
            //?}
        }
    }
}
