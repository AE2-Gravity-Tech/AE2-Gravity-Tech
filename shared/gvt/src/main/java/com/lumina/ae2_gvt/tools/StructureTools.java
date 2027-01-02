package com.lumina.ae2_gvt.tools;

import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Structures.Block;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Typed;
import com.lumina.bridge.port.World;
import com.lumina.lmb.core.Engine;
import com.lumina.lmb.core.Instance;
import com.lumina.lmb.core.Problem;
import com.lumina.lmb.world.Multiblocks;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/** What the structures of a world are at, as the library sees them: in its own words, as they are for who works on it. */
final class StructureTools {
    private static final int MOST_PROBLEMS = 8;

    private StructureTools() {
    }

    private static String line(Instance<Block> s) {
        return s.definition().id() + " @ " + com.lumina.lmb.core.Pos.str(s.anchor()) + ": " + s.state();
    }

    static void list(World world, Typed.Asker who) {
        if (Multiblocks.all(world).isEmpty())
            who.say(Tools.of("lmb.none"));
        for (Instance<Block> s : Multiblocks.all(world))
            who.say(Text.plain(line(s)));
    }

    private interface Does {
        void with(Engine<Block> engine, Instance<Block> structure);
    }

    private static void at(World world, Pos at, Typed.Asker who, String rest, Does does) {
        Pos pos = new Tools.Words(rest).pos(at);
        if (pos == null) {
            who.fail(Tools.of("pos"));
            return;
        }
        Instance<Block> s = Multiblocks.at(world, pos);
        if (s == null)
            who.fail(Tools.of("lmb.no_controller", pos.toShortString()));
        else
            does.with(Multiblocks.engine(world), s);
    }

    static void info(World world, Pos at, Typed.Asker who, String rest) {
        at(world, at, who, rest, (engine, s) -> {
            who.say(Text.plain(line(s) + (s.transform() == null ? "" : "  turn " + s.transform() + "  params " + Arrays.toString(s.params())) + (s.readyToForm() ? "  (complete, forms by hand)" : "")));
            say(who, "blocks: ", s.counts());
            say(who, "wrong: ", engine.missing(s));
            if (s.unseenCells() > 0)
                who.say(Text.plain("not checked yet (chunk not loaded since restart): " + s.unseenCells()));
            for (Problem p : engine.problems(s, MOST_PROBLEMS))
                who.say(Text.plain("  " + p.type() + " " + p.role() + " @ " + com.lumina.lmb.core.Pos.str(p.pos()) + (p.detail().isEmpty() ? "" : " (" + p.detail() + ")")));
        });
    }

    private static void say(Typed.Asker who, String what, Map<String, Integer> counts) {
        if (!counts.isEmpty())
            who.say(Text.plain(what + counts.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(", "))));
    }

    static void form(World world, Pos at, Typed.Asker who, String rest) {
        at(world, at, who, rest, (engine, s) -> {
            if (s.state() != Instance.State.PENDING)
                who.say(Tools.of("lmb.already", String.valueOf(s.state())));
            else if (engine.tryForm(s.anchor()))
                who.say(Tools.of("lmb.formed"));
            else
                who.fail(Tools.of("lmb.incomplete"));
        });
    }
}
