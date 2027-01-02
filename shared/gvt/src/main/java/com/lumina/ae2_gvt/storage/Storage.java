package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.Settings;
import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.factory.Gravitons;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Platform;
import com.lumina.bridge.content.Cell;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** The storage cells and what they are made of. */
public final class Storage {
    static final String BLACK_HOLE_DISK = "black_hole_storage_cell", RECOVERY_DISK = "recovery_cell";
    /** Four times as large each. AE2 has cells up to 256k. */
    private static final String[] SIZES = {"1k", "4k", "16k", "64k", "256k", "1m", "4m", "16m", "64m", "256m"};
    private static final int LARGEST_OF_AE2 = 4;
    /** As many as the settings say. */
    private static final int MOST_TYPES = 0;

    private Storage() {
    }

    static Key item(String id) {
        return Hub.items.named(GravityTech.ID + ":" + id);
    }

    public static void register(Registrar registrar) {
        registrar.matter(Fe.SPEC);
        sizes(registrar, "graviton_cell", null, List.of(), 2, 8, key -> key.equals(Gravitons.graviton()) || key.equals(Gravitons.antigraviton()));
        registrar.item(ItemSpec.cell("infinite_graviton_storage_cell", GravityTech.ID, new EndlessCell(() -> List.of(Gravitons.graviton(), Gravitons.antigraviton()))));
        sizes(registrar, "universal_cell", "fe_storage_cell_", List.of(Text.of("item.ae2_gvt.universal_cell.tooltip")), MOST_TYPES, 2, null);
        registrar.item(ItemSpec.cell(BLACK_HOLE_DISK, GravityTech.ID, new BigCell(BLACK_HOLE_DISK, false)));
        registrar.item(ItemSpec.cell(RECOVERY_DISK, null, new BigCell(RECOVERY_DISK, true)));
        registrar.block(Hub.metal(TestStorage.ID).keeping().withMachine(TestStorage::new));
        registrar.block(Hub.metal("white_hole_energy_cell").withMachine(WhiteHoleCell::new));
    }

    /**
     * @param small what the cells up to 256k are called, where that is another name
     * @param bytes what a type costs in a cell of a kilobyte
     */
    private static void sizes(Registrar registrar, String kind, @Nullable String small, List<Text> hint, int types, int bytes, @Nullable Predicate<Key> only) {
        String housing = kind + "_housing", component = kind + "_component_", cell = kind.replace("_cell", "_storage_cell_");
        for (String size : SIZES)
            registrar.item(new ItemSpec(component + size, GravityTech.ID, 64, null));
        registrar.item(new ItemSpec(housing, GravityTech.ID, 64, null));
        for (int i = 0; i < SIZES.length; i++) {
            int kilobytes = 1 << 2 * i;
            registrar.item(ItemSpec.cell((small != null && i <= LARGEST_OF_AE2 ? small : cell) + SIZES[i], GravityTech.ID, new SizedCell(SIZES[Math.min(i, LARGEST_OF_AE2)], (i + 1) / 2.0,
                    new CellSpace(kilobytes * 1024L, bytes * kilobytes, types), only, List.of(GravityTech.ID + ":" + housing, GravityTech.ID + ":" + component + SIZES[i]), hint, small == null ? null : "item.ae2_gvt." + kind)));
        }
    }

    public static void start(Platform platform) {
        Disks.start(platform);
    }

    /** What a broken machine still held falls out on one disk, which gives it to the network it is put in; nothing when there was nothing. */
    public static void recover(Map<Key, Long> held, BiConsumer<Key, Long> drops) {
        Map<Key, BigInteger> all = new HashMap<>();
        held.forEach((key, amount) -> {
            if (amount > 0)
                all.put(key, BigInteger.valueOf(amount));
        });
        if (all.isEmpty())
            return;
        if (!Disks.isOpen()) {
            held.forEach(drops);
            return;
        }
        drops.accept(Hub.items.with(item(RECOVERY_DISK), new Data().putString(BigCell.DISK, Disks.create(all))), 1L);
    }
}
