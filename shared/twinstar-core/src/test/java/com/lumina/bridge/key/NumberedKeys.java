package com.lumina.bridge.key;

/** Items as Minecraft 1.7.10 has them: one name for many, told apart by a number. */
public final class NumberedKeys {
    private NumberedKeys() {
    }

    public static Key item(String name, int number) {
        String variety = name + "@" + number;
        return new Key(Key.Kind.ITEM, name, variety, "", 1, 64, variety, () -> variety, () -> "item", Key::equals);
    }
}
