package com.lumina.twinstar.network;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Desk;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** The page of what is to be in stock, on the server. The page asks once a second; each change is answered at once. */
public final class RequestDesk implements Desk {
    /** What it is asked, and what it says. */
    public static final String ASKED = "asked", LOOK = "look", SET = "set", REMOVE = "remove", BACK = "back", WHAT = "what", TARGET = "target", BATCH = "batch", ON = "on",
            HUB = "hub", ALL = "all", STATE = "state", STOCK = "stock", PRODUCTS = "products";

    private final Supplier<@Nullable NetworkEngine> network;
    private final Consumer<Player> back;
    private Player player;
    private Consumer<Data> tell;
    private boolean named;

    /**
     * @param network asked each time: networks change while a page is open
     * @param back    opens again what the page was opened from
     */
    public RequestDesk(Supplier<@Nullable NetworkEngine> network, Consumer<Player> back) {
        this.network = network;
        this.back = back;
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.player = player;
        this.tell = tell;
        answer();
    }

    private void answer() {
        NetworkEngine engine = network.get();
        boolean hub = engine != null && engine.hasHub();
        Data out = new Data().putBoolean(HUB, hub);
        if (hub) {
            DataList all = new DataList();
            for (StockRequests.Request r : engine.requests().all())
                all.add(new Data().put(WHAT, engine.write(r.what)).putLong(TARGET, r.target()).putLong(BATCH, r.batch()).putBoolean(ON, r.isOn())
                        .putInt(STATE, r.state().ordinal()).putLong(STOCK, engine.amountOf(r.what)));
            out.put(ALL, all);
            if (!named) {       // once: there may be thousands
                named = true;
                DataList products = new DataList();
                for (Key product : engine.products())
                    if (!engine.isMark(product))
                        products.add(engine.write(product));
                out.put(PRODUCTS, products);
            }
        }
        tell.accept(out);
    }

    @Override
    public void told(Data said) {
        String asked = said.getString(ASKED);
        if (asked.equals(BACK)) {
            back.accept(player);
            return;
        }
        NetworkEngine engine = network.get();
        Key what = engine == null || !engine.hasHub() || !said.contains(WHAT) ? null : engine.read(said.getData(WHAT));
        if (what != null && asked.equals(SET))
            engine.requests().set(what, said.getLong(TARGET), said.getLong(BATCH), said.getBoolean(ON));
        else if (what != null && asked.equals(REMOVE))
            engine.requests().remove(what);
        answer();
    }
}
