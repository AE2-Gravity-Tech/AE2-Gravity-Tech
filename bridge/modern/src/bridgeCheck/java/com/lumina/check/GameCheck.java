package com.lumina.check;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.Ae2Network;
import com.lumina.bridge.modern.Worlds;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.World;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
//? if >=1.21 {
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
//?} else {
/*import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
*///?}

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Development only: runs {@link WorldCheck} and AE2's part in a real server, writes what came of it to result.txt and ends the server. */
@Mod("lumina_check")
public final class GameCheck {
    private int ticks = -1;
    private String said = "";
    private OrderCheck orders;
    private BlockCheck blocks;
    private HubCheck hub;

    public GameCheck() {
        if (Boolean.getBoolean("lumina.look")) {
            Look.start();
            return;
        }
        //? if >=1.21 {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer().overworld()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer().overworld()));
        //?} else {
        /*MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer().overworld()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> tick(e.getServer().overworld()));
        *///?}
    }

    private void start(ServerLevel level) {
        level.setChunkForced(0, 0, true);
        ticks = 0;
    }

    private void tick(ServerLevel level) {
        if (ticks < 0 || ++ticks < 80)
            return;
        int code = 0;
        try {
            boolean again = Files.exists(Path.of("again.txt"));
            if (Files.exists(Path.of("land.txt")))
                throw new LandCheck.Done(LandCheck.run(Worlds.of(level)));
            if (ticks == 80 && again)
                blocks = new BlockCheck(Worlds.of(level), new OrderStage(level), true);
            else if (ticks == 80) {
                said = WorldCheck.run(Worlds.of(level), GameCheck::item) + "\n" + ae2(level) + "\n";
                orders = new OrderCheck(Worlds.of(level), new OrderStage(level));
            }
            if (blocks == null) {
                String done = orders.tick();
                if (done == null)
                    return;
                said += done + "\n";
                blocks = new BlockCheck(Worlds.of(level), new OrderStage(level), false);
            }
            if (hub == null) {
                String done = blocks.tick();
                if (done == null)
                    return;
                said += done + "\n";
                hub = new HubCheck(Worlds.of(level), new OrderStage(level), again);
            }
            String done = hub.tick();
            if (done == null)
                return;
            said += done;
            if (!again) {
                // the server ends as any other and saves; the next run looks at what is there then
                Files.writeString(Path.of("again.txt"), "");
                Files.writeString(Path.of("result.txt"), said);
                System.out.println(said);
                ticks = -1;
                level.getServer().halt(false);
                return;
            }
        } catch (LandCheck.Done done) {
            said = done.getMessage();
        } catch (Throwable t) {
            java.io.StringWriter w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            said += "FAILED " + w;
            code = 1;
        }
        ticks = -1;
        System.out.println(said);
        try {
            Files.writeString(Path.of("result.txt"), said);
        } catch (java.io.IOException e) {
            code = 2;
        }
        Runtime.getRuntime().halt(code);
    }

    static Key item(String name) {
        String full = name.contains(":") ? name : "minecraft:" + name;
        for (Item i : BuiltInRegistries.ITEM)
            if (BuiltInRegistries.ITEM.getKey(i).toString().equals(full))
                return Keys.of(AEItemKey.of(i));
        throw new AssertionError("no item " + full);
    }

    private static void expect(boolean holds, String what) {
        if (!holds)
            throw new AssertionError(what);
    }

    private static String ae2(ServerLevel level) {
        World world = Worlds.of(level);
        Key ore = item("iron_ore"), coal = item("coal");
        // an ME interface takes a whole amount in through its own inventory
        Pos at = Pos.of(4, 104, 4);
        expect(world.actions().place(at, item("ae2:interface")) == 1, "places an ME interface");
        long room = world.storage().room(at, java.util.Collections.singletonList(null), ore, 1000);
        long in = world.storage().insert(at, java.util.Collections.singletonList(null), ore, 1000);
        expect(in > 0 && in == room, "the interface takes what it says it has room for: " + in + " of " + room);
        expect(world.storage().count(at, ore::equals) == in, "and holds it: " + world.storage().count(at, ore::equals));

        // a provider gets each slot's materials; what a refusing one leaves is what comes back
        List<Map<String, Long>> got = new ArrayList<>();
        boolean[] takes = {true};
        ICraftingProvider provider = (ICraftingProvider) Proxy.newProxyInstance(GameCheck.class.getClassLoader(), new Class<?>[]{ICraftingProvider.class}, (self, m, a) -> {
            switch (m.getName()) {
                case "pushPattern":
                    for (KeyCounter c : (KeyCounter[]) a[1]) {
                        Map<String, Long> slot = new HashMap<>();
                        for (var e : c)
                            slot.put(e.getKey().getId().toString(), e.getLongValue());
                        got.add(slot);
                    }
                    if (!takes[0])
                        ((KeyCounter[]) a[1])[0].remove(Keys.toAe(ore), 3);
                    return takes[0];
                case "isBusy":
                    return false;
                case "getPatternPriority":
                    return 7;
                case "equals":
                    return self == a[0];
                case "hashCode":
                    return 1;
                default:
                    return null;
            }
        });
        IPatternDetails pattern = (IPatternDetails) Proxy.newProxyInstance(GameCheck.class.getClassLoader(), new Class<?>[]{IPatternDetails.class},
                (self, m, a) -> m.getName().equals("hashCode") ? (Object) 2 : m.getName().equals("equals") ? (Object) (self == a[0]) : null);
        PatternSite site = Ae2Network.sites(p -> List.of(provider), p -> false).offering(pattern).iterator().next();
        expect(site.priority() == 7 && !site.isHub() && site.host() == provider, "the site is the provider");
        expect(site.push(pattern, List.of(new HashMap<>(Map.of(ore, 5L)), new HashMap<>(Map.of(coal, 2L)))), "a run is taken");
        expect(got.equals(List.of(Map.of("minecraft:iron_ore", 5L), Map.of("minecraft:coal", 2L))), "slot by slot: " + got);
        got.clear();
        expect(site.pushFixedRuns(pattern, new Key[]{ore, coal}, new long[]{5, 2}, 1) == 1, "fixed inputs");
        expect(got.equals(List.of(Map.of("minecraft:iron_ore", 5L), Map.of("minecraft:coal", 2L))), "fixed slots: " + got);
        takes[0] = false;
        long[] amounts = {5, 2};
        expect(!site.pushFixed(pattern, new Key[]{ore, coal}, amounts, 1) && amounts[0] == 2 && amounts[1] == 2, "3 ore were kept: " + amounts[0] + ", " + amounts[1]);
        return "AE2 check passed" + fe(level);
    }

    /** FE has one name in a network: Applied Flux's where that is there, also for what was stored under ours before. */
    private static String fe(ServerLevel level) {
        Key fe = com.lumina.ae2_gvt.storage.Fe.key();
        boolean flux = false;
        for (var type : appeng.api.stacks.AEKeyTypes.getAll())
            flux |= type.getId().getNamespace().equals("appflux");
        expect(fe.id().startsWith("appflux:") == flux, "FE goes by " + fe.id());
        //? if <26.1 {
        for (com.lumina.bridge.modern.Matter each : com.lumina.bridge.modern.Matter.all()) {
            //? if >=1.21 {
            Object read = appeng.api.stacks.AEKey.fromTagGeneric(level.registryAccess(), each.toTagGeneric(level.registryAccess()));
            //?} else {
            /*Object read = appeng.api.stacks.AEKey.fromTagGeneric(each.toTagGeneric());
            *///?}
            expect(each.key().equals(read), each + " is read as " + read);
        }
        //?}
        return ", FE is " + fe.id();
    }
}
