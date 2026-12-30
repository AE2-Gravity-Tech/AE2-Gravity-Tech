package com.lumina.check;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.legacy.Ae2Network;
import com.lumina.bridge.legacy.Worlds;
import com.lumina.bridge.port.PatternSite;

import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
//? if >=1.8 {
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
//?} else {
/*import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
*///?}

/** Development only: runs {@link WorldCheck} and AE2's part in a real server, writes what came of it to result.txt and ends the server. */
@Mod(modid = "lumina_check", name = "Checks for the bridge", version = "1", dependencies = "required-after:ae2_gvt")
public final class GameCheck {
    @Mod.Instance("lumina_check")
    static GameCheck self;
    private int ticks = -1;
    private String said = "";
    private OrderCheck orders;
    private BlockCheck blocks;
    private HubCheck hub;

    @Mod.EventHandler
    public void loaded(FMLPostInitializationEvent event) {
        ForgeChunkManager.setForcedChunkLoadingCallback(this, (tickets, world) -> tickets.forEach(ForgeChunkManager::releaseTicket));
        if (event.getSide().isClient())
            Look.start();
    }

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) {
        if (event.getSide().isClient())
            return;
        //? if >=1.8 {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
        //?} else {
        /*FMLCommonHandler.instance().bus().register(this);
        *///?}
        ticks = 0;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (ticks < 0 || ++ticks < 40)
            return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        //? if >=1.8 {
        WorldServer world = server.getWorld(0);
        world.getChunkProvider().provideChunk(0, 0);
        //?} else {
        /*WorldServer world = server.worldServerForDimension(0);
        world.getChunkFromChunkCoords(0, 0);
        *///?}
        int code = 0;
        try {
            boolean again = new File("again.txt").exists();
            if (new File("land.txt").exists())
                throw new LandCheck.Done(LandCheck.run(Worlds.of(world)));
            if (ticks == 40 && again)
                blocks = new BlockCheck(Worlds.of(world), new OrderStage(world), true);
            else if (ticks == 40) {
                said = WorldCheck.run(Worlds.of(world), GameCheck::item) + "\n" + ae2() + "\n";
                orders = new OrderCheck(Worlds.of(world), new OrderStage(world));
            }
            if (blocks == null) {
                String done = orders.tick();
                if (done == null)
                    return;
                said += done + "\n";
                blocks = new BlockCheck(Worlds.of(world), new OrderStage(world), false);
            }
            if (hub == null) {
                String done = blocks.tick();
                if (done == null)
                    return;
                said += done + "\n";
                hub = new HubCheck(Worlds.of(world), new OrderStage(world), again);
            }
            String done = hub.tick();
            if (done == null)
                return;
            said += done;
            if (!again) {
                // the server ends as any other and saves; the next run looks at what is there then
                Files.write(new File("again.txt").toPath(), new byte[0]);
                Files.write(new File("result.txt").toPath(), said.getBytes(StandardCharsets.UTF_8));
                System.out.println(said);
                ticks = -1;
                server.initiateShutdown();
                return;
            }
        } catch (LandCheck.Done done) {
            said = done.getMessage();
        } catch (Throwable t) {
            StringWriter w = new StringWriter();
            t.printStackTrace(new PrintWriter(w));
            said += "FAILED " + w;
            code = 1;
        }
        ticks = -1;
        System.out.println(said);
        try {
            Files.write(new File("result.txt").toPath(), said.getBytes(StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            code = 2;
        }
        FMLCommonHandler.instance().exitJava(code, true);
    }

    static ItemStack stack(String name, int number) {
        //? if >=1.8 {
        return new ItemStack(Item.REGISTRY.getObject(new ResourceLocation(name)), 1, number);
        //?} else {
        /*return new ItemStack((Item) Item.itemRegistry.getObject(name.contains(":") ? name : "minecraft:" + name), 1, number);
        *///?}
    }

    private static Key item(String name) {
        return Keys.of(stack(name, 0));
    }

    private static void expect(boolean holds, String what) {
        if (!holds)
            throw new AssertionError(what);
    }

    private static String ae2() {
        // one name, many things: the number tells them apart, unless it is wear
        Key white = Keys.of(stack("wool", 0)), red = Keys.of(stack("wool", 14)), axe = Keys.of(stack("iron_axe", 0)), worn = Keys.of(stack("iron_axe", 50));
        expect(white.id().equals(red.id()) && !white.sameVariety(red), "two wools: " + white.variety() + ", " + red.variety());
        expect(!axe.equals(worn) && axe.sameVariety(worn), "one axe, new and worn: " + worn.variety());

        // a medium gets each material in its own place of the grid
        Key ore = item("iron_ore"), coal = item("coal");
        String[] got = {""};
        ClassLoader loader = GameCheck.class.getClassLoader();
        ICraftingMedium medium = (ICraftingMedium) Proxy.newProxyInstance(loader, new Class<?>[]{ICraftingMedium.class}, (self, m, a) -> {
            if (m.getName().equals("pushPattern")) {
                InventoryCrafting grid = (InventoryCrafting) a[1];
                for (int i = 0; i < grid.getSizeInventory(); i++)
                    if (describe(grid.getStackInSlot(i)) != null)
                        got[0] += i + "=" + describe(grid.getStackInSlot(i)) + " ";
                return true;
            }
            return m.getName().equals("isBusy") ? (Object) false : m.getName().equals("hashCode") ? (Object) 1 : null;
        });
        IAEItemStack any = (IAEItemStack) Proxy.newProxyInstance(loader, new Class<?>[]{IAEItemStack.class}, (self, m, a) -> null);
        IAEItemStack[] slots = {null, any, null, null, any, null, null, null, null};
        ICraftingPatternDetails pattern = (ICraftingPatternDetails) Proxy.newProxyInstance(loader, new Class<?>[]{ICraftingPatternDetails.class}, (self, m, a) -> {
            switch (m.getName()) {
                case "getInputs":
                case "getAEInputs":
                    return slots;
                case "getPriority":
                    return 7;
                case "isCraftable":
                    return false;
                default:
                    return null;
            }
        });
        PatternSite site = Ae2Network.sites(p -> Collections.singletonList(medium), p -> false).offering(pattern).iterator().next();
        expect(site.priority() == 7 && !site.isHub() && site.host() == medium, "the site is the medium");
        List<Map<Key, Long>> inputs = Arrays.asList(new HashMap<>(Collections.singletonMap(ore, 5L)), new HashMap<>(Collections.singletonMap(coal, 2L)));
        expect(site.push(pattern, inputs), "a run is taken");
        expect(got[0].equals("1=5 minecraft:iron_ore@0 4=2 minecraft:coal@0 "), "each in its place: " + got[0]);
        got[0] = "";
        expect(site.pushFixedRuns(pattern, new Key[]{ore, coal}, new long[]{5, 2}, 1) == 1, "fixed inputs");
        expect(got[0].equals("1=5 minecraft:iron_ore@0 4=2 minecraft:coal@0 "), "fixed grid slots: " + got[0]);
        expect(Ae2Network.power((n, mode, by) -> n / 2).extract(10, true) == 5, "power");
        return "AE2 check passed";
    }

    private static String describe(ItemStack stack) {
        //? if >=1.11 {
        return stack.isEmpty() ? null : stack.getCount() + " " + Keys.of(stack).variety();
        //?} else {
        /*return stack == null ? null : stack.stackSize + " " + Keys.of(stack).variety();
        *///?}
    }
}
