package com.lumina.bridge.screen;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A page and its desk with only packets of bytes between them. */
class PageLineTest {
    private final List<byte[]> toPlayer = new ArrayList<>(), toServer = new ArrayList<>();
    private final List<String> heard = new ArrayList<>(), asked = new ArrayList<>();
    private boolean near = true;
    private Consumer<@Nullable Data> tell;

    private record Ends(List<byte[]> to) implements PageLine.Ends {
        @Override
        public byte[] pack(Data data) {
            return data.getString("text").getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public Data unpack(byte[] bytes) {
            return new Data().putString("text", new String(bytes, StandardCharsets.UTF_8));
        }

        @Override
        public void send(byte[] packet) {
            assertTrue(packet.length < 32_000, "one packet of the old versions");
            to.add(packet);
        }
    }

    private static final Player PLAYER = new Player() {
        @Override
        public void hold(Key key, int count) {
        }

        @Override
        public void letGo(int count) {
        }

        @Override
        public int store(Key key, int count) {
            return 0;
        }

        @Override
        public int fetch(Key key, int count) {
            return 0;
        }

        public UUID id() { return new UUID(1, 2); }
        public void tell(Text text) { }
        public void hint(Text text) { }
        public boolean isSneaking() { return false; }
        public int holdingCount() { return 0; }
        public com.lumina.bridge.network.NetworkPattern.Stack holdingInside() { return null; }
        public void mark(String name, java.util.List<com.lumina.bridge.effect.Mark> marks, int ticks) { }
        public Key holding() { return null; }
        public void open(ScreenSpec screen, Site machine) { }
        public void open(PageSpec page, Site machine) { }
    };

    private PageSpec spec() {
        return new PageSpec("test", site -> new Desk() {
            @Override
            public void opened(Player player, Consumer<Data> tell) {
                tell.accept(new Data().putString("text", "x".repeat(100_000)));
            }

            @Override
            public void told(Data said) {
                asked.add(said.getString("text"));
            }
        }, () -> new Page() {
            @Override
            public void opened(Window window) {
            }

            @Override
            public void told(Data said) {
                heard.add(said.getString("text"));
            }

            @Override
            public void draw(Brush brush, int mouseX, int mouseY) {
            }
        });
    }

    private void deliver() {
        toPlayer.forEach(p -> PageLine.fromServer(p, new Ends(toServer), (page, tell) -> this.tell = tell));
        toPlayer.clear();
        toServer.forEach(p -> PageLine.fromPlayer(PLAYER.id(), p));
        toServer.clear();
    }

    @Test
    void longThingsArriveWholeAndNothingAfterItIsClosed() {
        PageSpec page = spec();
        PageLine.add(page);
        PageLine.open(PLAYER, page, (com.lumina.bridge.content.Site) null, () -> near, new Ends(toPlayer));
        assertTrue(toPlayer.size() > 3);
        deliver();
        assertNotNull(tell);
        assertEquals(List.of("x".repeat(100_000)), heard);
        String some = "字".repeat(25_000);
        tell.accept(new Data().putString("text", some));
        deliver();
        assertEquals(List.of(some), asked);

        // another opening: what the first page still says is not for the new desk
        Consumer<@Nullable Data> old = tell;
        PageLine.open(PLAYER, page, (com.lumina.bridge.content.Site) null, () -> near, new Ends(toPlayer));
        old.accept(new Data().putString("text", "late"));
        toServer.forEach(p -> PageLine.fromPlayer(PLAYER.id(), p));
        toServer.clear();
        assertEquals(1, asked.size());
        deliver();
        tell.accept(new Data().putString("text", "now"));
        deliver();
        assertEquals("now", asked.get(1));

        near = false;
        tell.accept(new Data().putString("text", "from afar"));
        deliver();
        near = true;
        tell.accept(new Data().putString("text", "and back"));
        deliver();
        assertEquals(2, asked.size());
    }
}
