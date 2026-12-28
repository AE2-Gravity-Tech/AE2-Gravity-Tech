package com.lumina.bridge.key;

/** Items for tests without a game. */
public final class PlainKeys {
    private PlainKeys() {
    }

    public static Key item(String id) {
        return new Key(Key.Kind.ITEM, id, "", 1, 64, id, () -> id, () -> "item", Key::equals);
    }
}
