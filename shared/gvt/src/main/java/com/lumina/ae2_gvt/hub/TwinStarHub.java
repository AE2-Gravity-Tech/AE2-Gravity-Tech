package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.Face;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/** The hub's controller: one black-hole slot, one white-hole slot and up to 50,000 encoded patterns. */
public final class TwinStarHub implements Machine {
    private static final String SAYS = "message.ae2_gvt.twin_star_hub.";

    private final Site site;
    private final UnitSlots units;
    private final HubPatterns patterns;

    TwinStarHub(Site site) {
        this.site = site;
        units = new UnitSlots(site::changed);
        patterns = new HubPatterns(site::changed);
    }

    public Site site() {
        return site;
    }

    /** Black hole, then white hole. */
    public ItemSlots units() {
        return units;
    }

    public List<Key> patterns() {
        return patterns.all();
    }

    @Override
    public void load(Data saved) {
        units.load(saved.getData("units"));
        patterns.load(saved.getList("patterns"));
    }

    @Override
    public void save(Data out) {
        Data in = new Data();
        units.save(in);
        out.put("units", in).put("patterns", patterns.save());
    }

    /** What is in it, as a line in the chat until there is a screen. */
    @Override
    public boolean used(Player player, Face face) {
        player.tell(Text.of(SAYS + "holds", unit(UnitSlots.BLACK), unit(UnitSlots.WHITE), patterns.all().size()));
        return true;
    }

    private Text unit(int slot) {
        Key key = units.key(slot);
        return key == null ? Text.of(SAYS + "no_unit") : Text.of(SAYS + "unit", key, units.count(slot));
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        for (int i = 0; i < units.size(); i++)
            if (units.key(i) != null)
                drops.accept(units.key(i), (long) units.count(i));
        for (Key pattern : patterns.all())
            drops.accept(pattern, 1L);
    }

    @Override
    public ItemSlots slots(@Nullable Face side) {
        return patterns.hopper;
    }
}
