package com.lumina.ae2_gvt.storage;

import com.lumina.bridge.content.Cell;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * A cell with so many bytes, with AE2's rules for them ({@link CellSpace}), for its lists and its cards.
 *
 * @param only  what goes in; null for anything
 * @param parts what it comes apart into
 */
record SizedCell(String look, double drain, CellSpace room, @Nullable Predicate<Key> only, List<String> parts, List<Text> hint, @Nullable String cards) implements Cell {
    @Override
    public CellSpace room() {
        return room.maxKeys() > 0 ? room : new CellSpace(room.totalBytes(), room.bytesPerKey(), com.lumina.ae2_gvt.Settings.CELL_TYPES.number());
    }

    @Override
    public boolean isListed() {
        return true;
    }

    @Override
    public Open open(Held held) {
        return new Inside(held);
    }

    private final class Inside implements Open {
        private final Held held;
        private final Rules rules;
        /** with the card that shares the room out, between how many kinds of things; else 0 */
        private final int shares;
        /** the amounts of each sort together */
        private final Map<Object, Long> stored = new HashMap<>();
        private final Map<Object, Integer> perByte = new HashMap<>();

        Inside(Held held) {
            this.held = held;
            this.rules = held.rules();
            shares = !rules.shares() ? 0 : rules.listed() > 0 && !rules.isFuzzy() && !rules.isInverted() ? Math.min(rules.listed(), room().maxKeys()) : room().maxKeys();
            held.amounts().forEach(this::count);
        }

        private void count(Key key, long amount) {
            Object sort = held.sort(key);
            stored.merge(sort, amount, Long::sum);
            perByte.computeIfAbsent(sort, s -> held.perByte(key));
        }

        private int types() {
            return held.amounts().size();
        }

        private long amountBytes() {
            long bytes = 0;
            for (Map.Entry<Object, Long> each : stored.entrySet())
                bytes += CellSpace.bytes(each.getValue(), perByte.get(each.getKey()));
            return bytes;
        }

        private long roomFor(Key key) {
            int perByte = held.perByte(key);
            Long there = held.amounts().get(key);
            long fits = room().room(types(), amountBytes(), there == null, stored.getOrDefault(held.sort(key), 0L), perByte);
            return shares == 0 ? fits : Math.min(fits, Math.max(0, room().evenShare(shares, perByte) - (there == null ? 0 : there)));
        }

        @Override
        public long insert(Key key, long amount, boolean simulate) {
            if (amount <= 0 || only != null && !only.test(key) || !rules.lets(key) || !held.mayHold(key))
                return 0;
            long in = Math.min(amount, roomFor(key));
            if (in > 0 && !simulate) {
                held.set(key, held.amounts().getOrDefault(key, 0L) + in);
                count(key, in);
            }
            // of what the cell is for: what is listed, else what it holds
            return rules.voids() && (rules.listed() > 0 || in > 0 || held.amounts().containsKey(key)) ? amount : in;
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            long there = held.amounts().getOrDefault(key, 0L), out = Math.min(amount, there);
            if (out <= 0)
                return 0;
            if (!simulate) {
                held.set(key, there - out);
                count(key, -out);
            }
            return out;
        }

        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            held.amounts().forEach(each);
        }

        @Override
        public State state() {
            if (types() == 0)
                return State.EMPTY;
            long free = room().free(types(), amountBytes());
            return free <= 0 ? State.FULL : free > room().bytesPerKey() && types() < room().maxKeys() ? State.SOME : State.NO_NEW;
        }

        @Override
        public Space space() {
            return new Space(room().used(types(), amountBytes()), room().totalBytes(), types(), room().maxKeys());
        }
    }
}
