package com.lumina.twinstar.client.beside;

import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Canvas;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * "Crafting done" notices at the top right of the window, like the game's own of advancements: the thing's picture, the amount and the time it took. Each slides in from
 * the right, stays five seconds and slides out; several stack downwards.
 */
public final class DoneNotices {
    private static final String DONE = "done", WHAT = "what", AMOUNT = "amount", SECONDS = "seconds";
    private static final int WIDTH = 160, HEIGHT = 32, SHOW_MILLIS = 5000, SLIDE_MILLIS = 600, MOST = 5;

    private static final class Notice {
        final Key what;
        final String amount;
        final long seconds;
        /** Not yet, while there is no room. */
        long since = -1;

        Notice(Key what, String amount, long seconds) {
            this.what = what;
            this.amount = amount;
            this.seconds = seconds;
        }
    }

    private final List<Notice> notices = new ArrayList<>();

    /** On the server. */
    public static Data say(Data what, String amount, long seconds) {
        return new Data().put(DONE, new Data().put(WHAT, what).putString(AMOUNT, amount).putLong(SECONDS, seconds));
    }

    public void told(Data data, Function<Data, @Nullable Key> read) {
        if (!data.contains(DONE))
            return;
        Data in = data.getData(DONE);
        Key what = read.apply(in.getData(WHAT));
        if (what != null)
            notices.add(new Notice(what, in.getString(AMOUNT), in.getLong(SECONDS)));
    }

    public void draw(Canvas to, int width) {
        if (notices.isEmpty())
            return;
        long now = System.currentTimeMillis();
        notices.removeIf(n -> n.since >= 0 && now - n.since > SHOW_MILLIS + SLIDE_MILLIS);
        for (int i = 0; i < Math.min(MOST, notices.size()); i++) {
            Notice notice = notices.get(i);
            if (notice.since < 0)
                notice.since = now;
            long at = now - notice.since;
            double in = Math.min(1, Math.min(at, SHOW_MILLIS + SLIDE_MILLIS - at) / (double) SLIDE_MILLIS);
            draw(to, notice, width - (int) Math.round(WIDTH * in * in), i * HEIGHT);
        }
    }

    private static void draw(Canvas to, Notice notice, int left, int top) {
        to.fill(left + 1, top, WIDTH - 2, HEIGHT, 0xFF000000);
        to.fill(left, top + 1, WIDTH, HEIGHT - 2, 0xFF000000);
        to.fill(left + 1, top + 1, WIDTH - 2, HEIGHT - 2, 0xFF555555);
        to.fill(left + 3, top + 3, WIDTH - 6, HEIGHT - 6, 0xFF212121);
        to.key(notice.what, left + 8, top + 8, 16);
        int text = left + 30, room = WIDTH - 36;
        to.text(Text.of("twinstar.job.done.title"), text, top + 7, 0xFFFFFF00);
        Text time = Text.plain(time(notice.seconds));
        to.text(time, left + WIDTH - 6 - to.width(time), top + 7, 0xFFA0A8C0);
        Text amount = Text.plain(" ×" + notice.amount), name = Text.of("%s", notice.what);
        int wide = Math.max(0, Math.min(to.width(name), room - to.width(amount)));
        to.text(name, text, top + 18, wide, 0xFFFFFFFF);
        to.text(amount, text + wide, top + 18, 0xFFFFFFFF);
    }

    static String time(long seconds) {
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
