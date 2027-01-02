package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.crafting.pattern.AESmithingTablePattern;
import appeng.crafting.pattern.AEStonecuttingPattern;
import appeng.me.service.CraftingService;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/** AE2's side of the engine: a service of every ME network, which shows the network as a {@link Network}. */
public final class Ae2Grid implements Ae2Engine, IGridServiceProvider {
    private final IGrid grid;
    final Drives drives;
    private final Net all;
    private final NetworkService engine;
    final Ae2Orders orders;
    /** in the order they came: the first one's node says where the network is */
    private final List<Ae2Host> hosts = new ArrayList<>();

    public Ae2Grid(IGrid grid) {
        this.grid = grid;
        this.drives = new Drives(grid);
        this.all = new Net();
        this.engine = NetworkServices.create(all);
        this.orders = new Ae2Orders(engine);
    }

    @Override
    public NetworkService engine() {
        return engine;
    }

    @Override
    public void addNode(IGridNode node, @Nullable CompoundTag saved) {
        if (node.getOwner() instanceof Ae2Host host) {
            hosts.add(host);
            engine.added(host.host);
        }
    }

    @Override
    public void removeNode(IGridNode node) {
        if (node.getOwner() instanceof Ae2Host host && hosts.contains(host)) {
            engine.removed(host.host);      // it still asks the network for its place while it packs up
            hosts.remove(host);
        }
    }

    @Override
    public void onServerEndTick() {
        drives.tick(all.storage);
        engine.tick();
    }

    private final class Net implements Network {
        private @Nullable ServerLevel level() {
            return hosts.isEmpty() ? null : hosts.get(0).level;
        }

        @Override
        public void tell(UUID player, Text message) {
            ServerLevel level = level();
            if (level == null)
                return;
            var recipient = level.getServer().getPlayerList().getPlayer(player);
            if (recipient != null)
                new ModernPlayer(recipient).tell(message);
        }

        @Override
        public void show(UUID player, Data data) {
            ServerLevel level = level();
            var recipient = level == null ? null : level.getServer().getPlayerList().getPlayer(player);
            if (recipient != null)
                ModernScreens.beside(recipient, data);
        }

        private IActionSource source() {
            return hosts.isEmpty() ? IActionSource.empty() : IActionSource.ofMachine(hosts.get(0));
        }

        private CraftingService crafting() {
            return (CraftingService) grid.getCraftingService();
        }

        @Override
        public List<Offer> patterns() {
            CraftingService crafting = crafting();
            List<Offer> out = new ArrayList<>();
            Set<IPatternDetails> seen = new HashSet<>();
            for (AEKey made : crafting.getCraftables(key -> true))
                for (IPatternDetails details : orders.patternsFor(crafting, made)) {
                    if (!seen.add(details))
                        continue;
                    int priority = Integer.MIN_VALUE;
                    boolean inHub = false;
                    for (ICraftingProvider provider : crafting.getProviders(details)) {
                        priority = Math.max(priority, provider.getPatternPriority());
                        inHub |= provider instanceof Ae2Host.Patterns;
                    }
                    out.add(new Offer(new Details(details), priority == Integer.MIN_VALUE ? 0 : priority, inHub));
                }
            return out;
        }

        @Override
        public PatternSites sites() {
            return Ae2Network.sites(details -> crafting().getProviders(details), provider -> provider instanceof Ae2Host.Patterns);
        }

        private final Contents storage = new Contents() {
            @Override
            public void forEach(BiConsumer<Key, Long> each) {
                for (var e : grid.getStorageService().getInventory().getAvailableStacks())
                    each.accept(Keys.of(e.getKey()), e.getLongValue());
            }

            @Override
            public long insert(Key key, long amount, boolean simulate) {
                return grid.getStorageService().getInventory().insert(Keys.toAe(key), amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, source());
            }

            @Override
            public long extract(Key key, long amount, boolean simulate) {
                return grid.getStorageService().getInventory().extract(Keys.toAe(key), amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, source());
            }
        };

        @Override
        public List<com.lumina.bridge.port.IBigStorage> bigStorages() {
            return drives.big();
        }

        @Override
        public boolean isEndless(Key key) {
            return drives.isEndless(key);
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
            Set<com.lumina.bridge.Place> out = new HashSet<>();
            for (IGridNode node : grid.getNodes()) {
                com.lumina.bridge.Place at = Places.of(node.getOwner());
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
            return Ae2Network.power(grid.getEnergyService());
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
            return node == null ? null : new OwnCraft(grid, node, Keys.toAe(what), amount);
        }

        @Override
        public long requested(Key key) {
            return crafting().getRequestedAmount(Keys.toAe(key)) + engine.requested(key);
        }

        @Override
        public int crafters() {
            return crafting().getCpus().size() + (engine.hasHub() ? 1 : 0);
        }

        @Override
        public boolean isMark(Key key) {
            return ModernItems.isMarkItem(key);
        }

        // ── saving ──

        @Override
        public Data writeKey(Key key) {
            return ModernItems.tag(Keys.toAe(key));
        }

        @Override
        public @Nullable Key readKey(Data data) {
            AEKey key = ModernItems.key(data);
            return key == null ? null : Keys.of(key);
        }

        @Override
        public @Nullable Data writePattern(Object source) {
            AEItemKey item = source instanceof IPatternDetails details ? details.getDefinition() : source instanceof AEItemKey unread ? unread : null;
            return item == null ? null : ModernItems.tag(item);
        }

        @Override
        public @Nullable Object readPattern(Data data) {
            if (!(ModernItems.key(data) instanceof AEItemKey item))
                return null;
            IPatternDetails details = PatternDetailsHelper.decodePattern(item, level());
            return details != null ? details : item;
        }
    }

    /** What a molecular assembler makes. */
    static boolean isRecipe(@Nullable IPatternDetails details) {
        return details instanceof AECraftingPattern || details instanceof AEStonecuttingPattern || details instanceof AESmithingTablePattern;
    }

    static NetworkPattern read(IPatternDetails details) {
        return new Details(details);
    }

    private record Details(IPatternDetails details) implements NetworkPattern {
        @Override
        public Object source() {
            return details;
        }

        @Override
        public Key item() {
            return Keys.of(details.getDefinition());
        }

        /** AE2 puts slots with the same material together; a machine may want them apart. */
        @Override
        public List<Stack> slots() {
            if (!(details instanceof AEProcessingPattern written))
                return NetworkPattern.super.slots();
            List<Stack> out = new ArrayList<>();
            for (GenericStack g : written.getSparseInputs())
                if (g != null)
                    out.add(new Stack(Keys.of(g.what()), g.amount()));
            return out;
        }

        @Override
        public Kind kind() {
            return details instanceof AEProcessingPattern ? Kind.PROCESSING
                    : isRecipe(details) ? Kind.RECIPE : Kind.OTHER;
        }

        @Override
        public List<Input> inputs() {
            List<Input> out = new ArrayList<>();
            for (IPatternDetails.IInput in : details.getInputs()) {
                List<Stack> options = new ArrayList<>();
                for (GenericStack g : in.getPossibleInputs())
                    options.add(new Stack(Keys.of(g.what()), Math.multiplyExact(g.amount(), in.getMultiplier())));
                AEKey first = in.getPossibleInputs()[0].what(), left = in.getRemainingKey(first);
                out.add(new Input(options, left == null ? null : Keys.of(left), first.getAmountPerOperation()));
            }
            return out;
        }

        @Override
        public List<Stack> outputs() {
            List<Stack> out = new ArrayList<>();
            for (GenericStack g : details.getOutputs())
                out.add(new Stack(Keys.of(g.what()), g.amount()));
            return Collections.unmodifiableList(out);
        }
    }
}
