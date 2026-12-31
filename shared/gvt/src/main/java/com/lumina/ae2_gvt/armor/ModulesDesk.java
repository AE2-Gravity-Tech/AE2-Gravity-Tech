package com.lumina.ae2_gvt.armor;

import com.lumina.ae2_gvt.GravityTech;
import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Wear.Piece;
import com.lumina.bridge.content.Wearer;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.PageSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The page of the armour's modules, on the server: what is in each worn piece, and what the player carries that fits. */
final class ModulesDesk implements Desk {
    static final PageSpec PAGE = new PageSpec("armor_modules", site -> {
        throw new UnsupportedOperationException();
    }, ModulesPage::new);
    static final String PIECES = "pieces", BUILT = "built", READY = "ready", PIECE = "piece", MODULE = "module", ON = "on", DO = "do", SWITCH = "switch", REMOVE = "remove", BUILD = "build";

    private final Wearer who;
    private Consumer<Data> tell;

    private ModulesDesk(Wearer who) {
        this.who = who;
    }

    static void open(Wearer who) {
        for (Piece piece : Piece.values())
            if (who.piece(piece) != null) {
                who.player().open(PAGE, new ModulesDesk(who));
                return;
            }
        who.player().hint(Text.of("gui.ae2_gvt.armor_modules.not_worn"));
    }

    private static Key item(Module module) {
        return Hub.items.named(GravityTech.ID + ":" + module.item());
    }

    private boolean carries(Module module) {
        for (int slot = 0; slot < who.slots(); slot++)
            if (item(module).equals(who.key(slot)))
                return true;
        return false;
    }

    private void say() {
        Data out = new Data();
        for (Piece piece : Piece.values()) {
            Data worn = who.piece(piece);
            if (worn == null)
                continue;
            DataList built = new DataList(), ready = new DataList();
            List<Armor.Built> there = Armor.built(worn);
            for (Armor.Built each : there)
                built.add(new Data().putInt(MODULE, each.module().ordinal()).putBoolean(ON, each.on()));
            for (Module module : Module.values())
                if (module.fits.contains(piece) && there.stream().noneMatch(b -> b.module() == module) && carries(module))
                    ready.add(new Data().putInt(MODULE, module.ordinal()));
            out.put(piece.name(), new Data().put(BUILT, built).put(READY, ready));
        }
        tell.accept(new Data().put(PIECES, out));
    }

    @Override
    public void opened(Player player, Consumer<Data> tell) {
        this.tell = tell;
        say();
    }

    @Override
    public void told(Data said) {
        int at = said.getInt(PIECE), which = said.getInt(MODULE);
        if (at < 0 || at >= Piece.values().length || which < 0 || which >= Module.values().length)
            return;
        Piece piece = Piece.values()[at];
        Module module = Module.values()[which];
        Data worn = who.piece(piece);
        if (worn == null)
            return;
        List<Armor.Built> now = new ArrayList<>(Armor.built(worn));
        int there = -1;
        for (int i = 0; i < now.size(); i++)
            if (now.get(i).module() == module)
                there = i;
        switch (said.getString(DO)) {
            case SWITCH -> {
                if (there >= 0)
                    now.set(there, new Armor.Built(module, !now.get(there).on()));
            }
            case REMOVE -> {
                if (there >= 0 && who.player().store(item(module), 1) == 1)
                    now.remove(there);
            }
            case BUILD -> {
                if (there < 0 && module.fits.contains(piece) && who.player().fetch(item(module), 1) == 1)
                    now.add(new Armor.Built(module, true));
            }
            default -> {
            }
        }
        who.piece(piece, Armor.with(worn, now));
        say();
    }
}
