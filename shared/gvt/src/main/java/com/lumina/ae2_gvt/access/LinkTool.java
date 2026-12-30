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

    private static @Nullable Place picked(Data data) {
        return data.contains("dimension") ? new Place(data.getString("dimension"), Pos.of(data.getInt("x"), data.getInt("y"), data.getInt("z"))) : null;
    }

    private static Text said(String what, Pos pos) {
        return Text.of(what, pos.x(), pos.y(), pos.z());
    }

    @Override
    public boolean usedOn(Player player, Held held, World world, Pos pos, Face face) {
        Place here = world.place(pos), picked = picked(held.data());
        if (world.machine(pos) instanceof MachineAccess) {
            if (!player.isSneaking())
                return false;
            if (here.equals(picked)) {
                forget(player, held);
            } else {
                held.remember(new Data().putString("dimension", here.dimension()).putInt("x", pos.x()).putInt("y", pos.y()).putInt("z", pos.z()));
                player.hint(said(SAID + "selected", pos));
            }
            return true;
        }
        if (picked == null) {
            player.hint(Text.of(SAID + "no_interface"));
        } else if (!picked.dimension().equals(here.dimension())) {
            player.hint(Text.of(SAID + "other_dimension"));
        } else if (world.machine(picked.pos()) instanceof MachineAccess access) {
            player.hint(access.toggle(world, pos, face));
        } else {        // gone, or its chunk is not loaded
            player.hint(Text.of(SAID + "no_interface"));
            if (world.isLoaded(picked.pos()))
                held.remember(new Data());
        }
        return true;
    }

    private static void forget(Player player, Held held) {
        held.remember(new Data());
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
        return List.of(picked == null ? Text.of(HINT + "empty") : said(HINT + "picked", picked.pos()), Text.of(HINT + "usage"));
    }
}
