package com.lumina.ae2_gvt.access;

import com.lumina.bridge.Face;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Sneaking on a machine access interface picks it; then each machine clicked is linked to it, or let go of again. */
final class LinkTool implements Tool {
    private static final String SAID = "message.ae2_gvt.link_tool.", HINT = "tooltip.ae2_gvt.link_tool.";

    /** A little more than from one time it is asked to the next. */
    private static final int MARK_TICKS = 15;

    private static @Nullable Place picked(Data data) {
        return data.contains("dimension") ? new Place(data.getString("dimension"), Pos.of(data.getInt("x"), data.getInt("y"), data.getInt("z"))) : null;
    }

    /** The side of the cable it sits on; null for a block. */
    private static @Nullable Face side(Data data) {
        return data.contains("side") ? Face.values()[Math.floorMod(data.getInt("side"), Face.values().length)] : null;
    }

    private static Text said(String what, Pos pos) {
        return Text.of(what, pos.x(), pos.y(), pos.z());
    }

    @Override
    public boolean usedOn(Player player, Held held, World world, Click click) {
        Pos pos = click.pos();
        Place here = world.place(pos), picked = picked(held.data());
        Face side = side(held.data());
        if (world.machine(pos, click.part()) instanceof MachineAccess) {
            if (!player.isSneaking())
                return false;
            if (here.equals(picked) && click.part() == side) {
                forget(player, held);
            } else {
                Data now = new Data().putString("dimension", here.dimension()).putInt("x", pos.x()).putInt("y", pos.y()).putInt("z", pos.z());
                held.remember(click.part() == null ? now : now.putInt("side", click.part().ordinal()));
                player.hint(said(SAID + "selected", pos));
            }
            return true;
        }
        if (click.cable())
            return false;
        if (picked == null) {
            player.hint(Text.of(SAID + "no_interface"));
        } else if (!picked.dimension().equals(here.dimension())) {
            player.hint(Text.of(SAID + "other_dimension"));
        } else if (world.machine(picked.pos(), side) instanceof MachineAccess access) {
            player.hint(click.ctrl() ? access.linkSame(world, pos, click.face()) : access.toggle(world, pos, click.face()));
        } else {        // gone, or its chunk is not loaded
            player.hint(Text.of(SAID + "no_interface"));
            if (world.isLoaded(picked.pos()))
                held.remember(new Data());
        }
        return true;
    }

    /** While it is in the hand, the picked interface and all it works can be seen. */
    @Override
    public void held(Player player, Held held, World world) {
        Place picked = picked(held.data());
        if (picked != null && picked.dimension().equals(world.place(picked.pos()).dimension())
                && world.machine(picked.pos(), side(held.data())) instanceof MachineAccess access)
            player.mark("linker", access.marks(access.machines()), MARK_TICKS);
    }

    private static void forget(Player player, Held held) {
        held.remember(new Data());
        player.mark("linker", List.of(), 0);
        player.hint(Text.of(SAID + "deselected"));
    }

    @Override
    public void usedInAir(Player player, Held held) {
        if (player.isSneaking() && picked(held.data()) != null)
            forget(player, held);
    }

    @Override
    public List<Text> hint(Data data) {
        Place picked = picked(data);
        return List.of(picked == null ? Text.of(HINT + "empty") : said(HINT + "picked", picked.pos()), Text.of(HINT + "usage"), Text.of(HINT + "ctrl"));
    }
}
