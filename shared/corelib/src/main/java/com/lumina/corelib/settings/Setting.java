package com.lumina.corelib.settings;

import org.jetbrains.annotations.Nullable;

/** One number or switch of a {@link SettingsFile}. It may be asked at any time, from any thread. */
public final class Setting {
    enum Kind {
        WHOLE, REAL, FLAG
    }

    /** Both, since a long is not exact as a double. */
    private record Value(long whole, double real) {
    }

    private final SettingsFile file;
    private final String name, about;
    private final Kind kind;
    private final Value usual;
    private final double least, most;
    private volatile Value own;
    private volatile @Nullable Value told;

    Setting(SettingsFile file, String name, Kind kind, long usual, double usualReal, double least, double most, String about) {
        this.file = file;
        this.name = name;
        this.kind = kind;
        this.usual = new Value(usual, usualReal);
        this.least = least;
        this.most = most;
        this.about = about;
        own = this.usual;
    }

    private Value value() {
        Value said = told;
        return said != null ? said : own;
    }

    public long whole() {
        return value().whole;
    }

    public int number() {
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value().whole));
    }

    public double real() {
        return value().real;
    }

    public boolean on() {
        return value().whole != 0;
    }

    /** Changed by the player, and kept. */
    public void set(long now) {
        own = new Value(now, now);
        file.save();
    }

    public void set(boolean now) {
        set(now ? 1 : 0);
    }

    // ── for the file ──

    String name() {
        return name;
    }

    String about() {
        return about;
    }

    Kind kind() {
        return kind;
    }

    String text() {
        return text(own);
    }

    String usualText() {
        return text(usual);
    }

    private String text(Value value) {
        return kind == Kind.FLAG ? String.valueOf(value.whole != 0) : kind == Kind.WHOLE ? String.valueOf(value.whole) : String.valueOf(value.real);
    }

    String rangeText() {
        return kind == Kind.WHOLE ? (long) least + " ~ " + (long) most : least + " ~ " + most;
    }

    /** Null when that is none, or outside the range. */
    private @Nullable Value parse(@Nullable String text) {
        if (text == null)
            return null;
        String plain = text.replace("_", "").replace("\"", "").trim();
        try {
            if (kind == Kind.FLAG)
                return plain.equals("true") ? new Value(1, 1) : plain.equals("false") ? new Value(0, 0) : null;
            Value read = kind == Kind.WHOLE ? new Value(Long.parseLong(plain), Long.parseLong(plain)) : new Value((long) Double.parseDouble(plain), Double.parseDouble(plain));
            return read.real >= least && read.real <= most ? read : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** False when it is the usual one instead. */
    boolean read(@Nullable String text) {
        Value read = parse(text);
        own = read != null ? read : usual;
        return read != null;
    }

    void told(@Nullable String text) {
        told = parse(text);
    }
}
