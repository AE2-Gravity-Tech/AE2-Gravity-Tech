package com.lumina.check;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import com.lumina.bridge.screen.Page;
import com.lumina.lmb.world.Multiblocks;
import com.lumina.twinstar.network.NetworkEngine;

import java.math.BigInteger;

/** Development only: a test hub with patterns of the whole game, as the tools for developers write them, its whole theory, and the test storage taken up and put down again. In Java 8. */
final class ShownTheory {
    static final Pos CPU = Pos.of(402, 60, 440), STORAGE = Pos.of(403, 60, 440), BASE = Pos.of(403, 59, 440);
    private static final BigInteger HUGE = BigInteger.TEN.pow(30).add(BigInteger.valueOf(7));

    /** What each version does in its own way. */
    interface Game {
        World world();

        void onServer(Runnable run);

        void stand(double x, double y, double z);

        /** On its south side. */
        void click(Pos at);

        void command(String line);

        void allow();

        /** As the button of that name on a machine's screen. */
        void ask(String what);

        Object screen();

        void picture(String name);

        /** As a player that may not build without things: what falls out is in the hand. */
        void mine(Pos at);

        /** What is in the hand, on top of that block. */
        void put(Pos below);

        OrderCheck.Stage stage();

        void close();

        void end();
    }

    private final Game game;
    private PageHand hand;
    private int step;

    ShownTheory(Game game) {
        this.game = game;
    }

    private static NetworkEngine engine(World world) {
        return ((com.lumina.ae2_gvt.hub.TestCpu) world.machine(CPU)).node() == null ? null : (NetworkEngine) ((com.lumina.ae2_gvt.hub.TestCpu) world.machine(CPU)).node().service();
    }

    private static BigInteger exact(NetworkEngine engine, Key of) {
        com.lumina.twinstar.algorithm.model.StockSnapshot stock = engine.stock();
        for (int i = 0; i < stock.size(); i++)
            if (of.equals(engine.key(i)))
                return stock.stock(i).bigValue();
        return BigInteger.ZERO;
    }

    private void say(String what) {
        game.onServer(() -> {
            NetworkEngine engine = engine(game.world());
            Key log = Hub.items.named("minecraft:stick");
            Data kept = new Data();
            if (game.world().machine(STORAGE) != null)
                ((Machine) game.world().machine(STORAGE)).save(kept);
            System.out.println("look: " + what + ": hub " + (engine != null && engine.hasHub()) + ", patterns " + ((com.lumina.ae2_gvt.hub.TestCpu) game.world().machine(CPU)).patterns().size()
                    + ", the engine sees all sticks " + (engine != null && HUGE.equals(exact(engine, log))) + ", kept " + kept.getList("twinstar_contents").size());
        });
    }

    void tick() {
        switch (++step) {
            case 1:
                game.allow();
                game.stand(402.5, 59.4, 443.5);
                break;
            case 100:
                game.onServer(() -> {
                    for (Pos below : new Pos[]{CPU.offset(0, -1, 0), BASE})
                        game.world().actions().place(below, game.stage().item("energy"));
                    Multiblocks.game().place(game.world(), CPU, new Structures.Block("ae2_gvt:dummy_twinstar_cpu", null, Structures.Half.WHOLE));
                    Multiblocks.game().place(game.world(), STORAGE, new Structures.Block("ae2_gvt:big_storage", null, Structures.Half.WHOLE));
                    DataList all = new DataList();
                    all.add(new Data().put("key", Hub.items.write(Hub.items.named("minecraft:stick"))).putString("amount", HUGE.toString()));
                    ((Machine) game.world().machine(STORAGE)).placed(new Data().put("twinstar_contents", all));
                });
                break;
            case 130:
                say("placed");
                game.command("/twinstar gen_patterns 402 60 440");
                break;
            case 330:
                say("generated");
                game.picture("theory-chat.png");
                game.click(CPU);
                break;
            case 345:
                game.picture("theory-cpu.png");
                game.close();
                game.command("/twinstar status");
                game.command("/twinstar debug true");
                game.command("/twinstar debug false");
                game.command("/twinstar dump_network");
                game.command("/twinstar gen_patterns ~ ~ here");
                game.command("/lmb list");
                game.command("/lmb info 400 10 400");
                game.command("/lmb form 400 10 400");
                break;
            case 360:
                game.picture("theory-status.png");
                game.command("/twinstar dump_recipes");
                break;
            case 480:
                game.picture("theory-dumped.png");
                game.click(CPU);
                break;
            case 490:
                game.ask("requests");
                break;
            case 515:
                hand = new PageHand(game.screen());
                hand.tab(4);
                break;
            case 530:
                hand.whole();
                break;
            case 560:
                game.picture("theory-blank.png");
                hand.click(180, 30);
                break;
            case 620:
                game.picture("theory-all.png");
                hand.wheel(190, 192, 13);
                break;
            case 625:
                game.picture("theory-near.png");
                hand.type("piston");
                break;
            case 630:
                game.picture("theory-search.png");
                hand.click(20, 50);
                break;
            case 660:
                game.picture("theory-item.png");
                hand.side("RECIPES", 1);
                hand.side("USES", 0);
                hand.side("USES", 0, false);
                break;
            case 675:
                game.picture("theory-opened.png");
                hand.escape();
                break;
            case 680:
                game.close();
                break;
            case 685:
                game.mine(STORAGE);
                break;
            case 705:
                say("taken up");
                game.put(BASE);
                break;
            case 735:
                say("put down again");
                break;
            case 755:
                game.end();
                break;
            default:
        }
    }
}
