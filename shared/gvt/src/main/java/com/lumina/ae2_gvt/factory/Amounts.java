package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;

import java.text.NumberFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Things with large amounts, as screens show them. */
public final class Amounts {
    private static final String LETTERS = "KMGTPE";
    /** A key is written the same each time, and screens ask every tick. */
    private static final Map<Key, Data> WRITTEN = new IdentityHashMap<>();

    private Amounts() {
    }

    /** At most four letters, "262K", "1.5M"; fluids in buckets. */
    public static String brief(Key of, long amount) {
        if (of.amountPerUnit() > 1)
            return amount < of.amountPerUnit() ? amount * 1000 / of.amountPerUnit() + "m" : brief(amount / of.amountPerUnit());
        return brief(amount);
    }

    public static String brief(long amount) {
        if (amount < 10_000)
            return Long.toString(amount);
        int letter = -1;
        long tenths = amount;
        for (; tenths >= 1000; tenths /= 1000)
            letter++;
        long scale = 1;
        for (int i = 0; i <= letter; i++)
            scale *= 1000;
        long tenth = amount % scale / (scale / 10);
        return tenths < 10 && tenth > 0 ? tenths + "." + tenth + LETTERS.charAt(letter) : tenths + "" + LETTERS.charAt(letter);
    }

    public static String exact(long amount) {
        return NumberFormat.getInstance().format(amount);
    }

    /** What it is, and how much. */
    public static List<Text> hint(Key of, long amount) {
        return List.of(Text.of("%s", of), Text.plain(whole(of, amount)));
    }

    /** All its digits; fluids in buckets. */
    public static String whole(Key of, long amount) {
        return of.amountPerUnit() == 1 ? exact(amount) : NumberFormat.getInstance().format(amount / (double) of.amountPerUnit()) + " " + of.unit();
    }

    static synchronized Data write(Key key) {
        return WRITTEN.computeIfAbsent(key, Hub.items::write);
    }

    public static Data write(Key key, long amount) {
        return new Data().put("key", write(key)).putLong("amount", amount);
    }

    static DataList write(Holding slots) {
        DataList out = new DataList();
        for (int i = 0; i < slots.size(); i++)
            out.add(slots.key(i) == null ? new Data() : write(slots.key(i), slots.amount(i)));
        return out;
    }
}
