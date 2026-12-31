package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.ExplosionWatch;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What lies and lives in a level. */
final class ModernLife implements Life {
    private static final int MOST_STACKS = 4096;
    private static final ResourceKey<DamageType> ANNIHILATION = ResourceKey.create(Registries.DAMAGE_TYPE, ModernScreens.id("annihilation"));
    private static ExplosionWatch watch;

    private final ServerLevel level;

    ModernLife(ServerLevel level) {
        this.level = level;
    }

    private record Item(ItemEntity entity) implements Lying {
        @Override
        public Key key() {
            return Keys.of(AEItemKey.of(entity.getItem()));
        }

        @Override
        public int count() {
            return entity.isAlive() ? entity.getItem().getCount() : 0;
        }

        @Override
        public void take(int count) {
            ItemStack left = entity.getItem().copy();
            left.shrink(count);
            if (left.isEmpty())
                entity.discard();
            else
                entity.setItem(left);
        }

        @Override
        public double x() {
            return entity.getX();
        }

        @Override
        public double y() {
            return entity.getY();
        }

        @Override
        public double z() {
            return entity.getZ();
        }
    }

    private record Living(ServerLevel level, Entity entity) implements Being {
        @Override
        public UUID id() {
            return entity.getUUID();
        }

        @Override
        public double x() {
            return entity.getX();
        }

        @Override
        public double y() {
            return entity.getY();
        }

        @Override
        public double z() {
            return entity.getZ();
        }

        @Override
        public boolean isAlive() {
            return entity.isAlive();
        }

        @Override
        public boolean isPlayer() {
            return entity instanceof Player;
        }

        @Override
        public boolean isCreature() {
            return entity instanceof LivingEntity;
        }

        @Override
        public void hurt(Harm harm, float amount) {
            DamageSource by = harm == Harm.EXPLOSION ? level.damageSources().explosion(null, null)
                    //? if >=26.1 {
                    /*: new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ANNIHILATION));
            entity.hurtServer(level, by, amount);
                    *///?} else {
                    : new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ANNIHILATION));
            entity.hurt(by, amount);
                    //?}
        }

        @Override
        public void kill() {
            //? if >=26.1 {
            /*entity.kill(level);
            *///?} else {
            entity.kill();
            //?}
        }

        @Override
        public void discard() {
            entity.discard();
        }

        @Override
        public boolean isResting() {
            return entity.isOnPortalCooldown();
        }

        @Override
        public void rest() {
            entity.setPortalCooldown();
        }

        @Override
        public void go(com.lumina.bridge.port.World world, double x, double y, double z) {
            ServerLevel there = ((ModernWorld) world).level();
            Vec3 at = new Vec3(x, y, z);
            //? if >=26.1 {
            /*if (entity.isPassenger() || entity.isVehicle() || !entity.canUsePortal(false))
                return;
            Entity arrived = entity.teleport(new net.minecraft.world.level.portal.TeleportTransition(there, at, Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            *///?} elif >=1.21 {
            if (entity.isPassenger() || entity.isVehicle() || !entity.canUsePortal(false))
                return;
            Entity arrived = entity.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(there, at, Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                    net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
            //?} else {
            /*if (entity.isPassenger() || entity.isVehicle() || !entity.canChangeDimensions())
                return;
            Entity arrived = entity.changeDimension(there, new net.minecraftforge.common.util.ITeleporter() {
                @Override
                public Entity placeEntity(Entity of, ServerLevel from, ServerLevel to, float turn, java.util.function.Function<Boolean, Entity> place) {
                    return place.apply(false);      // without a portal
                }

                @Override
                public net.minecraft.world.level.portal.PortalInfo getPortalInfo(Entity of, ServerLevel to, java.util.function.Function<ServerLevel, net.minecraft.world.level.portal.PortalInfo> usual) {
                    return new net.minecraft.world.level.portal.PortalInfo(at, Vec3.ZERO, of.getYRot(), of.getXRot());
                }

                @Override
                public boolean playTeleportSound(net.minecraft.server.level.ServerPlayer player, ServerLevel from, ServerLevel to) {
                    return false;
                }
            });
            *///?}
            if (arrived != null)
                arrived.setPortalCooldown();
        }
    }

    @Override
    public List<Lying> lying(double x, double y, double z, double reach) {
        List<Lying> out = new ArrayList<>();
        for (ItemEntity each : level.getEntitiesOfClass(ItemEntity.class, new AABB(x - reach, y - reach, z - reach, x + reach, y + reach, z + reach), Entity::isAlive))
            out.add(new Item(each));
        return out;
    }

    @Override
    public void drop(double x, double y, double z, Key what, long count, double up) {
        AEItemKey item = what.handle(AEItemKey.class);
        long left = Math.min(count, (long) MOST_STACKS * what.stackLimit());
        for (; item != null && left > 0; left -= what.stackLimit()) {
            ItemEntity entity = new ItemEntity(level, x, y, z, item.toStack((int) Math.min(left, what.stackLimit())), 0, up, 0);
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
    }

    @Override
    public List<Being> beings(double x, double y, double z, double wide, double tall) {
        List<Being> out = new ArrayList<>();
        for (Entity each : level.getEntities((Entity) null, new AABB(x - wide, y - tall, z - wide, x + wide, y + tall, z + wide), Entity::isAlive))
            out.add(new Living(level, each));
        return out;
    }

    @Override
    public void sound(Pos at, Sound sound, float volume, float pitch) {
        level.playSound(null, Positions.toMc(at), switch (sound) {
            case RESONATE -> SoundEvents.AMETHYST_BLOCK_RESONATE;
            //? if >=1.21 {
            case EXPLOSION -> SoundEvents.GENERIC_EXPLODE.value();
            //?} else {
            /*case EXPLOSION -> SoundEvents.GENERIC_EXPLODE;
            *///?}
        }, SoundSource.BLOCKS, volume, pitch);
    }

    // ── explosions ──

    static void watch(ExplosionWatch asked) {
        watch = asked;
    }

    //? if >=1.21 {
    static void exploded(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
    //?} else {
    /*static void exploded(net.minecraftforge.event.level.ExplosionEvent.Detonate event) {
    *///?}
        if (watch == null || !(event.getLevel() instanceof ServerLevel level))
            return;
        List<Lying> items = new ArrayList<>();
        for (Entity each : event.getAffectedEntities())
            if (each instanceof ItemEntity item)
                items.add(new Item(item));
        ExplosionWatch.Spared spared = watch.exploded(Worlds.of(level), items);
        if (spared != ExplosionWatch.Spared.NOTHING)
            event.getAffectedEntities().removeIf(e -> e instanceof ItemEntity);
        if (spared == ExplosionWatch.Spared.ALL)
            event.getAffectedBlocks().clear();
    }

    /** Lit TNT that is one of ours does what its block says. */
    //? if >=1.21 {
    static void explodes(net.neoforged.neoforge.event.level.ExplosionEvent.Start event) {
    //?} else {
    /*static void explodes(net.minecraftforge.event.level.ExplosionEvent.Start event) {
    *///?}
        if (event.getLevel() instanceof ServerLevel level && event.getExplosion().getDirectSourceEntity() instanceof net.minecraft.world.entity.item.PrimedTnt tnt
                && Ours.Fused.of(tnt) instanceof Ours.Fused block) {
            event.setCanceled(true);
            block.spec().nature().fuse().blown(Worlds.of(level), Positions.of(tnt.blockPosition()));
        }
    }
}
