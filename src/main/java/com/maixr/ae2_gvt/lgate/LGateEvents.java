package com.maixr.ae2_gvt.lgate;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.items.armor.ArmorEffects;
import com.maixr.ae2_gvt.dimension.LClusterChunks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = AE2GravityTech.MODID)
public final class LGateEvents {
    private static final ResourceLocation STEP_MODIFIER = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_cluster_heavy_step");
    private static final ResourceLocation JUMP_MODIFIER = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_cluster_heavy_jump");
    private static final ResourceKey<DamageType> GRAVITY_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_cluster_gravity"));
    /** True while the current call is the top-level server tick (not inside chunk generation). */
    public static boolean SERVER_TICK;

    private LGateEvents() {
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        SERVER_TICK = true;
        try {
            LClusterChunks.process();
            LGateStructures.ensureStructures(event.getServer());
        } finally {
            SERVER_TICK = false;
        }
    }

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)
            LClusterChunks.populate(level, chunk.getPos());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player))
            return;
        ServerLevel level = player.serverLevel();
        boolean inCluster = level.dimension().equals(LGateStructures.L_CLUSTER);
        boolean immune = player.isCreative() || player.isSpectator() || ArmorEffects.fullSet(player);
        AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (inCluster && !immune) {
            // Total multiplier -1 forces step height to zero, even if a step-assist module is installed.
            if (step != null && !step.hasModifier(STEP_MODIFIER))
                step.addTransientModifier(new AttributeModifier(STEP_MODIFIER, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            // Base jump strength 0.42 -> 0.18, giving roughly a 0.2-block jump under normal gravity.
            if (jump != null && !jump.hasModifier(JUMP_MODIFIER))
                jump.addTransientModifier(new AttributeModifier(JUMP_MODIFIER, -0.24, AttributeModifier.Operation.ADD_VALUE));
            player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
            // Also cap carried upward motion (knockback, elytra, other mods).
            Vec3 motion = player.getDeltaMovement();
            if (motion.y > 0.18)
                player.setDeltaMovement(motion.x, 0.18, motion.z);
            var abilities = player.getAbilities();
            if (abilities.flying || abilities.mayfly) {
                abilities.flying = false;
                abilities.mayfly = false;
                player.onUpdateAbilities();
            }
            if (player.isFallFlying())
                player.stopFallFlying();
            // True damage: bypasses armor/enchantments/effects/resistance, one heart every 5 ticks.
            if (level.getGameTime() % 5 == 0 && player.isAlive()) {
                player.invulnerableTime = 0;
                player.hurt(level.damageSources().source(GRAVITY_DAMAGE), 2.0F);
            }
        } else {
            if (step != null && step.hasModifier(STEP_MODIFIER))
                step.removeModifier(STEP_MODIFIER);
            if (jump != null && jump.hasModifier(JUMP_MODIFIER))
                jump.removeModifier(JUMP_MODIFIER);
        }
    }
}
