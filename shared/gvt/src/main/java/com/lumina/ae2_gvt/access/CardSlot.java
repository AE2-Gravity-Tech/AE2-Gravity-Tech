package com.lumina.ae2_gvt.access;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** Room for one crafting card. */
final class CardSlot implements ItemSlots {
    private final Runnable changed;
    private @Nullable Key card;

    CardSlot(Runnable changed) {
        this.changed = changed;
    }

    boolean isThere() {
        return card != null;
    }

    void load(boolean there) {
        card = there ? Access.items.craftingCard() : null;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public @Nullable Key key(int slot) {
        return card;
    }

    @Override
    public int count(int slot) {
        return card == null ? 0 : 1;
    }

    @Override
    public int limit(int slot) {
        return 1;
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        if (card != null || amount <= 0 || !key.equals(Access.items.craftingCard()))
            return 0;
        if (!simulate) {
            card = key;
            changed.run();
        }
        return 1;
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        if (card == null || amount <= 0)
            return 0;
        if (!simulate) {
            card = null;
            changed.run();
        }
        return 1;
    }

    /** One lies there: another card would do as well. */
    @Override
    public boolean takes(int slot, Key key) {
        return key.equals(Access.items.craftingCard());
    }

    @Override
    public boolean accepts(int slot) {
        return true;        // nothing else gets in
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        return insert(0, key, amount, simulate);
    }

    @Override
    public Object source() {
        return this;
    }
}
