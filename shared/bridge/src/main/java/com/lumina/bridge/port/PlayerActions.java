package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * What the hub does to the world around a machine, for materials that do not go in through a container: a right-click with the material
 * on a block that has none (an altar), a block placed or an item dropped in front of a machine's opening (an atomic reconstructor), and
 * what comes of it picked up again. The same for every version, over its {@link PlayerHands} and {@link Cells}. Server thread only.
 */
public final class PlayerActions implements WorldActions {
    private final World world;
    private final PlayerHands hands;
    private final Cells cells;
    private String lastClick = "";

    public PlayerActions(World world, PlayerHands hands, Cells cells) {
        this.world = world;
        this.hands = hands;
        this.cells = cells;
    }

    private static void giveAll(Map<Key, Long> things, BiConsumer<Key, Long> to) {
        things.forEach(to);
    }

    private PlayerHands.Clicked click(Pos pos, Face face, @Nullable Key held, int count, boolean left, boolean sneak, boolean item) {
        PlayerHands.Clicked c = hands.click(pos, face, held, count, left, sneak, item);
        lastClick = c.said();
        return c;
    }

    @Override
    public long rightClick(Pos pos, Face face, Key key, long amount, BiConsumer<Key, Long> stray) {
        int n = (int) Math.min(amount, Math.max(1, key.stackLimit()));
        if (n <= 0)
            return 0;
        PlayerHands.Clicked c = click(pos, face, key, n, false, false, false);
        long taken = n;
        if (key.equals(c.hand()))
            taken = n - c.count();
        else if (c.hand() != null)
            stray.accept(c.hand(), (long) c.count());
        giveAll(c.pockets(), stray);
        return Math.max(0, taken);
    }

    @Override
    public @Nullable Key useTool(Pos pos, Face face, Key tool, BiConsumer<Key, Long> stray) {
        PlayerHands.Clicked c = click(pos, face, tool, 1, false, false, false);
        giveAll(c.pockets(), stray);
        return c.hand();
    }

    @Override
    public void emptyClick(Pos pos, Face face, BiConsumer<Key, Long> stray) {
        PlayerHands.Clicked c = click(pos, face, null, 0, false, false, false);
        if (c.hand() != null)
            stray.accept(c.hand(), (long) c.count());
        giveAll(c.pockets(), stray);
    }

    @Override
    public @Nullable Key click(Pos pos, Face face, @Nullable Key tool, boolean left, boolean sneak, BiConsumer<Key, Long> given) {
        PlayerHands.Clicked c = click(pos, face, tool, tool == null ? 0 : 1, left, sneak, true);
        Key back = null;
        if (c.hand() != null && tool != null && c.hand().sameVariety(tool))
            back = c.hand();
        else if (c.hand() != null)
            given.accept(c.hand(), (long) c.count());
        giveAll(c.pockets(), given);
        return back;
    }

    @Override
    public long insertViaGui(Pos pos, Face face, Key key, long amount, int onlySlot, BiConsumer<Key, Long> stray) {
        PlayerHands.Opened opened = hands.open(pos, face);
        lastClick = opened.said();
        PlayerHands.Gui gui = opened.gui();
        if (gui == null)
            return 0;
        long placed = 0;
        int max = Math.max(1, key.stackLimit());
        try {
            for (int s = 0; s < gui.size() && placed < amount; s++) {
                // a set slot number: that slot only (1 = the first slot that is not the player's inventory)
                if (onlySlot > 0 && s + 1 != onlySlot)
                    continue;
                int n = (int) Math.min(max, amount - placed);
                if (gui.mayPlace(s, key, n))
                    placed += gui.put(s, key, n);
            }
        } catch (RuntimeException e) {
            lastClick += "；放進 GUI 時出錯：" + e;
        }
        int size = gui.size();
        // what a GUI hands back on closing (a crafting grid) was not put in
        long back = 0;
        for (Map.Entry<Key, Long> e : gui.close().entrySet())
            if (e.getKey().equals(key))
                back += e.getValue();
            else
                stray.accept(e.getKey(), e.getValue());
        lastClick += "；GUI 有 " + size + " 個格子，放進 " + placed + "，關閉時退回 " + back;
        return Math.max(0, placed - back);
    }

    /**
     * Takes from the slot the pattern names for a product or, for one not named, from each slot that does not take what it holds (a result
     * slot). Nothing but products is touched: the materials lie in slots that do take them.
     */
    @Override
    public long extractViaGui(Pos pos, Face face, Map<Key, Integer> products, BiConsumer<Key, Long> taken, BiConsumer<Key, Long> stray) {
        PlayerHands.Opened opened = hands.open(pos, face);
        lastClick = opened.said();
        PlayerHands.Gui gui = opened.gui();
        if (gui == null)
            return 0;
        long total = 0;
        try {
            for (int s = 0; s < gui.size(); s++) {
                Key in = gui.key(s);
                Integer want = in == null || !gui.mayTake(s) ? null : products.get(in);
                if (want == null)
                    continue;
                int count = gui.count(s);
                if (want > 0 ? want != s + 1 : gui.mayPlace(s, in, count))
                    continue;
                int got = gui.take(s, count);
                if (got > 0) {
                    taken.accept(in, (long) got);
                    total += got;
                }
            }
        } catch (RuntimeException e) {
            lastClick += "；從 GUI 取出時出錯：" + e;
        }
        giveAll(gui.close(), stray);     // a result slot's by-products
        return total;
    }

    /** The way the machine faces when it has a facing, else away from the interface. */
    @Override
    public Pos front(Pos pos, Face interfaceFace, int distance) {
        Face f = cells.facing(pos);
        return pos.relative(f != null ? f : interfaceFace.opposite(), distance);
    }

    @Override
    public long place(Pos cell, Key key) {
        return cells.isBlockItem(key) && cells.place(cell, key) ? 1 : 0;
    }

    /** What lies there already of it is topped up first, as heaps that never despawn do not merge by themselves. */
    @Override
    public long drop(Pos cell, Key key, long amount) {
        long left = amount;
        int most = cells.mostInHeap(key);
        for (Cells.Heap h : cells.lying(cell)) {
            if (left <= 0)
                break;
            if (!h.key().equals(key) || h.count() >= most)
                continue;
            int n = (int) Math.min(most - h.count(), left);
            h.setCount(h.count() + n);
            h.keep();       // it may be one a player threw there, which would despawn with all of them
            left -= n;
        }
        for (; left > 0; left -= most)
            cells.lay(cell, key, (int) Math.min(most, left));
        return amount;
    }

    @Override
    public boolean holdsAny(Pos cell, Set<Key> keys) {
        return !keys.isEmpty() && cells.isLoaded(cell) && count(cell, keys::contains) > 0;
    }

    @Override
    public boolean isBlockItem(Key key) {
        return cells.isBlockItem(key);
    }

    @Override
    public long count(Pos cell, Predicate<Key> wanted) {
        long n = 0;
        for (Cells.Heap h : cells.lying(cell))
            if (wanted.test(h.key()))
                n += h.count();
        Key block = cells.block(cell);
        return block != null && wanted.test(block) ? n + 1 : n;
    }

    @Override
    public void take(Pos cell, Predicate<Key> wanted, long limit, boolean block, BiConsumer<Key, Long> taken) {
        if (block) {
            Key k = cells.block(cell);
            if (k != null && wanted.test(k) && !cells.hasContents(cell) && cells.remove(cell))
                taken.accept(k, 1L);
            return;
        }
        long left = limit;
        for (Cells.Heap h : cells.lying(cell)) {
            if (left <= 0)
                break;
            Key k = h.key();
            if (!wanted.test(k))
                continue;
            int had = h.count(), n = (int) Math.min(left, had);
            h.setCount(had - n);
            left -= n;
            taken.accept(k, (long) n);
        }
    }

    @Override
    public void pickUp(Pos cell, Predicate<Key> wanted, BiConsumer<Key, Long> taken) {
        if (!cells.isLoaded(cell))
            return;
        take(cell, wanted, Long.MAX_VALUE, false, taken);
        Key k = cells.block(cell);
        if (k != null && wanted.test(k) && cells.remove(cell))
            taken.accept(k, 1L);
    }

    @Override
    public void signal(Pos pos, int strength, int ticks) {
        RemoteSignal.send(world, pos, strength, ticks);
    }

    @Override
    public String lastClick() {
        return lastClick;
    }
}
