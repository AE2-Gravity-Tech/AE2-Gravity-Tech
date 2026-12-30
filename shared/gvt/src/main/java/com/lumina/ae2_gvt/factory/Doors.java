package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** What pipes see of a machine: its inputs, to put in only, then its outputs, to take out only. */
final class Doors {
    private final Holding in, out;
    final ItemSlots items = new Slots();
    final FluidTanks fluids = new Tanks();

    Doors(Holding in, Holding out) {
        this.in = in;
        this.out = out;
    }

    private Holding of(int slot) {
        return slot < in.size() ? in : out;
    }

    private int at(int slot) {
        return slot < in.size() ? slot : slot - in.size();
    }

    private @Nullable Key key(int slot, Key.Kind kind) {
        Key key = of(slot).key(at(slot));
        return key != null && key.kind() == kind ? key : null;
    }

    private int amount(int slot, Key.Kind kind) {
        return key(slot, kind) == null ? 0 : (int) Math.min(Integer.MAX_VALUE, of(slot).amount(at(slot)));
    }

    private final class Slots implements ItemSlots {
        @Override
        public int size() {
            return in.size() + out.size();
        }

        @Override
        public @Nullable Key key(int slot) {
            return Doors.this.key(slot, Key.Kind.ITEM);
        }

        @Override
        public int count(int slot) {
            return amount(slot, Key.Kind.ITEM);
        }

        @Override
        public int limit(int slot) {
            return (int) Holding.MOST;
        }

        @Override
        public boolean accepts(int slot) {
            return slot < in.size();
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            return slot < in.size() && amount > 0 && key.kind() == Key.Kind.ITEM ? (int) in.insert(slot, key, amount, simulate) : 0;
        }

        @Override
        public int insert(Key key, int amount, boolean simulate) {
            return amount > 0 && key.kind() == Key.Kind.ITEM ? (int) in.insert(key, amount, simulate) : 0;
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            return slot < in.size() || key(slot) == null ? 0 : (int) out.extract(at(slot), amount, simulate);
        }

        @Override
        public void set(int slot, @Nullable Key key, int count) {
            of(slot).extract(at(slot), of(slot).amount(at(slot)), false);
            if (key != null)
                insert(slot, key, count, false);
        }

        @Override
        public Object source() {
            return in;
        }
    }

    private final class Tanks implements FluidTanks {
        @Override
        public int size() {
            return in.size() + out.size();
        }

        @Override
        public @Nullable Key key(int tank) {
            return Doors.this.key(tank, Key.Kind.FLUID);
        }

        @Override
        public int amount(int tank) {
            return Doors.this.amount(tank, Key.Kind.FLUID);
        }

        @Override
        public boolean accepts(int tank) {
            return tank < in.size();
        }

        @Override
        public int fill(Key key, int amount, boolean simulate) {
            return amount > 0 && key.kind() == Key.Kind.FLUID ? (int) in.insert(key, amount, simulate) : 0;
        }

        @Override
        public int drain(Key key, int amount, boolean simulate) {
            int drained = 0;
            for (int i = 0; i < out.size() && drained < amount; i++)
                if (key.equals(out.key(i)))
                    drained += (int) out.extract(i, amount - drained, simulate);
            return drained;
        }

        @Override
        public Object source() {
            return in;
        }
    }
}
