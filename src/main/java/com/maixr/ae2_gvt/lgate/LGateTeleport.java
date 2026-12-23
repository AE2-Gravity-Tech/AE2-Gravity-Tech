package com.maixr.ae2_gvt.lgate;

import java.util.Set;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.maixr.ae2_gvt.hole.StellarHoles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** Travel between repaired L-Gates and the central gate, plus the half-heart rejection for locked gates. */
public final class LGateTeleport {
    private static final String RETURN_DIM = "ae2_gvt_lgate_return_dim";
    private static final String RETURN_X = "ae2_gvt_lgate_return_x";
    private static final String RETURN_Y = "ae2_gvt_lgate_return_y";
    private static final String RETURN_Z = "ae2_gvt_lgate_return_z";

    private LGateTeleport() {
    }

    public static void fromRuin(ServerLevel level, Entity entity, BlockPos core) {
        ServerLevel target = level.getServer().getLevel(LGateStructures.L_CLUSTER);
        if (target == null)
            return;
        LGateNetwork net = LGateNetwork.of(level.getServer());
        if (!net.centralBuilt()) {
            LGateStructures.buildCentral(target);
            net.markCentralBuilt();
        } else {
            LGateStructures.ensureCentralComplete(target);
        }
        move(level, entity, target, LGateStructures.arrival(LGateStructures.CENTRAL_CORE), level.dimension(), core);
    }

    public static void fromCentral(ServerLevel level, Entity entity) {
        if (entity instanceof ServerPlayer player) {
            var data = player.getPersistentData();
            String dim = data.getString(RETURN_DIM);
            if (!dim.isEmpty()) {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dim));
                ServerLevel target = level.getServer().getLevel(key);
                if (target != null) {
                    BlockPos core = new BlockPos(data.getInt(RETURN_X), data.getInt(RETURN_Y), data.getInt(RETURN_Z));
                    // Return to any recorded gate (ruin, central or player-built) as long as its core is still there.
                    if (target.getBlockState(core).is(StellarHoles.L_GATES.get())) {
                        move(level, entity, target, LGateStructures.arrival(core), null, null);
                        return;
                    }
                }
            }
        }
        ServerLevel overworld = level.getServer().overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        move(level, entity, overworld, new Vec3(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5), null, null);
    }

    public static void move(ServerLevel from, Entity entity, ServerLevel to, Vec3 pos, ResourceKey<Level> returnDim, BlockPos returnCore) {
        to.getChunk(BlockPos.containing(pos));
        if (entity instanceof ServerPlayer player) {
            if (returnDim != null && returnCore != null) {
                var data = player.getPersistentData();
                data.putString(RETURN_DIM, from.dimension().location().toString());
                data.putInt(RETURN_X, returnCore.getX());
                data.putInt(RETURN_Y, returnCore.getY());
                data.putInt(RETURN_Z, returnCore.getZ());
            } else if (returnDim == null) {
                player.getPersistentData().remove(RETURN_DIM);
            }
            player.teleportTo(to, pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
            player.setPortalCooldown(10);
            player.resetFallDistance();
        } else {
            Entity moved = entity.changeDimension(new DimensionTransition(to, pos, Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                    DimensionTransition.DO_NOTHING));
            if (moved != null)
                moved.setPortalCooldown(10);
        }
    }

    /** Reject an intrusion: eject to the platform edge, half a heart, three seconds of nausea. */
    public static void punish(ServerLevel level, Entity entity, BlockPos core) {
        double dx = entity.getX() - (core.getX() + 0.5), dz = entity.getZ() - (core.getZ() + 0.5);
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.01) {
            dx = 1;
            dz = 0;
            len = 1;
        }
        Vec3 out = new Vec3(core.getX() + 0.5 + dx / len * 4.5, core.getY() - 1.0, core.getZ() + 0.5 + dz / len * 4.5);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.teleportTo(level, out.x, out.y, out.z, Set.<RelativeMovement>of(), entity.getYRot(), entity.getXRot());
        entity.setPortalCooldown(50);
        entity.resetFallDistance();
        if (entity instanceof ServerPlayer player) {
            if (player.getHealth() > 1.0F)
                player.setHealth(1.0F);
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, true, true));
            player.displayClientMessage(Component.translatable("message.ae2_gvt.l_gate.locked").withStyle(ChatFormatting.RED), true);
        }
    }

    public static boolean isCentral(BlockPos pos) {
        return LGateStructures.isCentral(pos);
    }

    public static void ensureDependencies(ServerLevel level) {
        // Kept as a hook so all future gate travel paths call the same preconditions.
        if (level.dimension().equals(LGateStructures.L_CLUSTER)) {
            LGateNetwork net = LGateNetwork.of(level.getServer());
            if (!net.centralBuilt()) {
                LGateStructures.buildCentral(level);
                net.markCentralBuilt();
            }
        }
    }
}
