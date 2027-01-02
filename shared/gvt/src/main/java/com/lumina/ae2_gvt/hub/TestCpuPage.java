package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.screen.Brush;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.Field;
import com.lumina.bridge.screen.Page;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.Window;

import java.util.function.Consumer;

/** Where the test hub's two amounts are typed: "3E", "2e18", "5K", plain digits of any length; nothing is without limit. What is typed counts at once. */
final class TestCpuPage implements Page {
    static final PageSpec PAGE = new PageSpec("dummy_twinstar_cpu", Amounts::new, TestCpuPage::new);
    private static final int WIDE = 220, HIGH = 78, LEFT = 10, FIELD = 70, ROW = 20, LONGEST = 30_000;
    private static final int EDGE = 0xFF413F54, PLATE = 0xFFC9CAD6, SHINE = 0xFFF2F2F2, BACK = 0xFF3C3E4E, WRONG = 0xFFB0601C;
    private static final String[] NAMES = {TestCpu.CAPACITY, TestCpu.PARALLEL};

    private record Amounts(Site site, Player[] who) implements Desk {
        Amounts(Site site) {
            this(site, new Player[1]);
        }

        private TestCpu cpu() {
            return (TestCpu) site.world().machine(site.pos());
        }

        @Override
        public void opened(Player player, Consumer<Data> tell) {
            who[0] = player;
            Data out = new Data();
            cpu().save(out);
            tell.accept(new Data().putString(NAMES[0], out.getString(NAMES[0])).putString(NAMES[1], out.getString(NAMES[1])));
        }

        @Override
        public void told(Data said) {
            if (said.contains(NAMES[0]) && said.getString(NAMES[0]).length() <= LONGEST && said.getString(NAMES[1]).length() <= LONGEST)
                cpu().set(said.getString(NAMES[0]), said.getString(NAMES[1]));
            else if (said.getBoolean("back"))
                cpu().open(who[0]);
        }
    }

    private Window window;
    private final Field[] fields = new Field[2];
    private int at, left, top;

    @Override
    public void opened(Window window) {
        this.window = window;
        for (int i = 0; i < 2; i++)
            fields[i] = new Field(window, LONGEST, HubPanel.UNLIMITED, text -> true);
        focus(0);
        window.typing(true);
    }

    private void focus(int to) {
        at = to;
        for (int i = 0; i < 2; i++)
            fields[i].focus(i == to);
    }

    @Override
    public void told(Data said) {
        for (int i = 0; i < 2; i++)
            fields[i].text(said.getString(NAMES[i]).equals("0") ? "" : said.getString(NAMES[i]));
    }

    private void send() {
        window.tell(new Data().putString(NAMES[0], fields[0].text()).putString(NAMES[1], fields[1].text()));
    }

    private static int row(int i) {
        return 24 + i * ROW;
    }

    @Override
    public void draw(Brush g, int mouseX, int mouseY) {
        left = (window.width() - WIDE) / 2;
        top = (window.height() - HIGH) / 2;
        g.fill(0, 0, window.width(), window.height(), 0xC0101010);
        g.to(left, top, 1);
        g.fill(0, 0, WIDE, HIGH, EDGE);
        g.fill(1, 1, WIDE - 2, HIGH - 2, SHINE);
        g.fill(2, 2, WIDE - 3, HIGH - 3, PLATE);
        g.text(window.cut(window.words(Text.of("block.ae2_gvt.dummy_twinstar_cpu")), WIDE - 2 * LEFT), LEFT, 8, EDGE);
        for (int i = 0; i < 2; i++) {
            g.text(window.words(Text.of("gui.ae2_gvt.dummy_cpu." + NAMES[i])), LEFT, row(i) + 4, EDGE);
            g.fill(FIELD, row(i), WIDE - FIELD - LEFT, 15, TestCpu.read(fields[i].text()) == null ? WRONG : EDGE);
            g.fill(FIELD + 1, row(i) + 1, WIDE - FIELD - LEFT - 2, 13, BACK);
            fields[i].draw(g, FIELD + 5, row(i) + 4, WIDE - FIELD - LEFT - 10);
        }
        g.text(window.words(Text.of("gui.ae2_gvt.dummy_cpu.unlimited_hint")), LEFT, HIGH - 13, EDGE);
        g.back();
    }

    @Override
    public void pressed(double x, double y, int button) {
        for (int i = 0; i < 2; i++)
            if (x >= left + FIELD && x < left + WIDE - LEFT && y >= top + row(i) && y < top + row(i) + 15) {
                focus(i);
                fields[i].pressedAt(x - left - FIELD - 5);
            }
    }

    @Override
    public void pressed(Press key) {
        if (key == Press.UP || key == Press.DOWN)
            focus(1 - at);
        else if (key == Press.ENTER)
            escaped();
        else if (fields[at].pressed(key))
            send();
    }

    @Override
    public void typed(String text) {
        fields[at].typed(text);
        send();
    }

    @Override
    public boolean escaped() {
        send();
        window.tell(new Data().putBoolean("back", true));
        return true;
    }
}
