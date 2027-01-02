package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.ItemSlots;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/** What brings the engine to its network and keeps up to 50,000 encoded patterns: the {@link TwinStarHub}, and the {@link TestCpu}. */
public abstract class HubHost implements Machine, NetworkHost {
    final Site site;
    final HubPatterns patterns;
    private final NetworkNode.Spec spec;
    private @Nullable HostNode node;
    /** The jobs while it is in no network. */
    private @Nullable Data parked;
    /** What the player attached to the network's patterns. */
    private @Nullable Data book;
    /** What the network is to have in stock. */
    private @Nullable Data requests;

    HubHost(Site site, NetworkNode.Spec spec) {
        this.site = site;
        this.spec = spec;
        patterns = new HubPatterns(() -> {
            site.changed();
            if (node != null)
                node.patternsChanged();
        });
    }

    /** Opens its own screen. */
    abstract void open(Player player);

    public Site site() {
        return site;
    }

    /** Its place in the network; null until it is started. */
    public @Nullable HostNode node() {
        return node;
    }

    /** Null while it is in no network. */
    @Nullable NetworkEngine engine() {
        return node != null && node.service() instanceof NetworkEngine engine ? engine : null;
    }

    // ── what it brings to the network ──

    @Override
    public com.lumina.bridge.Place place() {
        return site.world().place(site.pos());
    }

    @Override
    public List<Key> patterns() {
        return patterns.all();
    }

    @Override
    public boolean store(Key pattern) {
        return patterns.hopper.insert(pattern, 1, false) == 1;
    }

    @Override
    public void park(@Nullable Data jobs) {
        parked = jobs;
        site.changed();
    }

    @Override
    public @Nullable Data takeParked() {
        Data jobs = parked;
        parked = null;
        return jobs;
    }

    @Override
    public @Nullable Data patternBook() {
        return book;
    }

    @Override
    public void patternBook(@Nullable Data book) {
        this.book = book;
        site.changed();
    }

    @Override
    public @Nullable Data requests() {
        return requests;
    }

    @Override
    public void requests(@Nullable Data requests) {
        this.requests = requests;
        site.changed();
    }

    @Override
    public void changed() {
        site.changed();
    }

    @Override
    public void started() {
        node = site.host(spec, this);
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        patterns.load(saved.getList("patterns"));
        book = saved.contains("book") ? saved.getData("book") : null;
        requests = saved.contains("requests") ? saved.getData("requests") : null;
        parked = saved.contains("jobs") ? saved.getData("jobs") : null;
    }

    @Override
    public void save(Data out) {
        out.put("patterns", patterns.save());
        if (book != null)
            out.put("book", book);
        if (requests != null)
            out.put("requests", requests);
        Data jobs = node == null ? null : node.jobs();
        if (jobs == null)
            jobs = parked;
        if (jobs != null)
            out.put("jobs", jobs);
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        if (node != null)
            node.giveBack(drops);
        for (Key pattern : patterns.all())
            drops.accept(pattern, 1L);
    }

    HubPatterns patternSlots() {
        return patterns;
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return patterns.hopper;
    }
}
