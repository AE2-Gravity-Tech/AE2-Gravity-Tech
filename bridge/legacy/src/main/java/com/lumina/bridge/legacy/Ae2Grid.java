package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.Craft;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.network.NetworkServices;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.PatternSites;
import com.lumina.bridge.port.Power;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridStorage;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;

import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.oredict.OreDictionary;

/** AE2's side of the engine: a cache of every ME network, which shows the network as a {@link Network}. */
public final class Ae2Grid implements Ae2Engine {
    private final IGrid grid;
    private final Drives drives;
    private final Net all;
    private final NetworkService engine;
    /** in the order they came: the first one says where the network is */
    private final List<Ae2Host> hosts = new ArrayList<>();
    /** who takes each pattern, as last looked at */
    private Map<ICraftingPatternDetails, Set<ICraftingMedium>> offers = Map.of();

    public Ae2Grid(IGrid grid) {
        this.grid = grid;
        this.drives = new Drives(grid);
        this.all = new Net();
        this.engine = NetworkServices.create(all);
    }

    @Override
    public NetworkService engine() {
        return engine;
    }

    @Override
    public void addNode(IGridNode node, IGridHost machine) {
        if (machine instanceof Ae2Host host && !hosts.contains(host)) {
            hosts.add(host);
            engine.added(host.host);
        }
    }

    @Override
    public void removeNode(IGridNode node, IGridHost machine) {
        if (machine instanceof Ae2Host host && hosts.contains(host)) {
            engine.removed(host.host);      // it still asks the network for its place while it packs up
            hosts.remove(host);
        }
    }

    @Override
    public void onUpdateTick() {
        drives.tick(all.storage);
        for (Ae2Host host : hosts)
            host.tick();
        engine.tick();
    }

    @Override
    public void onSplit(IGridStorage storage) {
    }

    @Override
    public void onJoin(IGridStorage storage) {
    }

    @Override
    public void populateGridStorage(IGridStorage storage) {
    }

    private @Nullable WorldServer world() {
        return hosts.isEmpty() ? null : hosts.get(0).world;
    }

    private final class Net implements Network {
        private final Contents storage = Ae2Stacks.storage(grid, () -> hosts.isEmpty() ? null : hosts.get(0));

        private @Nullable EntityPlayerMP online(UUID player) {
            WorldServer level = world();
            if (level == null)
                return null;
            //? if >=1.8 {
            return level.getMinecraftServer().getPlayerList().getPlayerByUUID(player);
            //?} else {
            /*for (Object online : net.minecraft.server.MinecraftServer.getServer().getConfigurationManager().playerEntityList)
                if (online instanceof EntityPlayerMP recipient && player.equals(recipient.getUniqueID()))
                    return recipient;
            return null;
            *///?}
        }

        @Override
        public void tell(UUID player, Text message) {
            EntityPlayerMP recipient = online(player);
            if (recipient != null)
                new LegacyPlayer(recipient).tell(message);
        }

        @Override
        public void show(UUID player, Data data) {
            EntityPlayerMP recipient = online(player);
            if (recipient != null)
                LegacyScreens.beside(recipient, data);
        }

        /** These versions of AE2 do not hand out their list, so everything that provides patterns is asked. */
        @Override
        public List<Offer> patterns() {
            Map<ICraftingPatternDetails, Set<ICraftingMedium>> found = new LinkedHashMap<>();
            ICraftingProviderHelper collect = new ICraftingProviderHelper() {
                @Override
                public void addCraftingOption(ICraftingMedium medium, ICraftingPatternDetails details) {
                    found.computeIfAbsent(details, d -> new LinkedHashSet<>()).add(medium);
                }

                @Override
                public void setEmitable(IAEItemStack what) {
                }

                //? if <1.8 {
                /*@Override
                public void setEmitable(IAEStack<?> what) {
                }
                *///?}
            };
            for (Class<? extends IGridHost> kind : grid.getMachinesClasses())
                if (ICraftingProvider.class.isAssignableFrom(kind))
                    for (IGridNode node : grid.getMachines(kind))
                        if (node.isActive())
                            ((ICraftingProvider) node.getMachine()).provideCrafting(collect);
            offers = found;
            List<Offer> out = new ArrayList<>();
            found.forEach((details, mediums) -> out.add(new Offer(new Details(details, world()), details.getPriority(),
                    mediums.stream().anyMatch(m -> m instanceof Ae2Host))));
            return out;
        }

        @Override
        public List<com.lumina.bridge.port.IBigStorage> bigStorages() {
            return drives.big();
        }

        @Override
        public boolean isEndless(Key key) {
            return drives.isEndless(key);
        }

        @Override
        public PatternSites sites() {
            return Ae2Network.sites(details -> offers.getOrDefault(details, Set.of()), medium -> medium instanceof Ae2Host);
        }

        @Override
        public Contents storage() {
            return storage;
        }

        @Override
        public @Nullable com.lumina.bridge.Place place(Object machine) {
            return Places.of(machine);
        }

        @Override
        public Set<com.lumina.bridge.Place> places() {
            Set<com.lumina.bridge.Place> out = new java.util.HashSet<>();
            for (IGridNode node : grid.getNodes()) {
                com.lumina.bridge.Place at = Places.of(node.getMachine());
                if (at != null)
                    out.add(at);
            }
            return out;
        }

        @Override
        public List<Holder> holders(Key key) {
            return Places.holders(grid, key);
        }

        @Override
        public Power power() {
            return Ae2Network.power(grid.getCache(IEnergyGrid.class));
        }

        @Override
        public boolean isActive(NetworkHost host) {
            for (Ae2Host h : hosts)
                if (h.host == host)
                    return h.isActive();
            return false;
        }

        @Override
        public @Nullable Craft craft(Key what, long amount) {
            IGridNode node = grid.getPivot();
            //? if >=1.8 {
            if (node == null || what.handle(com.lumina.bridge.key.Keys.ItemHandle.class) == null)
                return null;
            return new OwnCraft(grid, node, Ae2Stacks.item(what, amount));
            //?} else {
            /*IAEStack<?> stack = Ae2Stacks.item(what, amount);
            return node == null ? null : new OwnCraft(grid, node, stack != null ? stack : Ae2Stacks.fluid(what, amount));
            *///?}
        }

        @Override
        public long requested(Key key) {
            appeng.api.networking.crafting.ICraftingGrid crafting = grid.getCache(appeng.api.networking.crafting.ICraftingGrid.class);
            //? if >=1.8 {
            IAEItemStack what = Ae2Stacks.item(key, 1);
            return (what == null ? 0 : crafting.requesting(what)) + engine.requested(key);
            //?} else {
            /*IAEStack<?> what = Ae2Stacks.item(key, 1);
            return crafting.isRequesting(what != null ? what : Ae2Stacks.fluid(key, 1)) ? Long.MAX_VALUE : engine.requested(key);
            *///?}
        }

        @Override
        public int crafters() {
            return grid.<appeng.api.networking.crafting.ICraftingGrid>getCache(appeng.api.networking.crafting.ICraftingGrid.class).getCpus().size() + (engine.hasHub() ? 1 : 0);
        }

        @Override
        public boolean isMark(Key key) {
            return LegacyItems.INSTANCE.isMark(key);
        }

        // ── saving ──

        @Override
        public Data writeKey(Key key) {
            return LegacyItems.INSTANCE.write(key);
        }

        @Override
        public @Nullable Key readKey(Data data) {
            return LegacyItems.INSTANCE.read(data);
        }

        @Override
        public @Nullable Data writePattern(Object source) {
            ItemStack item = source instanceof ICraftingPatternDetails details ? details.getPattern() : source instanceof ItemStack unread ? unread : null;
            return Stacks.isEmpty(item) ? null : LegacyItems.item(item);
        }

        @Override
        public @Nullable Object readPattern(Data data) {
            ItemStack item = LegacyItems.stack(data);
            ICraftingPatternDetails details = item == null ? null : pattern(item, world());
            return details != null ? details : item;
        }
    }

    static @Nullable ICraftingPatternDetails pattern(ItemStack item, @Nullable WorldServer world) {
        return item.getItem() instanceof ICraftingPatternItem reader ? reader.getPatternForItem(item, world) : null;
    }

    static NetworkPattern read(ICraftingPatternDetails details, @Nullable WorldServer world) {
        return new Details(details, world);
    }

    private record Details(ICraftingPatternDetails details, @Nullable WorldServer world) implements NetworkPattern {
        @Override
        public Object source() {
            return details;
        }

        @Override
        public @Nullable Key item() {
            return Stacks.key(details.getPattern());
        }

        @Override
        public Kind kind() {
            return details.isCraftable() ? Kind.RECIPE : Kind.PROCESSING;
        }

        @Override
        public List<Input> inputs() {
            List<Input> out = new ArrayList<>();
            IAEStack<?>[] slots = Ae2Stacks.inputs(details);
            for (int s = 0; s < slots.length; s++) {
                if (slots[s] == null)
                    continue;
                long amount = slots[s].getStackSize();
                Key first = Ae2Stacks.key(slots[s]);
                Set<Key> options = new LinkedHashSet<>();
                options.add(first);
                if (details.isCraftable() && details.canSubstitute() && first.kind() == Key.Kind.ITEM)
                    options.addAll(substitutes(s, first));
                List<Stack> stacks = new ArrayList<>();
                for (Key k : options)
                    stacks.add(new Stack(k, amount));
                // only the crafting table leaves something: a machine's pattern says all it gives back
                out.add(new Input(stacks, details.isCraftable() && first.kind() == Key.Kind.ITEM ? left(first) : null, first.kind() == Key.Kind.FLUID ? 125 : 1));
            }
            return out;
        }

        //? if >=1.8 {
        private List<Key> substitutes(int slot, Key first) {
            List<Key> out = new ArrayList<>();
            for (IAEItemStack other : details.getSubstituteInputs(slot))
                if (other != null)
                    out.add(Ae2Stacks.key(other));
            return out;
        }

        private static @Nullable Key left(Key used) {
            return Stacks.key(net.minecraftforge.common.ForgeHooks.getContainerItem(Stacks.of(used, 1)));
        }
        //?} else {
        /*// AE2 only says whether a certain item would do: those of the same ore dictionary names are tried
        private List<Key> substitutes(int slot, Key first) {
            List<Key> out = new ArrayList<>();
            for (int ore : OreDictionary.getOreIDs(Stacks.of(first, 1)))
                for (ItemStack each : OreDictionary.getOres(OreDictionary.getOreName(ore))) {
                    List<ItemStack> kinds = new ArrayList<>();
                    if (each.getItemDamage() != OreDictionary.WILDCARD_VALUE)
                        kinds.add(each);
                    else        // "any number": as many as a block can have
                        for (int number = 0; number < 16; number++)
                            kinds.add(new ItemStack(each.getItem(), 1, number));
                    for (ItemStack kind : kinds)
                        if (details.isValidItemForSlot(slot, kind, world))
                            out.add(Keys.of(kind));
                }
            return out;
        }

        private static @Nullable Key left(Key used) {
            ItemStack stack = Stacks.of(used, 1);
            return stack.getItem().hasContainerItem(stack) ? Stacks.key(stack.getItem().getContainerItem(stack)) : null;
        }
        *///?}

        @Override
        public List<Stack> outputs() {
            List<Stack> out = new ArrayList<>();
            for (IAEStack<?> s : Ae2Stacks.present(Ae2Stacks.outputs(details)))
                out.add(new Stack(Ae2Stacks.key(s), s.getStackSize()));
            return out;
        }
    }
}
