package com.lumina.bridge.key;

/** Neutral handles for executor tests without a running game. */
public final class TestKeys {
    private TestKeys() {
    }

    public static Key item(int id) {
        return new Key(Key.Kind.ITEM, "test:" + id, "", 1, 64, id, () -> "item", () -> "item", Key::equals);
    }

    /** The same item with other data on it, as a worn tool has. */
    public static Key item(int id, String data) {
        return new Key(Key.Kind.ITEM, "test:" + id, "", 1, 64, id + data, () -> "item", () -> "item", (a, b) -> a.id().equals(b.id()));
    }
}
