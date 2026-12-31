package com.lumina.bridge.key;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lumina.bridge.data.Data;
import com.lumina.twinstar.algorithm.cache.Snapshot;
import com.lumina.twinstar.algorithm.cache.TheoryLayer;
import com.lumina.twinstar.algorithm.execution.ExecutionEnv;
import com.lumina.twinstar.algorithm.execution.HubState;
import com.lumina.twinstar.algorithm.execution.JobStore;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.execution.SaveCodec;
import com.lumina.twinstar.algorithm.execution.Stock;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.AmountArray;
import com.lumina.twinstar.algorithm.model.ByteUnits;
import com.lumina.twinstar.algorithm.model.Deadline;
import com.lumina.twinstar.algorithm.model.OrderMode;
import com.lumina.twinstar.algorithm.model.Overlay;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.algorithm.model.StockSnapshot;
import com.lumina.twinstar.algorithm.planning.OrderResult;
import com.lumina.twinstar.algorithm.planning.Plan;
import com.lumina.twinstar.algorithm.planning.Planner;
import com.lumina.bridge.port.PatternSite;
import com.lumina.bridge.port.PatternSites;

/** A network of maps: patterns whose "machine" gives the product back a tick later. Here for {@link Key}'s constructor. */
public final class EngineCheck {
    private static final Map<Key, Long> STORE = new HashMap<>();
    private static final Deque<Runnable> MACHINE = new ArrayDeque<>();
    private static final KeyIndex INDEX = new KeyIndex();
    private static final Map<String, Pattern> PATTERNS = new HashMap<>();
    private static HubState hub = new HubState();
    private static int ids;

    private EngineCheck() {
    }

    private static Key key(String id) {
        return new Key(Key.Kind.ITEM, id, "", 1, 64, id, () -> id, () -> "Items", (a, b) -> false);
    }

    private static int id(String name) {
        return INDEX.idOf(key(name));
    }

    /** "2 plank -> 4 stick" */
    private static Pattern pattern(TheoryLayer theory, String text) {
        String[] sides = text.split(" -> "), out = sides[1].split(" ");
        Pattern.Builder b = new Pattern.Builder().source(text).where(PatternLocation.EXTERNAL_PROCESS);
        for (String in : sides[0].split(", "))
            b.input(id(in.split(" ")[1]), Long.parseLong(in.split(" ")[0]));
        Pattern made = b.output(id(out[1]), Long.parseLong(out[0])).build(ids++);
        theory.addPattern(made);
        PATTERNS.put(text, made);
        return made;
    }

    private static ExecutionEnv env() {
        Stock store = new Stock() {
            @Override
            public Amount insert(Key key, Amount amount) {
                STORE.merge(key, amount.longValue(), Long::sum);
                return amount;
            }

            @Override
            public Amount extract(Key key, Amount amount) {
                long got = Math.min(STORE.getOrDefault(key, 0L), amount.longValue());
                STORE.merge(key, -got, Long::sum);
                return Amount.of(got);
            }

            @Override
            public boolean isInfinite(Key key) {
                return false;
            }
        };
        PatternSites sites = source -> PATTERNS.containsKey(source) ? Collections.singletonList(machine()) : Collections.<PatternSite>emptyList();
        return new ExecutionEnv(INDEX, store, (amount, simulate) -> amount, null, sites, Collections.emptyList(), Amount.of(4), System.nanoTime(), 50_000_000L, null);
    }

    private static PatternSite machine() {
        return new PatternSite() {
            @Override
            public int priority() {
                return 0;
            }

            @Override
            public boolean isBusy() {
                return false;
            }

            @Override
            public boolean isHub() {
                return false;
            }

            @Override
            public boolean push(Object source, List<Map<Key, Long>> inputs) {
                Pattern p = PATTERNS.get(source);
                for (int i = 0; i < p.inputCount(); i++)
                    expect(inputs.get(i).get(INDEX.key(p.inputItem(i))) == p.inputAmount(i).longValue(), "materials of " + source);
                MACHINE.add(() -> {
                    Amount made = p.outputAmount(0);
                    Amount kept = hub.onInsert(p.outputItem(0), made, System.nanoTime());
                    STORE.merge(INDEX.key(p.outputItem(0)), made.sub(kept).longValue(), Long::sum);
                });
                return true;
            }

            @Override
            public boolean equals(Object o) {
                return o != null && o.getClass() == getClass();
            }

            @Override
            public int hashCode() {
                return 1;
            }
        };
    }

    private static Plan plan(TheoryLayer theory, String what, long amount) {
        AmountArray stock = new AmountArray(INDEX.size());
        STORE.forEach((k, n) -> stock.set(INDEX.idOf(k), Amount.of(n)));
        StockSnapshot now = new StockSnapshot(stock, new BitSet());
        theory.applyStock(now);
        Snapshot snapshot = theory.flush();
        OrderResult r = Planner.order(snapshot, now, id(what), Amount.of(amount), OrderMode.EXACT, Amount.of(1_000_000), new Overlay(), Deadline.startingNow());
        Plan plan = ((OrderResult.Accepted) r).plan();
        if (plan.isComplete())
            expect(hub.submit(plan, snapshot, env()) != null, "submit");
        return plan;
    }

    private static void ticks(int most) {
        for (int i = 0; i < most && hub.holdsAnything(); i++) {
            hub.hubTick(env());
            for (int n = MACHINE.size(); n > 0; n--)
                MACHINE.poll().run();
        }
    }

    private static void expect(boolean holds, String what) {
        if (!holds)
            throw new AssertionError(what);
    }

    private static final SaveCodec CODEC = new SaveCodec() {
        @Override
        public Data writeKey(Key key) {
            return new Data().putString("id", key.id());
        }

        @Override
        public Key readKey(Data data) {
            return key(data.getString("id"));
        }

        @Override
        public Data writeSource(Object source) {
            return new Data().putString("text", (String) source);
        }

        @Override
        public Object readSource(Data data) {
            return data.getString("text");
        }
    };

    /** No class in the jar may need a newer Java than the game of that version runs on. */
    private static void readable(String jar, int newest) throws java.io.IOException {
        int classes = 0;
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(jar)) {
            for (java.util.zip.ZipEntry entry : Collections.list(zip.entries())) {
                if (!entry.getName().endsWith(".class") || entry.getName().startsWith("META-INF/versions/"))
                    continue;
                try (java.io.DataInputStream in = new java.io.DataInputStream(zip.getInputStream(entry))) {
                    in.readInt();
                    in.readUnsignedShort();
                    int major = in.readUnsignedShort();
                    expect(major <= newest, entry.getName() + " has class version " + major + ", newest allowed " + newest);
                }
                classes++;
            }
        }
        expect(classes > 100, "the engine is in the jar: " + classes + " classes");
        System.out.println(new java.io.File(jar).getName() + ": " + classes + " classes, all readable");
    }

    private static com.lumina.bridge.look.Looks looks;

    /** A formed hub as a player's computer sees it: the port above the controller looks like the pillar it stands in for. */
    private static void looks() {
        com.lumina.bridge.Pos hub = com.lumina.bridge.Pos.of(0, 0, 0), port = com.lumina.bridge.Pos.of(0, 1, 0);
        expect(looks.at(port, "ae2_gvt:hub_port") == null, "nothing is formed yet");
        looks.changed(hub, new com.lumina.bridge.data.Data().putString("definition", "ae2_gvt:hexagram_hub").putInt("transform", 0).putIntArray("params", new int[0]));
        expect("ae2_gvt:hub_pillar".equals(looks.at(port, "ae2_gvt:hub_port")), "the port looks like a pillar: " + looks.at(port, "ae2_gvt:hub_port"));
        looks.cleared();
        expect(looks.at(port, "ae2_gvt:hub_port") == null, "and then like itself");
    }

    /** The hub's shape is made as the content starts, so on this Java too; nothing is built. */
    private static final com.lumina.bridge.content.Structures NO_WORLD = (com.lumina.bridge.content.Structures) java.lang.reflect.Proxy.newProxyInstance(
            EngineCheck.class.getClassLoader(), new Class<?>[]{com.lumina.bridge.content.Structures.class}, (self, method, given) -> {
                if (method.getName().equals("named"))
                    return given[0];
                if (method.getName().equals("looks"))
                    looks = (com.lumina.bridge.look.Looks) given[0];
                else if (!method.getName().equals("watch"))
                    throw new AssertionError("asked for " + method + " without a world");
                return null;
            });

    /** args: the jar, the newest class version allowed in it */
    public static void main(String[] args) throws java.io.IOException {
        readable(args[0], Integer.parseInt(args[1]));
        List<String> said = new ArrayList<>();
        List<String> blocks = new ArrayList<>();
        com.lumina.bridge.ModContent.registerAll(new com.lumina.bridge.content.Registrar() {
            @Override
            public void item(com.lumina.bridge.content.ItemSpec spec) {
            }

            @Override
            public void block(com.lumina.bridge.content.BlockSpec spec) {
                blocks.add(spec.id());
            }

            @Override
            public void terminal(com.lumina.bridge.content.TerminalSpec spec) {
            }

            @Override
            public void part(com.lumina.bridge.content.PartSpec spec) {
            }

            @Override
            public void screen(com.lumina.bridge.screen.ScreenSpec spec) {
            }

            @Override
            public void command(String words, com.lumina.bridge.content.Command run) {
            }
        });
        if (!blocks.contains("twin_star_hub"))
            throw new AssertionError("the hub is not there: " + blocks);
        int started = com.lumina.bridge.ModContent.startAll(new com.lumina.bridge.Platform() {
            @Override
            public java.nio.file.Path configFolder() {
                return java.nio.file.Paths.get("build", "engineCheck");
            }

            @Override
            public com.lumina.bridge.content.Items items() {
                return null;        // only machines ask, and there is no world
            }

            @Override
            public com.lumina.bridge.content.Structures structures() {
                return NO_WORLD;
            }

            @Override
            public String minecraft() {
                return "(none)";
            }

            @Override
            public String ae2() {
                return "(none)";
            }

            @Override
            public void log(String message) {
                said.add(message);
            }

            @Override
            public void warn(String message, Throwable error) {
                said.add(message);
            }

            @Override
            public com.lumina.bridge.network.HostNode host(com.lumina.bridge.port.World world, com.lumina.bridge.Pos pos, com.lumina.bridge.network.NetworkHost host) {
                return null;
            }
        });
        expect(started == 1 && said.size() == 1 && said.get(0).endsWith("9223372036854775808"), "the content is found and starts: " + said);
        looks();
        TheoryLayer theory = new TheoryLayer();
        pattern(theory, "1 log -> 4 plank");
        pattern(theory, "2 plank -> 4 stick");
        pattern(theory, "3 plank, 2 stick -> 1 pickaxe");
        pattern(theory, "1 seed, 1 water -> 3 seed");      // a loop: makes more of what it eats
        STORE.put(key("log"), 100L);

        Plan plan = plan(theory, "pickaxe", 10);
        expect(plan.isComplete(), "a plan for 10 pickaxes");
        ticks(3);
        expect(hub.holdsAnything(), "still at work after three ticks");

        // out of the world and back
        while (!MACHINE.isEmpty())
            MACHINE.poll().run();
        Data saved = JobStore.save(hub, INDEX, CODEC, System.nanoTime(), job -> new Data());
        hub = new HubState();
        List<String> warnings = new ArrayList<>();
        JobStore.load(hub, saved, INDEX, CODEC, () -> ids++, ByteUnits.ITEMS, System.nanoTime(), warnings::add);
        expect(warnings.isEmpty(), "the save reads back: " + warnings);
        ticks(1000);
        expect(!hub.holdsAnything(), "done");
        expect(STORE.get(key("pickaxe")) == 10, "10 pickaxes, got " + STORE);
        // nothing lost and nothing for free: 1 log = 4 planks, 4 sticks = 2 planks
        long planks = STORE.get(key("log")) * 4 + STORE.getOrDefault(key("plank"), 0L) + 10 * 3 + (20 + STORE.getOrDefault(key("stick"), 0L)) / 2;
        expect(planks == 400, "wood adds up: " + STORE);

        STORE.put(key("seed"), 1L);
        STORE.put(key("water"), 50L);
        expect(plan(theory, "seed", 40).isComplete(), "a plan for a loop from one seed");
        ticks(1000);
        expect(STORE.get(key("seed")) >= 40, "seeds " + STORE);
        expect(!plan(theory, "pickaxe", 1_000).isComplete(), "too much is refused");
        System.out.println("engine check passed on Java " + System.getProperty("java.version") + ": " + STORE);
    }
}
