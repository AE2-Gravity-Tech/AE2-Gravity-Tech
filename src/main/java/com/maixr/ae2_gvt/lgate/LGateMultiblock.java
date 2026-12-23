package com.maixr.ae2_gvt.lgate;

import java.util.LinkedHashMap;
import java.util.Map;

import com.lumina.lmb.api.BlockMatchers;
import com.lumina.lmb.api.Multiblocks;
import com.lumina.lmb.api.RoleBlocks;
import com.lumina.lmb.core.Definition;
import com.lumina.lmb.core.Match;
import com.lumina.lmb.core.Matcher;
import com.lumina.lmb.core.Role;
import com.lumina.lmb.core.RoleField;
import com.lumina.lmb.core.Shape;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Registers the 17x42x17 L-Gate framework with lumina-multiblock so JEI shows it, the builder can
 * complete it, and the engine recognises player-built gates. Matching is by block id only; block
 * states are corrected by the core when the structure becomes complete. Air and the helper volume
 * (stellar_hole_part) are not roles, so they are ignored by validation, JEI and the builder.
 */
public final class LGateMultiblock {
    public static final String ID = "ae2_gvt:l_gate";
    private static final int ANCHOR_X = 8, ANCHOR_Y = 20, ANCHOR_Z = 8;

    private LGateMultiblock() {
    }

    public static void register() {
        Map<String, Role<BlockState>> roles = new LinkedHashMap<>();
        RoleField.Builder<BlockState> builder = RoleField.builder(17, 42, 17);
        for (LGateTemplate.Cell cell : LGateTemplate.REQUIRED) {
            Role<BlockState> role = roles.computeIfAbsent(cell.blockId(), LGateMultiblock::roleFor);
            int x = cell.x() + ANCHOR_X;
            int y = cell.y() + ANCHOR_Y;
            int z = cell.z() + ANCHOR_Z;
            if (x < 0 || x >= 17 || y < 0 || y >= 42 || z < 0 || z >= 17) {
                com.lumina.ae2_gvt.AE2GravityTech.LOGGER.error("[L-Gate] cell outside framework: {}", cell);
                continue;
            }
            builder.set(x, y, z, role);
        }
        builder.anchor(ANCHOR_X, ANCHOR_Y, ANCHOR_Z);
        Definition<BlockState> definition = Definition.builder(ID, Shape.fixed(builder.build())).build();
        Multiblocks.register(definition);
    }

    private static Role<BlockState> roleFor(String blockId) {
        Matcher<BlockState> matcher = state -> BlockMatchers.id(state).equals(blockId) ? Match.of(blockId) : null;
        Role<BlockState> role = Role.of(blockId, matcher);
        RoleBlocks.place(role, () -> LGateTemplate.exampleState(blockId));
        return role;
    }
}
