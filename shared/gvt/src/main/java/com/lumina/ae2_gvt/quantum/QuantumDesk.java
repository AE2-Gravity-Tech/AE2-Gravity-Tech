package com.lumina.ae2_gvt.quantum;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.network.Channels;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.PageSpec;

import java.util.function.Consumer;

/** The page of a quantum controller, on the server. The page asks again once a second. */
final class QuantumDesk implements Desk {
    static final PageSpec PAGE = new PageSpec("quantum_controller", site -> {
        throw new UnsupportedOperationException();
    }, QuantumPage::new);
    static final String ROLE = "role", FREQUENCY = "frequency", LINK = "link", SLAVES = "slaves", LEFT = "left", KNOWN = "known", NAME = "name", MASTERS = "masters", ASK = "ask";
    /** In the place of the channels left. */
    static final long ENDLESS = -1, OFFLINE = -2;
    private static final int MOST_KNOWN = 100;

    private final World world;
    private final Pos pos;
    private Consumer<Data> tell;

    QuantumDesk(World world, Pos pos) {
        this.world = world;
        this.pos = pos;
    }

    private void say() {
        Quantum.One one = Quantum.at(world, pos);
        if (one == null)
            return;
        DataList known = new DataList();
        Quantum.frequencies().forEach((name, counts) -> {
            if (known.size() < MOST_KNOWN)
                known.add(new Data().putString(NAME, name).putInt(MASTERS, counts[0]).putInt(SLAVES, counts[1]));
        });
        Channels channels = world.channels(pos);
        tell.accept(new Data().putInt(ROLE, one.role.ordinal()).putString(FREQUENCY, one.frequency).putInt(LINK, one.link.ordinal()).putInt(SLAVES, one.slaves).put(KNOWN, known)
                .putLong(LEFT, channels == null || !channels.online() ? OFFLINE : channels.all() < 0 ? ENDLESS : Math.max(0, channels.all() - channels.used())));
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.tell = tell;
        say();
    }

    @Override
    public void told(Data said) {
        Quantum.One one = Quantum.at(world, pos);
        if (one == null)
            return;
        if (said.contains(ROLE)) {
            int role = said.getInt(ROLE);
            if (role >= 0 && role < Quantum.Role.values().length && one.role.ordinal() != role)
                Quantum.role(one, Quantum.Role.values()[role]);
        }
        if (said.contains(FREQUENCY))
            Quantum.frequency(one, said.getString(FREQUENCY));
        say();
    }
}
