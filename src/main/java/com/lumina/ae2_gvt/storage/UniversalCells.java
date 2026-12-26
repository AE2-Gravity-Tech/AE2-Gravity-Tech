package com.lumina.ae2_gvt.storage;

import java.util.ArrayList;
import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;
import net.minecraft.world.item.Item;
import com.lumina.ae2_gvt.reg.DeferredItem;

/**
 * Cells for everything an ME network keeps. The housing + a cell component of theirs makes one.
 */
public final class UniversalCells {
    public static final DeferredItem<Item> HOUSING = AE2GravityTech.ITEMS.registerSimpleItem("universal_cell_housing");

    /** Tiers as {name, idle drain, kilobytes}: AE2's item cells, and on in the same steps. */
    public enum Tier {
        T1K("1k", 0.5, 1),
        T4K("4k", 1.0, 4),
        T16K("16k", 1.5, 16),
        T64K("64k", 2.0, 64),
        T256K("256k", 2.5, 256),
        T1M("1m", 3.0, 1024),
        T4M("4m", 3.5, 4096),
        T16M("16m", 4.0, 16384),
        T64M("64m", 4.5, 65536),
        T256M("256m", 5.0, 262144);

        public final String size;
        private final double idleDrain;
        private final int kilobytes;
        private DeferredItem<UniversalCell> cell;
        private DeferredItem<Item> component;

        Tier(String size, double idleDrain, int kilobytes) {
            this.size = size;
            this.idleDrain = idleDrain;
            this.kilobytes = kilobytes;
        }

        /** Up to 256k the ids are of the FE cells these were, so that those in worlds go on working, with the FE in them. */
        private String id() {
            return (kilobytes > 256 ? "universal_storage_cell_" : "fe_storage_cell_") + size;
        }

        /** AE2's cell model in a drive; it has none above 256k. */
        public String driveModel() {
            return "block/drive/cells/" + (kilobytes > 256 ? "256k" : size) + "_item_cell";
        }

        public DeferredItem<Item> component() {
            return component;
        }

        public DeferredItem<UniversalCell> cell() {
            return cell;
        }
    }

    static {
        for (Tier t : Tier.values()) {
            t.component = AE2GravityTech.ITEMS.registerSimpleItem("universal_cell_component_" + t.size);
            t.cell = AE2GravityTech.ITEMS.registerItem(t.id(),
                    p -> new UniversalCell(p, t.component.get(), t.idleDrain, t.kilobytes));
        }
    }

    private UniversalCells() {
    }

    public static void init() {
    }

    /** What goes in the creative tab: the components, the housing, then the cells. */
    public static List<DeferredItem<? extends Item>> all() {
        List<DeferredItem<? extends Item>> items = new ArrayList<>();
        for (Tier t : Tier.values())
            items.add(t.component);
        items.add(HOUSING);
        for (Tier t : Tier.values())
            items.add(t.cell);
        return items;
    }
}
