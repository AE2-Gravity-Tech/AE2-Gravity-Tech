package com.lumina.ae2_gvt.tools;

import com.lumina.bridge.Platform;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Typed;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.bridge.recipe.Gather;
import com.lumina.twinstar.network.NetworkEngine;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * For those who work on the engine and the structures, for operators only:
 * <ul>
 *   <li>/twinstar status: what the engine is at on each network with a hub; /twinstar debug true|false: its detailed log;</li>
 *   <li>/twinstar dump_network [file]: what the engine works on, for the offline benchmark; /twinstar dump_recipes [file]: every recipe there is;</li>
 *   <li>/twinstar gen_patterns &lt;pos&gt; …: every recipe as a pattern, into a block;</li>
 *   <li>/lmb list, /lmb info &lt;pos&gt;, /lmb form &lt;pos&gt;: the large structures of a world.</li>
 * </ul>
 */
public final class Tools {
    static final String SAYS = "twinstar.tools.";
    private static final int MOST_WAITING = 20;
    static Platform game;

    private Tools() {
    }

    public static void register(Registrar registrar) {
        registrar.typed("twinstar status", (world, at, who, rest) -> status(who));
        registrar.typed("twinstar debug", (world, at, who, rest) -> debug(who, rest));
        registrar.typed("twinstar dump_network", (world, at, who, rest) -> NetworkDump.run(who, rest));
        registrar.typed("twinstar dump_recipes", (world, at, who, rest) -> RecipeDump.run(who, rest));
        registrar.typed("twinstar gen_patterns", PatternGen::run);
        registrar.typed("lmb list", (world, at, who, rest) -> StructureTools.list(world, who));
        registrar.typed("lmb info", (world, at, who, rest) -> StructureTools.info(world, at, who, rest));
        registrar.typed("lmb form", (world, at, who, rest) -> StructureTools.form(world, at, who, rest));
    }

    public static void start(Platform platform) {
        game = platform;
        platform.structures().watch("tools", (world, dirty) -> new Ticks(world));
    }

    /** One world's ticks are the server's. */
    private record Ticks(World world) implements Structures.Watcher {
        private boolean isFirst() {
            return world.name().equals("minecraft:overworld");
        }

        @Override
        public void tick() {
            if (!isFirst())
                return;
            Gather.serverTick();
            PatternGen.tick();
        }

        @Override
        public void closed() {
            if (!isFirst())
                return;
            Gather.forget();
            PatternGen.forget();
        }

        @Override
        public void load(Data saved) {
        }

        @Override
        public void save(Data out) {
        }

        @Override
        public void changed(Pos pos, Structures.Block now) {
        }

        @Override
        public void loaded(int chunkX, int chunkZ) {
        }
    }

    static Text of(String key, Object... with) {
        return Text.of(SAYS + key, with);
    }

    // ── what was typed ──

    /** What is left of a line after the words that are taken from it. */
    static final class Words {
        private String rest;

        Words(String rest) {
            this.rest = rest.trim();
        }

        String rest() {
            return rest;
        }

        String next() {
            String[] parts = rest.split("\\s+", 2);
            rest = parts.length > 1 ? parts[1] : "";
            return parts[0];
        }

        /** Three numbers, or "~" and "~2" from where who typed them stands; null for anything else, and then nothing is taken. */
        @Nullable Pos pos(Pos at) {
            String[] parts = rest.split("\\s+", 4);
            int[] from = {at.x(), at.y(), at.z()}, out = new int[3];
            if (parts.length < 3)
                return null;
            for (int i = 0; i < 3; i++) {
                if (!parts[i].matches("~?-?[0-9]{1,8}|~"))
                    return null;
                String number = parts[i].replace("~", "");
                out[i] = (parts[i].startsWith("~") ? from[i] : 0) + (number.isEmpty() ? 0 : Integer.parseInt(number));
            }
            rest = parts.length > 3 ? parts[3] : "";
            return Pos.of(out[0], out[1], out[2]);
        }
    }

    /** Where a dump goes: the file that was named, or one beside the world. */
    static Path file(String rest, String usual) {
        return rest.isEmpty() ? game.configFolder().toAbsolutePath().getParent().resolve("twinstar").resolve(usual) : Path.of(rest);
    }

    /** Plain things by their id; others with all that is on them, so that a dump tells them apart as the engine does. */
    static String name(Key key) {
        Key plain = key.kind() == Key.Kind.ITEM ? game.items().named(key.id()) : null;
        return key.equals(plain) ? key.id() : game.items().write(key).toString();
    }

    // ── the engine ──

    private static void status(Typed.Asker who) {
        List<NetworkEngine> all = NetworkEngine.withHub();
        if (all.isEmpty())
            who.say(of("no_hub"));
        for (NetworkEngine engine : all) {
            var now = engine.theoryStatus();
            String where = engine.place() == null ? "?" : engine.place().dimension() + " " + engine.place().pos().toShortString();
            who.say(now.version() < 0 ? of("status.unbuilt", where) : of("status.layer", where, now.version(), now.items(), now.patterns(), now.loops()));
            var flush = engine.lastFlush();
            if (flush != null)
                who.say(of(flush.rebuilt() ? "status.rebuilt" : "status.updated", String.format(java.util.Locale.ROOT, "%.1f", flush.nanos() / 1e6), flush.processed(), engine.secondsSinceFlush()));
            who.say(of(now.upToDate() && now.queued() == 0 ? "status.idle" : "status.busy", now.queued()));
            who.say(of("status.jobs", engine.jobs().size(), of(NetworkEngine.isDebugging() ? "on" : "off")));
            var waiting = engine.waiting();
            int shown = 0;
            for (var each : waiting.entrySet())
                if (shown++ < MOST_WAITING)
                    who.say(of("status.waiting", each.getKey(), each.getKey().id(), each.getValue(), engine.amountOf(each.getKey())));
            if (shown > MOST_WAITING)
                who.say(of("status.more", shown - MOST_WAITING));
        }
    }

    private static void debug(Typed.Asker who, String rest) {
        if (!rest.equals("true") && !rest.equals("false")) {
            who.fail(of("debug.usage"));
            return;
        }
        NetworkEngine.debug(rest.equals("true"));
        who.say(of("debug." + rest));
    }
}
