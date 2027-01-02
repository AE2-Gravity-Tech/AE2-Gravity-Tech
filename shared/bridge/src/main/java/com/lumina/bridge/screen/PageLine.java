package com.lumina.bridge.screen;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * What goes between a {@link Page} and its {@link Desk}. A version only carries packets of bytes; what is too long for one goes in several. Each
 * opening has a number, so that nothing late reaches the page after it.
 */
public final class PageLine {
    /** The old versions take no more in one packet from a player. */
    private static final int PART = 30_000;
    private static final int MOST_FROM_PLAYER = 1 << 20, MOST_FROM_SERVER = 1 << 25;
    private static final byte OPEN = 0, TELL = 1, CLOSE = 2, KEY = 3, ASK = 4;

    /** How a version writes a tree of values, and sends a packet to the other side. */
    public interface Ends {
        byte[] pack(Data data) throws IOException;

        Data unpack(byte[] bytes) throws IOException;

        void send(byte[] packet);
    }

    private static final Map<String, PageSpec> PAGES = new LinkedHashMap<>();

    private PageLine() {
    }

    /** While the game starts. */
    public static void add(PageSpec page) {
        PAGES.put(page.id(), page);
    }

    private static void send(Ends ends, byte kind, int number, String page, @Nullable Data data) {
        try {
            byte[] all = data == null ? new byte[0] : ends.pack(data);
            for (int from = 0; from == 0 || from < all.length; from += PART) {
                int length = Math.min(PART, all.length - from);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream(length + 64);
                DataOutputStream out = new DataOutputStream(bytes);
                out.writeByte(kind);
                out.writeInt(number);
                out.writeUTF(page);
                out.writeBoolean(from + length >= all.length);
                out.write(all, from, length);
                ends.send(bytes.toByteArray());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One end: puts the parts together again. */
    private static final class Ear {
        private final int most;
        private final ByteArrayOutputStream parts = new ByteArrayOutputStream();

        Ear(int most) {
            this.most = most;
        }

        /** Null until the last part is here, and for nonsense. */
        @Nullable Data hear(Ends ends, DataInputStream in, boolean last) throws IOException {
            byte[] some = new byte[in.available()];
            in.readFully(some);
            if (parts.size() + some.length > most) {
                parts.reset();
                throw new IOException("too long");
            }
            parts.write(some);
            if (!last)
                return null;
            byte[] all = parts.toByteArray();
            parts.reset();
            return all.length == 0 ? new Data() : ends.unpack(all);
        }
    }

    /** From the player's computer: a key was pressed, or, with a place, a block picked there. */
    public static byte[] key(@Nullable String id, com.lumina.bridge.@Nullable Pos at) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeByte(KEY);
            out.writeUTF(id == null ? "" : id);
            out.writeBoolean(at != null);
            if (at != null)
                out.writeLong(at.packed());
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** False when it is another packet. */
    public static boolean isKey(byte[] packet, BiConsumer<String, com.lumina.bridge.@Nullable Pos> pressed) {
        if (packet.length == 0 || packet[0] != KEY)
            return false;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(packet, 1, packet.length - 1))) {
            String id = in.readUTF();
            pressed.accept(id, in.readBoolean() ? new com.lumina.bridge.Pos(in.readLong()) : null);
        } catch (IOException e) {
            // no game of ours says that
        }
        return true;
    }

    /** From the player's computer, for {@link Beside}; false when it is too long. */
    public static boolean ask(Ends ends, Data data) {
        try {
            byte[] said = ends.pack(data), all = new byte[said.length + 1];
            if (all.length > PART)
                return false;
            all[0] = ASK;
            System.arraycopy(said, 0, all, 1, said.length);
            ends.send(all);
            return true;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** False when it is another packet. */
    public static boolean isAsk(byte[] packet, Ends ends, Consumer<Data> asked) {
        if (packet.length == 0 || packet[0] != ASK)
            return false;
        try {
            asked.accept(ends.unpack(java.util.Arrays.copyOfRange(packet, 1, packet.length)));
        } catch (IOException e) {
            // no game of ours says that
        }
        return true;
    }

    // ── on the server ──

    private record Open(int number, Desk desk, Ends ends, BooleanSupplier near, Ear ear) {
    }

    private static final Map<UUID, Open> OPEN_DESKS = new HashMap<>();
    private static int next;

    /** @param near false once the player may not use the machine any more, or is gone */
    public static void open(Player player, PageSpec page, Site machine, BooleanSupplier near, Ends ends) {
        open(player, page, page.desk().apply(machine), near, ends);
    }

    /** The same with a desk of its own, for one that is opened from elsewhere. */
    public static void open(Player player, PageSpec page, Desk desk, BooleanSupplier near, Ends ends) {
        Open open = new Open(++next, desk, ends, near, new Ear(MOST_FROM_PLAYER));
        OPEN_DESKS.values().removeIf(other -> !other.near.getAsBoolean());      // of players who are gone
        OPEN_DESKS.put(player.id(), open);
        send(ends, OPEN, open.number, page.id(), null);
        open.desk.opened(player, data -> {
            if (OPEN_DESKS.get(player.id()) == open)
                send(ends, TELL, open.number, "", data);
        });
    }

    /** A packet from a player. Server thread. */
    public static void fromPlayer(UUID player, byte[] packet) {
        Open open = OPEN_DESKS.get(player);
        if (open == null)
            return;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(packet))) {
            byte kind = in.readByte();
            if (in.readInt() != open.number)
                return;
            in.readUTF();
            boolean last = in.readBoolean();
            if (kind == CLOSE || !open.near.getAsBoolean()) {
                OPEN_DESKS.remove(player);
                return;
            }
            Data said = open.ear.hear(open.ends, in, last);
            if (said != null)
                open.desk.told(said);
        } catch (IOException e) {
            OPEN_DESKS.remove(player);      // no page of ours says that
        }
    }

    // ── on the player's computer ──

    private static @Nullable Page page;
    private static int number;
    private static final Ear EAR = new Ear(MOST_FROM_SERVER);

    /** @param show opens it: the page, and what tells its desk something (null: it is closed) */
    public static void fromServer(byte[] packet, Ends ends, BiConsumer<Page, Consumer<@Nullable Data>> show) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(packet))) {
            byte kind = in.readByte();
            int of = in.readInt();
            String id = in.readUTF();
            boolean last = in.readBoolean();
            if (kind == OPEN && PAGES.containsKey(id)) {
                Page made = PAGES.get(id).page().get();
                page = made;
                number = of;
                EAR.parts.reset();
                show.accept(made, data -> {
                    send(ends, data == null ? CLOSE : TELL, of, "", data);
                    if (data == null && page == made)
                        page = null;
                });
            } else if (kind == TELL && of == number && page != null) {
                Data said = EAR.hear(ends, in, last);
                if (said != null)
                    page.told(said);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
