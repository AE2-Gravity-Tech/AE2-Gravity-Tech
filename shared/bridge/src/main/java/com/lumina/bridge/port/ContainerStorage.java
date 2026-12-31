package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * What the hub does to a machine behind a machine access interface, through the containers the machine shows (every face and no face;
 * one container seen from several faces counts once). A container says nothing of what a slot is for, so, by pure questions: a slot or
 * tank that does not accept what is in it is an output; so is an item slot with room that refuses one more of what is in it
 * (Mekanism's output slots accept anything but take nothing from outside). Anything else is an input.
 * <p>
 * Other kinds of things (Mekanism's chemicals): what can be taken out from outside is an output, but only what the runs in the machine
 * make is taken (some packs make FE a kind of its own too: a battery's charge can be taken from outside).
 * <p>
 * Putting in: a face that takes a whole amount at once gets it so. Slots are given the whole amount too: each takes what it can and the
 * rest comes back; it is full when nothing more goes in. The same for every version. Server thread only.
 */
public final class ContainerStorage implements MachineStorage {
    /** every face, then no face */
    private static final @Nullable Face[] SIDES = {Face.DOWN, Face.UP, Face.NORTH, Face.SOUTH, Face.WEST, Face.EAST, null};

    private final Containers containers;

    public ContainerStorage(Containers containers) {
        this.containers = containers;
    }

    private List<ItemSlots> items(Pos pos) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<ItemSlots> out = new ArrayList<>();
        for (Face f : SIDES) {
            ItemSlots h = containers.items(pos, f);
            if (h != null && seen.add(h.source()))
                out.add(h);
        }
        return out;
    }

    private List<FluidTanks> fluids(Pos pos) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<FluidTanks> out = new ArrayList<>();
        for (Face f : SIDES) {
            FluidTanks h = containers.fluids(pos, f);
            if (h != null && seen.add(h.source()))
                out.add(h);
        }
        return out;
    }

    /**
     * Room left in the slot for more of what is in it: up to a stack, or up to the slot's limit when it already holds more than a stack
     * (Mekanism's slots do). A full stack in an ordinary slot has no room, so refusing one more says nothing about it.
     */
    private static int room(ItemSlots h, int s, Key in, int count) {
        int cap = count > in.stackLimit() ? h.limit(s) : Math.min(h.limit(s), in.stackLimit());
        return cap - count;
    }

    private static boolean isOutput(ItemSlots h, int s, Key in, int count) {
        return !h.accepts(s) || room(h, s, in, count) > 0 && h.insert(s, in, 1, true) == 0;
    }

    @Override
    public boolean hasItemStorage(Pos pos) {
        for (Face f : SIDES)
            if (containers.items(pos, f) != null)
                return true;
        return false;
    }

    @Override
    public long insert(Pos pos, List<@Nullable Face> faces, Key key, long amount) {
        long left = amount;
        for (Face face : faces) {
            if (left <= 0)
                break;
            Contents whole = key.kind() == Key.Kind.OTHER ? null : containers.whole(pos, face, key);
            if (whole != null) {
                left -= whole.insert(key, left, false);
            } else if (key.kind() == Key.Kind.ITEM) {
                ItemSlots h = containers.items(pos, face);
                while (h != null && left > 0) {
                    int in = h.insert(key, clamp(left), false);
                    if (in <= 0)
                        break;      // full: next face
                    left -= in;     // a container may take only so much a call: ask again
                }
            } else if (key.kind() == Key.Kind.FLUID) {
                FluidTanks h = containers.fluids(pos, face);
                while (h != null && left > 0) {
                    int n = clamp(left);
                    int in = h.fill(key, n, false);
                    left -= in;
                    if (in < n)
                        break;
                }
            } else {
                for (Contents c : others(pos, face, false)) {
                    left -= c.insert(key, left, false);
                    if (left <= 0)
                        break;
                }
            }
        }
        return amount - left;
    }

    /** The best one of the faces: they may lead to the same slots, so they are not added up. */
    @Override
    public long room(Pos pos, List<@Nullable Face> faces, Key key, long amount) {
        long best = 0;
        for (Face face : faces) {
            long here = 0;
            Contents whole = key.kind() == Key.Kind.OTHER ? null : containers.whole(pos, face, key);
            if (whole != null) {
                here = whole.insert(key, amount, true);
            } else if (key.kind() == Key.Kind.ITEM) {
                ItemSlots h = containers.items(pos, face);
                here = h == null ? 0 : h.insert(key, clamp(amount), true);
            } else if (key.kind() == Key.Kind.FLUID) {
                FluidTanks h = containers.fluids(pos, face);
                here = h == null ? 0 : h.fill(key, clamp(amount), true);
            } else {
                for (Contents c : others(pos, face, false))
                    here = Math.max(here, c.insert(key, amount, true));
            }
            best = Math.max(best, here);
        }
        return best;
    }

    /** At one face, or with none at all of them. */
    private List<Contents> others(Pos pos, @Nullable Face face, boolean givesOnly) {
        if (face != null)
            return containers.others(pos, face, givesOnly);
        List<Contents> out = new ArrayList<>();
        for (Face f : Face.values())
            out.addAll(containers.others(pos, f, givesOnly));
        return out;
    }

    private static int clamp(long amount) {
        return (int) Math.min(Integer.MAX_VALUE, amount);
    }

    @Override
    public long retrieve(Pos pos, Key key, long amount, BiConsumer<Key, Long> taken) {
        return amount - takeItems(pos, key::equals, amount, taken);
    }

    /** Returns what is left of {@code limit}. */
    private long takeItems(Pos pos, Predicate<Key> wanted, long limit, BiConsumer<Key, Long> taken) {
        long left = limit;
        for (ItemSlots h : items(pos))
            for (int s = 0; s < h.size() && left > 0; s++) {
                Key in = h.key(s);
                if (in == null || !wanted.test(in))
                    continue;
                int got = h.extract(s, (int) Math.min(left, h.count(s)), false);
                if (got > 0) {
                    left -= got;
                    taken.accept(in, (long) got);
                }
            }
        return left;
    }

    @Override
    public void take(Pos pos, Predicate<Key> wanted, long limit, BiConsumer<Key, Long> taken) {
        long left = takeItems(pos, wanted, limit, taken);
        for (FluidTanks h : fluids(pos))
            for (int t = 0; t < h.size() && left > 0; t++) {
                Key in = h.key(t);
                if (in == null || !wanted.test(in))
                    continue;
                int got = h.drain(in, (int) Math.min(left, h.amount(t)), false);
                if (got > 0) {
                    left -= got;
                    taken.accept(in, (long) got);
                }
            }
    }

    @Override
    public boolean opens(Pos pos, @Nullable Face face, Key key) {
        if (key.kind() != Key.Kind.OTHER && containers.whole(pos, face, key) != null)
            return true;
        return switch (key.kind()) {
            case ITEM -> containers.items(pos, face) != null;
            case FLUID -> containers.fluids(pos, face) != null;
            default -> !others(pos, face, false).isEmpty();
        };
    }

    @Override
    public void empty(Pos pos, List<Face> faces, Predicate<Key> wanted, Contents to) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Face face : faces) {
            ItemSlots items = containers.items(pos, face);
            boolean firstSlots = items != null && seen.add(items.source());
            for (int s = 0; firstSlots && s < items.size(); s++) {
                Key in = items.key(s);
                if (in == null || !wanted.test(in))
                    continue;
                long fits = to.insert(in, items.extract(s, items.count(s), true), true);
                int got = fits <= 0 ? 0 : items.extract(s, clamp(fits), false);
                giveBack(in, got, to, left -> items.insert(in, left, false));
            }
            FluidTanks tanks = containers.fluids(pos, face);
            boolean firstTanks = tanks != null && seen.add(tanks.source());
            for (int t = 0; firstTanks && t < tanks.size(); t++) {
                Key in = tanks.key(t);
                if (in == null || !wanted.test(in))
                    continue;
                long fits = to.insert(in, tanks.drain(in, tanks.amount(t), true), true);
                int got = fits <= 0 ? 0 : tanks.drain(in, clamp(fits), false);
                giveBack(in, got, to, left -> tanks.fill(in, left, false));
            }
        }
    }

    /** What is not taken after all, although it said so, goes back. */
    private static void giveBack(Key key, int got, Contents to, java.util.function.IntUnaryOperator back) {
        int left = got <= 0 ? 0 : (int) (got - to.insert(key, got, false));
        if (left > 0)
            back.applyAsInt(left);
    }

    @Override
    public void extractOutputs(Pos pos, Set<Key> wantOther, Set<Key> keep, Set<Key> products, BiConsumer<Key, Long> taken) {
        for (ItemSlots h : items(pos))
            for (int s = 0; s < h.size(); s++) {
                Key in = h.key(s);
                // what a run's materials look like in a slot that refuses more (a single-item chamber) is not a product
                if (in == null || keep.contains(in))
                    continue;
                int count = h.count(s);
                // a full stack that the slot would take more of looks like a material, but one of the products the runs in the machine
                // are making is a product (a machine that makes a whole stack at once)
                if (!isOutput(h, s, in, count) && !(products.contains(in) && h.accepts(s) && room(h, s, in, count) <= 0))
                    continue;
                // a slot may hold more than one stack's worth (a big buffer slot): one extract hands over at most one stack
                for (int round = 0; round < 4096 && in.equals(h.key(s)); round++) {
                    int got = h.extract(s, Math.max(h.count(s), in.stackLimit()), false);
                    if (got <= 0)
                        break;
                    taken.accept(in, (long) got);
                }
            }
        for (FluidTanks h : fluids(pos))
            for (int t = 0; t < h.size(); t++) {
                Key in = h.key(t);
                if (in == null || h.accepts(t))
                    continue;
                int got = h.drain(in, h.amount(t), false);
                if (got > 0)
                    taken.accept(in, (long) got);
            }
        if (wantOther.isEmpty())
            return;
        for (Contents c : others(pos, null, true)) {
            List<Object[]> there = new ArrayList<>();
            c.forEach((key, n) -> {
                if (wantOther.contains(key))
                    there.add(new Object[]{key, n});
            });
            for (Object[] e : there) {
                long got = c.extract((Key) e[0], (Long) e[1], false);
                if (got > 0)
                    taken.accept((Key) e[0], got);
            }
        }
    }

    @Override
    public boolean holdsAny(Pos pos, Set<Key> keys) {
        if (keys.isEmpty())
            return false;
        for (ItemSlots h : items(pos))
            for (int s = 0; s < h.size(); s++) {
                Key in = h.key(s);
                if (in != null && keys.contains(in) && !isOutput(h, s, in, h.count(s)))
                    return true;
            }
        for (FluidTanks h : fluids(pos))
            for (int t = 0; t < h.size(); t++) {
                Key in = h.key(t);
                if (in != null && h.accepts(t) && keys.contains(in))
                    return true;
            }
        for (Key k : keys)
            if (k.kind() == Key.Kind.OTHER) {
                boolean[] found = {false};
                for (Contents c : others(pos, null, false))
                    c.forEach((key, n) -> found[0] |= n > 0 && keys.contains(key));
                return found[0];
            }
        return false;
    }

    /**
     * With no side given a block shows all its slots, each once; only one that shows nothing there is asked side by side, where a slot
     * that several sides lead to would be counted again for each.
     */
    @Override
    public long count(Pos pos, Predicate<Key> wanted) {
        long n = 0;
        ItemSlots all = containers.items(pos, null);
        for (ItemSlots h : all != null && all.size() > 0 ? List.of(all) : items(pos))
            for (int s = 0; s < h.size(); s++) {
                Key in = h.key(s);
                if (in != null && wanted.test(in))
                    n += h.count(s);
            }
        FluidTanks tanks = containers.fluids(pos, null);
        for (FluidTanks h : tanks != null && tanks.size() > 0 ? List.of(tanks) : fluids(pos))
            for (int t = 0; t < h.size(); t++) {
                Key in = h.key(t);
                if (in != null && wanted.test(in))
                    n += h.amount(t);
            }
        return n;
    }

    @Override
    public @Nullable Energy energy(Pos pos, @Nullable Face face) {
        return containers.energy(pos, face);
    }

    @Override
    public void forget(Pos pos) {
        containers.forget(pos);
    }

    // ───────────────────────────── debug log ─────────────────────────────

    private static String faceName(@Nullable Face f) {
        return f == null ? "不指定面" : f.getName();
    }

    /** Face by face (no merging of containers seen from several faces), and how each slot, tank and other thing is read. */
    @Override
    public String describe(Pos pos) {
        StringBuilder sb = new StringBuilder();
        for (Face f : SIDES) {
            ItemSlots h = containers.items(pos, f);
            for (int s = 0; h != null && s < h.size(); s++) {
                Key in = h.key(s);
                if (in == null)
                    continue;
                int count = h.count(s), room = room(h, s, in, count);
                sb.append("\n    物品 ").append(faceName(f)).append(" 格").append(s).append("：").append(in.displayName()).append("×").append(count)
                        .append(" 接受=").append(h.accepts(s)).append(" 空間=").append(room)
                        .append(" 模擬放入被拒=").append(room > 0 && h.insert(s, in, 1, true) == 0).append(" → ")
                        .append(isOutput(h, s, in, count) ? "輸出" : "輸入").append("，模擬抽出=").append(h.extract(s, count, true));
            }
            FluidTanks t = containers.fluids(pos, f);
            for (int i = 0; t != null && i < t.size(); i++) {
                Key in = t.key(i);
                if (in == null)
                    continue;
                sb.append("\n    流體 ").append(faceName(f)).append(" 槽").append(i).append("：").append(in.displayName()).append("×").append(t.amount(i))
                        .append(" 接受=").append(t.accepts(i)).append(" → ").append(t.accepts(i) ? "輸入" : "輸出")
                        .append("，模擬抽出=").append(t.drain(in, t.amount(i), true));
            }
        }
        for (Face f : Face.values()) {
            List<Contents> all = containers.others(pos, f, false);
            int before = sb.length();
            for (Contents c : all)
                c.forEach((key, n) -> sb.append("\n    其他 ").append(f.getName()).append("：").append(key.displayName()).append("×").append(n)
                        .append(" 可從外抽=").append(c.extract(key, n, true)));
            if (!all.isEmpty() && sb.length() == before)
                sb.append("\n    其他 ").append(f.getName()).append("：介面 ").append(all.size()).append(" 個，空的");
        }
        return sb.length() == 0 ? "（什麼都沒看到）" : sb.toString();
    }

    /** When a face has no container, what block it is and which faces do have one. */
    private String whatIsThere(Pos pos, boolean items) {
        StringBuilder has = new StringBuilder();
        for (Face f : Face.values())
            if (items ? containers.items(pos, f) != null : containers.fluids(pos, f) != null)
                has.append(has.length() == 0 ? "" : "、").append(f.getName());
        boolean none = items ? containers.items(pos, null) == null : containers.fluids(pos, null) == null;
        return "（" + containers.nameOf(pos) + "；有介面的面：" + (has.length() == 0 ? "沒有" : has) + "；不指定面：" + (none ? "也沒有" : "有") + "）";
    }

    @Override
    public String contentsAt(Pos pos) {
        ItemSlots h = containers.items(pos, null);
        return h == null ? "（沒有物品介面）" : contentsOf(h);
    }

    /** Ids, so the log reads in any encoding. */
    private static String contentsOf(ItemSlots h) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < h.size(); i++) {
            Key in = h.key(i);
            if (in != null)
                sb.append(sb.length() == 0 ? "" : "、").append("格").append(i + 1).append("=").append(h.count(i)).append("×").append(in.variety());
        }
        return sb.length() == 0 ? "空的" : sb.toString();
    }

    @Override
    public String describeInsert(Pos pos, List<@Nullable Face> faces, Key key, long amount) {
        StringBuilder sb = new StringBuilder();
        for (Face face : faces) {
            sb.append(sb.length() == 0 ? "" : "、").append(faceName(face)).append("：");
            if (key.kind() == Key.Kind.ITEM) {
                ItemSlots h = containers.items(pos, face);
                if (h == null) {
                    sb.append("沒有物品介面").append(whatIsThere(pos, true));
                    continue;
                }
                int n = (int) Math.min(key.stackLimit(), amount);
                sb.append("模擬放入 ").append(h.insert(key, n, true)).append("／").append(n).append("（").append(h.size()).append(" 格）");
                if (face == faces.get(0))
                    sb.append("，裡面現有：").append(contentsOf(h));
            } else if (key.kind() == Key.Kind.FLUID) {
                FluidTanks h = containers.fluids(pos, face);
                if (h == null)
                    sb.append("沒有流體介面").append(whatIsThere(pos, false));
                else
                    sb.append("模擬放入 ").append(h.fill(key, clamp(amount), true)).append("／").append(clamp(amount));
            } else {
                List<Contents> all = others(pos, face, false);
                long took = 0;
                for (Contents c : all)
                    took += c.insert(key, amount, true);
                sb.append(all.isEmpty() ? "沒有 " + key.typeName() + " 介面" : "模擬放入 " + took + "／" + amount + "（介面 " + all.size() + " 個）");
            }
        }
        return sb.toString();
    }
}
