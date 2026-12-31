package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.ExplosionWatch;
import com.lumina.bridge.content.Life;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.Explosion;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.ExplosionEvent;
//? if >=1.8 {
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
//?} else {
/*import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.util.AxisAlignedBB;
*///?}

/** What lies and lives in a world. */
final class LegacyLife implements Life {
    private static final int MOST_STACKS = 4096, PICK_UP_TICKS = 10;
    private static final DamageSource ANNIHILATION = new DamageSource("ae2_gvt.annihilation").setDamageBypassesArmor().setDamageIsAbsolute();
    private static ExplosionWatch watch;

    private final WorldServer world;

    LegacyLife(WorldServer world) {
        this.world = world;
    }

    private static AxisAlignedBB box(double x, double y, double z, double wide, double tall) {
        //? if >=1.8 {
        return new AxisAlignedBB(x - wide, y - tall, z - wide, x + wide, y + tall, z + wide);
        //?} else {
        /*return AxisAlignedBB.getBoundingBox(x - wide, y - tall, z - wide, x + wide, y + tall, z + wide);
        *///?}
    }

    private static ItemStack stack(EntityItem entity) {
        //? if >=1.8 {
        return entity.getItem();
        //?} else {
        /*return entity.getEntityItem();
        *///?}
    }

    private record Item(EntityItem entity) implements Lying {
        @Override
        public Key key() {
            return Stacks.key(stack(entity));
        }

        @Override
        public int count() {
            return entity.isDead ? 0 : Stacks.count(stack(entity));
        }

        @Override
        public void take(int count) {
            int left = count() - count;
            if (left <= 0) {
                entity.setDead();
                return;
            }
            //? if >=1.8 {
            entity.setItem(Stacks.withCount(stack(entity).copy(), left));
            //?} else {
            /*entity.setEntityItemStack(Stacks.withCount(stack(entity).copy(), left));
            *///?}
        }

        @Override
        public double x() {
            return entity.posX;
        }

        @Override
        public double y() {
            return entity.posY;
        }

        @Override
        public double z() {
            return entity.posZ;
        }
    }

    private record Living(Entity entity) implements Being {
        @Override
        public UUID id() {
            return entity.getUniqueID();
        }

        @Override
        public double x() {
            return entity.posX;
        }

        @Override
        public double y() {
            return entity.posY;
        }

        @Override
        public double z() {
            return entity.posZ;
        }

        @Override
        public boolean isAlive() {
            return entity.isEntityAlive();
        }

        @Override
        public boolean isPlayer() {
            return entity instanceof EntityPlayer;
        }

        @Override
        public boolean isCreature() {
            return entity instanceof EntityLivingBase;
        }

        @Override
        public void hurt(Harm harm, float amount) {
            //? if >=1.8 {
            entity.attackEntityFrom(harm == Harm.ANNIHILATION ? ANNIHILATION : DamageSource.causeExplosionDamage((EntityLivingBase) null), amount);
            //?} else {
            /*entity.attackEntityFrom(harm == Harm.ANNIHILATION ? ANNIHILATION : DamageSource.setExplosionSource(null), amount);
            *///?}
        }

        @Override
        public void kill() {
            entity.setDead();
        }

        @Override
        public void discard() {
            entity.setDead();
        }

        @Override
        public boolean isResting() {
            return entity.timeUntilPortal > 0;
        }

        @Override
        public void rest() {
            entity.timeUntilPortal = entity.getPortalCooldown();
        }

        @Override
        public void go(com.lumina.bridge.port.World world, double x, double y, double z) {
            WorldServer there = ((LegacyWorld) world).world;
            //? if >=1.8 {
            if (entity.isRiding() || entity.isBeingRidden() || !entity.isNonBoss())
                return;
            rest();
            entity.changeDimension(there.provider.getDimension(), (in, of, turn) -> {
                of.setLocationAndAngles(x, y, z, of.rotationYaw, of.rotationPitch);
                of.motionX = of.motionY = of.motionZ = 0;
            });
            //?} else {
            /*if (entity.ridingEntity != null || entity.riddenByEntity != null || entity instanceof net.minecraft.entity.boss.IBossDisplayData)
                return;
            rest();
            WorldServer here = (WorldServer) entity.worldObj;
            if (entity instanceof net.minecraft.entity.player.EntityPlayerMP player) {
                player.mcServer.getConfigurationManager().transferPlayerToDimension(player, there.provider.dimensionId, new net.minecraft.world.Teleporter(there) {
                    @Override
                    public void placeInPortal(Entity of, double fromX, double fromY, double fromZ, float turn) {
                        of.setLocationAndAngles(x, y, z, of.rotationYaw, of.rotationPitch);
                        of.motionX = of.motionY = of.motionZ = 0;
                    }
                });
                player.playerNetServerHandler.setPlayerLocation(x, y, z, player.rotationYaw, player.rotationPitch);     // from the end the game does not ask
                return;
            }
            // as Entity.travelToDimension, which would build a portal
            Entity made = net.minecraft.entity.EntityList.createEntityByName(net.minecraft.entity.EntityList.getEntityString(entity), there);
            if (made == null)
                return;
            made.copyDataFrom(entity, true);
            made.dimension = there.provider.dimensionId;
            made.setLocationAndAngles(x, y, z, entity.rotationYaw, entity.rotationPitch);
            made.motionX = made.motionY = made.motionZ = 0;
            here.removeEntity(entity);
            entity.isDead = true;
            boolean forced = made.forceSpawn;
            made.forceSpawn = true;
            there.spawnEntityInWorld(made);
            made.forceSpawn = forced;
            here.resetUpdateEntityTick();
            there.resetUpdateEntityTick();
            *///?}
        }
    }

    @Override
    public List<Lying> lying(double x, double y, double z, double reach) {
        List<Lying> out = new ArrayList<>();
        for (Object each : world.getEntitiesWithinAABB(EntityItem.class, box(x, y, z, reach, reach)))
            if (!((EntityItem) each).isDead && !Stacks.isEmpty(stack((EntityItem) each)))
                out.add(new Item((EntityItem) each));
        return out;
    }

    @Override
    public void drop(double x, double y, double z, Key what, long count, double up) {
        Keys.ItemHandle item = what.handle(Keys.ItemHandle.class);
        long left = Math.min(count, (long) MOST_STACKS * what.stackLimit());
        for (; item != null && left > 0; left -= what.stackLimit()) {
            EntityItem entity = new EntityItem(world, x, y, z, item.toStack((int) Math.min(left, what.stackLimit())));
            entity.motionX = entity.motionZ = 0;
            entity.motionY = up;
            //? if >=1.8 {
            entity.setPickupDelay(PICK_UP_TICKS);
            world.spawnEntity(entity);
            //?} else {
            /*entity.delayBeforeCanPickup = PICK_UP_TICKS;
            world.spawnEntityInWorld(entity);
            *///?}
        }
    }

    @Override
    public List<Being> beings(double x, double y, double z, double wide, double tall) {
        List<Being> out = new ArrayList<>();
        for (Object each : world.getEntitiesWithinAABB(Entity.class, box(x, y, z, wide, tall)))
            if (((Entity) each).isEntityAlive())
                out.add(new Living((Entity) each));
        return out;
    }

    @Override
    public void sound(Pos at, Sound sound, float volume, float pitch) {
        //? if >=1.8 {
        world.playSound(null, Positions.toMc(at), sound == Sound.EXPLOSION ? SoundEvents.ENTITY_GENERIC_EXPLODE : SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, volume, pitch);
        //?} else {
        /*world.playSoundEffect(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5, sound == Sound.EXPLOSION ? "random.explode" : "random.orb", volume, pitch);
        *///?}
    }

    // ── explosions ──

    static void watch(ExplosionWatch asked) {
        watch = asked;
    }

    /** The game's events. */
    public static final class Events {
        @SubscribeEvent
        public void exploded(ExplosionEvent.Detonate event) {
            //? if >=1.8 {
            net.minecraft.world.World in = event.getWorld();
            //?} else {
            /*net.minecraft.world.World in = event.world;
            *///?}
            if (watch == null || !(in instanceof WorldServer world))
                return;
            List<Lying> items = new ArrayList<>();
            for (Entity each : event.getAffectedEntities())
                if (each instanceof EntityItem item && !item.isDead && !Stacks.isEmpty(stack(item)))
                    items.add(new Item(item));
            ExplosionWatch.Spared spared = watch.exploded(Worlds.of(world), items);
            if (spared != ExplosionWatch.Spared.NOTHING)
                event.getAffectedEntities().removeIf(e -> e instanceof EntityItem);
            if (spared == ExplosionWatch.Spared.ALL)
                event.getAffectedBlocks().clear();
        }

        /** Lit TNT that is one of ours does what its block says. */
        @SubscribeEvent
        public void explodes(ExplosionEvent.Start event) {
            //? if >=1.8 {
            net.minecraft.world.World in = event.getWorld();
            Entity by = ReflectionHelper.getPrivateValue(Explosion.class, event.getExplosion(), "exploder", "field_77283_e");
            //?} else {
            /*net.minecraft.world.World in = event.world;
            Entity by = event.explosion.exploder;
            *///?}
            if (!(in instanceof WorldServer world) || !(by instanceof EntityTNTPrimed) || !(Ours.Fused.of(by) instanceof Ours.Fused block))
                return;
            event.setCanceled(true);
            block.spec().nature().fuse().blown(Worlds.of(world), Pos.of((int) Math.floor(by.posX), (int) Math.floor(by.posY), (int) Math.floor(by.posZ)));
        }
    }
}
