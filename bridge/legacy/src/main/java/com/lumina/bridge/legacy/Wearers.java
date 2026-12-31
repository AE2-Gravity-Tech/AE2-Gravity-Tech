package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.KeySpec;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.content.Wearer;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkService;

import appeng.api.networking.IGrid;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import net.minecraft.init.MobEffects;
import net.minecraft.network.play.server.SPacketHeldItemChange;
import net.minecraft.network.play.server.SPacketOpenWindow;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//?} else {
/*import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.network.play.server.S09PacketHeldItemChange;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
*///?}

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** Passes on to {@link Wear} what the game says of players. */
public final class Wearers {
    private static final int EVERY = 10, OFF_HAND = 40, PICK_RANGE = 8;
    /** By their name. */
    static final Map<String, KeySpec> KEYS = new LinkedHashMap<>();
    static final String PICKED = "picked";
    /** Whose steps, and who goes through blocks, because of us. */
    private static final Map<EntityPlayer, Float> STEPS = new WeakHashMap<>();
    private static final Set<EntityPlayer> THROUGH = Collections.newSetFromMap(new WeakHashMap<>());

    static Set<Wear> kinds() {
        Set<Wear> out = new HashSet<>();
        WornItem.ALL.forEach(item -> out.add(item.spec.wear()));
        return out;
    }

    static Function<Wear.Piece, @Nullable Data> worn(EntityLivingBase who, Wear wear) {
        return piece -> {
            WornItem item = WornItem.on(who, piece.ordinal());
            if (item == null || item.spec.wear() != wear)
                return null;
            NBTTagCompound tag = WornItem.worn(who, piece.ordinal()).getTagCompound();
            return tag == null ? new Data() : Nbt.fromNbt(tag);
        };
    }

    /** For what is asked on both sides. */
    static boolean any(EntityPlayer player, BiPredicate<Wear, Function<Wear.Piece, @Nullable Data>> asked) {
        for (int place = 0; place < 4; place++) {
            WornItem item = WornItem.on(player, place);
            if (item != null && asked.test(item.spec.wear(), worn(player, item.spec.wear())))
                return true;
        }
        return false;
    }

    /** A key was pressed, or, with a place, a block picked. */
    static void pressed(EntityPlayerMP player, String key, @Nullable Pos at) {
        KeySpec spec = KEYS.get(key);
        if (spec != null) {
            for (Wear wear : kinds()) {
                spec.pressed().accept(new On(player, wear));
                break;
            }
        } else if (PICKED.equals(key) && at != null && player.getDistanceSq(at.x() + 0.5, at.y() + 0.5, at.z() + 0.5) <= PICK_RANGE * PICK_RANGE)
            for (Wear wear : kinds())
                wear.picked(new On(player, wear), at);
    }

    private static double amount(EntityPlayer player, Wear.Stat stat) {
        double all = 0;
        for (Wear wear : kinds())
            all += wear.amount(stat, worn(player, wear));
        return all;
    }

    /** At the start of a tick of theirs, on both sides: after the game has set whether they go through blocks, and before they move. */
    @SubscribeEvent
    public void moves(LivingEvent.LivingUpdateEvent event) {
        if (!(entity(event) instanceof EntityPlayer player))
            return;
        if (player.capabilities.isFlying && any(player, Wear::goesThrough)) {
            player.noClip = true;
            THROUGH.add(player);
        } else if (THROUGH.remove(player)) {
            //? if >=1.8 {
            player.noClip = player.isSpectator();
            //?} else {
            /*player.noClip = false;
            *///?}
        }
        float step = (float) amount(player, Wear.Stat.STEP);
        if (step > 0 && !STEPS.containsKey(player)) {
            STEPS.put(player, player.stepHeight);
            player.stepHeight += step;
        } else if (step <= 0 && STEPS.containsKey(player))
            player.stepHeight = STEPS.remove(player);
        //? if <1.8 {
        /*double swims = player.isInWater() && !player.capabilities.isFlying ? amount(player, Wear.Stat.SWIMMING) : 0;
        if (swims > 0) {        // water leaves four fifths of a movement each tick
            double more = 1 + 0.25 * swims / (1 + swims);
            player.motionX *= more;
            player.motionZ *= more;
        }
        *///?}
        if (player instanceof EntityPlayerMP who)
            tick(who);
    }

    public static void tick(EntityPlayerMP who) {
        for (Wear wear : kinds())
            wear.tick(new On(who, wear));
        if (who.ticksExisted % EVERY == 0)
            for (Wear.Stat stat : Wear.Stat.values())
                change(who, stat, amount(who, stat));
    }

    /** One of a player who may wear anything. */
    public static Wearer of(EntityPlayerMP player) {
        return new On(player, kinds().iterator().next());
    }

    private static Entity entity(LivingEvent event) {
        //? if >=1.8 {
        return event.getEntity();
        //?} else {
        /*return event.entity;
        *///?}
    }

    @SubscribeEvent
    public void jumps(LivingEvent.LivingJumpEvent event) {
        if (entity(event) instanceof EntityPlayer player)
            player.motionY += amount(player, Wear.Stat.JUMP);
    }

    @SubscribeEvent
    public void falls(LivingFallEvent event) {
        if (entity(event) instanceof EntityPlayerMP player && lands(player))
            event.setCanceled(true);
    }

    public static boolean lands(EntityPlayerMP player) {
        for (Wear wear : kinds())
            if (wear.landsSoftly(new On(player, wear)))
                return true;
        return false;
    }

    /** What is left of a blow. */
    public static float hurt(EntityPlayerMP player, DamageSource by, float amount) {
        //? if >=1.8 {
        boolean lava = by == DamageSource.LAVA;
        //?} else {
        /*boolean lava = by == DamageSource.lava;
        *///?}
        Wear.Hurt kind = by.canHarmInCreative() ? Wear.Hurt.ALWAYS : lava ? Wear.Hurt.LAVA : by.isFireDamage() ? Wear.Hurt.FIRE : Wear.Hurt.OTHER;
        for (Wear wear : kinds())
            amount = wear.hurt(new On(player, wear), kind, amount);
        return amount;
    }

    private static void giveBack(EntityPlayerMP player, DamageSource by) {
        //? if >=1.8 {
        Entity from = by.getImmediateSource(), whose = by.getTrueSource();
        //?} else {
        /*Entity from = by.getSourceOfDamage(), whose = by.getEntity();
        *///?}
        if (from == null || from != whose || from == player || !(from instanceof EntityLivingBase) || "thorns".equals(by.getDamageType()))
            return;
        for (Wear wear : kinds()) {
            float back = wear.returned(new On(player, wear));
            if (back > 0)
                from.attackEntityFrom(DamageSource.causeThornsDamage(player), back);
        }
    }

    //? if >=1.8 {
    @SubscribeEvent
    public void hurts(LivingHurtEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player) {
            float left = hurt(player, event.getSource(), event.getAmount());
            if (left <= 0 && event.getAmount() > 0)
                event.setCanceled(true);
            else
                event.setAmount(left);
        }
    }

    @SubscribeEvent
    public void hurt(LivingDamageEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP player)
            giveBack(player, event.getSource());
    }

    @SubscribeEvent
    public void digs(PlayerEvent.BreakSpeed event) {
        event.setNewSpeed(digs(event.getEntityPlayer(), event.getNewSpeed()));
    }
    //?} else {
    /*@SubscribeEvent(priority = EventPriority.LOW)
    public void hurts(LivingHurtEvent event) {
        if (event.entity instanceof EntityPlayerMP player) {
            float left = hurt(player, event.source, event.ammount);
            if (left <= 0 && event.ammount > 0)
                event.setCanceled(true);
            else {
                event.ammount = left;
                giveBack(player, event.source);
            }
        }
    }

    @SubscribeEvent
    public void digs(PlayerEvent.BreakSpeed event) {
        event.newSpeed = digs(event.entityPlayer, event.newSpeed);
    }
    *///?}

    private static float digs(EntityPlayer player, float speed) {
        if (!any(player, Wear::digsAnywhere))
            return speed;
        if (!player.onGround)
            speed *= 5;
        //? if >=1.8 {
        if (player.isInsideOfMaterial(net.minecraft.block.material.Material.WATER) && !net.minecraft.enchantment.EnchantmentHelper.getAquaAffinityModifier(player))
        //?} else {
        /*if (player.isInsideOfMaterial(net.minecraft.block.material.Material.water) && !net.minecraft.enchantment.EnchantmentHelper.getAquaAffinityModifier(player))
        *///?}
            speed *= 5;
        return speed;
    }

    // ── numbers ──

    private static @Nullable IAttribute attribute(Wear.Stat stat) {
        //? if >=1.8 {
        switch (stat) {
            case MAX_HEALTH:
                return SharedMonsterAttributes.MAX_HEALTH;
            case DAMAGE:
                return SharedMonsterAttributes.ATTACK_DAMAGE;
            case ATTACK_SPEED:
                return SharedMonsterAttributes.ATTACK_SPEED;
            case SPEED:
                return SharedMonsterAttributes.MOVEMENT_SPEED;
            case SWIMMING:
                return EntityLivingBase.SWIM_SPEED;
            case REACH:
                return EntityPlayer.REACH_DISTANCE;
            case LUCK:
                return SharedMonsterAttributes.LUCK;
            default:
                return null;
        }
        //?} else {
        /*switch (stat) {
            case MAX_HEALTH:
                return SharedMonsterAttributes.maxHealth;
            case DAMAGE:
                return SharedMonsterAttributes.attackDamage;
            case SPEED:
                return SharedMonsterAttributes.movementSpeed;
            default:
                return null;
        }
        *///?}
    }

    private static void change(EntityPlayerMP player, Wear.Stat stat, double amount) {
        IAttributeInstance of = attribute(stat) == null ? null : player.getEntityAttribute(attribute(stat));
        if (of == null)
            return;
        UUID id = UUID.nameUUIDFromBytes((ModId.ID + ":armor_" + stat).getBytes(StandardCharsets.UTF_8));
        AttributeModifier now = of.getModifier(id);
        if ((now == null ? 0 : now.getAmount()) == amount)
            return;
        if (now != null)
            of.removeModifier(now);
        if (amount != 0)
            of.applyModifier(new AttributeModifier(id, "armor", amount, stat == Wear.Stat.SPEED || stat == Wear.Stat.SWIMMING ? 2 : 0).setSaved(false));
        if (stat == Wear.Stat.MAX_HEALTH && player.getHealth() > player.getMaxHealth())
            player.setHealth(player.getMaxHealth());
    }

    // ── one of them ──

    private record On(EntityPlayerMP who, Wear wear) implements Wearer {
        private static final String MEMORY = ModId.ID + ":wear";

        private WorldServer level() {
            return (WorldServer) who.getEntityWorld();
        }

        @Override
        public com.lumina.bridge.content.Player player() {
            return new LegacyPlayer(who);
        }

        @Override
        public com.lumina.bridge.port.World world() {
            return Worlds.of(level());
        }

        @Override
        public @Nullable Data piece(Wear.Piece place) {
            return worn(who, wear).apply(place);
        }

        @Override
        public void piece(Wear.Piece place, Data data) {
            WornItem.worn(who, place.ordinal()).setTagCompound(data.size() == 0 ? null : Nbt.toNbt(data));
        }

        @Override
        public Data memory() {
            return Nbt.fromNbt(who.getEntityData().getCompoundTag(MEMORY));
        }

        @Override
        public void memory(Data data) {
            who.getEntityData().setTag(MEMORY, Nbt.toNbt(data));
        }

        @Override
        public int ticks() {
            return who.ticksExisted;
        }

        @Override
        public float random() {
            return who.getRNG().nextFloat();
        }

        @Override
        public boolean isCreative() {
            //? if >=1.8 {
            return who.isCreative() || who.isSpectator();
            //?} else {
            /*return who.capabilities.isCreativeMode;
            *///?}
        }

        @Override
        public void mayFly(boolean on) {
            if (who.capabilities.allowFlying != on) {
                who.capabilities.allowFlying = on;
                who.sendPlayerAbilities();
            }
        }

        @Override
        public boolean isFlying() {
            return who.capabilities.isFlying;
        }

        @Override
        public void stopFlying() {
            who.capabilities.isFlying = false;
            who.sendPlayerAbilities();
        }

        @Override
        public float health() {
            return who.getHealth();
        }

        @Override
        public float maxHealth() {
            return who.getMaxHealth();
        }

        @Override
        public void health(float to) {
            who.setHealth(to);
        }

        @Override
        public float absorption() {
            return who.getAbsorptionAmount();
        }

        @Override
        public int food() {
            return who.getFoodStats().getFoodLevel();
        }

        @Override
        public void feed(int food, float saturation) {
            who.getFoodStats().addStats(food, saturation);
        }

        @Override
        public void eat() {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = who.inventory.getStackInSlot(i);
                if (Stacks.isEmpty(stack) || !(stack.getItem() instanceof ItemFood food))
                    continue;
                //? if >=1.8 {
                who.getFoodStats().addStats(food, stack);
                stack.shrink(1);
                //?} else {
                /*who.getFoodStats().addStats(food.func_150905_g(stack), food.func_150906_h(stack));
                who.inventory.decrStackSize(i, 1);
                *///?}
                return;
            }
        }

        private static net.minecraft.potion.Potion of(Wear.Potion potion) {
            //? if >=1.8 {
            switch (potion) {
                case NIGHT_VISION:
                    return MobEffects.NIGHT_VISION;
                case WATER_BREATHING:
                    return MobEffects.WATER_BREATHING;
                case REGENERATION:
                    return MobEffects.REGENERATION;
                case FIRE_RESISTANCE:
                    return MobEffects.FIRE_RESISTANCE;
                default:
                    return MobEffects.ABSORPTION;
            }
            //?} else {
            /*switch (potion) {
                case NIGHT_VISION:
                    return net.minecraft.potion.Potion.nightVision;
                case WATER_BREATHING:
                    return net.minecraft.potion.Potion.waterBreathing;
                case REGENERATION:
                    return net.minecraft.potion.Potion.regeneration;
                case FIRE_RESISTANCE:
                    return net.minecraft.potion.Potion.fireResistance;
                default:
                    return net.minecraft.potion.Potion.field_76444_x;       // absorption
            }
            *///?}
        }

        @Override
        public void potion(Wear.Potion potion, int ticks, int level) {
            // the game would tell the player, and other mods' machines are players that nobody plays
            //? if >=1.8 {
            if (who.connection == null)
            //?} else {
            /*if (who.playerNetServerHandler == null)
            *///?}
                return;
            net.minecraft.potion.Potion effect = of(potion);
            PotionEffect now = who.getActivePotionEffect(effect);
            if (now != null && now.getDuration() >= ticks / 2 && now.getAmplifier() >= level)
                return;
            //? if >=1.8 {
            who.addPotionEffect(new PotionEffect(effect, ticks, level, true, false));
            //?} else {
            /*who.addPotionEffect(new PotionEffect(effect.id, ticks, level, true));
            *///?}
        }

        @Override
        public void cleanse() {
            for (Object each : new ArrayList<Object>(who.getActivePotionEffects())) {
                PotionEffect effect = (PotionEffect) each;
                //? if >=1.8 {
                if (effect.getPotion().isBadEffect())
                    who.removePotionEffect(effect.getPotion());
                //?} else {
                /*if (isBad(net.minecraft.potion.Potion.potionTypes[effect.getPotionID()]))
                    who.removePotionEffect(effect.getPotionID());
                *///?}
            }
        }

        //? if <1.8 {
        /*// only a player's computer may ask the game that
        private static boolean isBad(net.minecraft.potion.Potion potion) {
            return cpw.mods.fml.relauncher.ReflectionHelper.<Boolean, net.minecraft.potion.Potion>getPrivateValue(net.minecraft.potion.Potion.class, potion, "isBadEffect", "field_76418_K");
        }
        *///?}

        @Override
        public void putOut() {
            who.extinguish();
        }

        @Override
        public void pull(int blocks) {
            //? if >=1.8 {
            AxisAlignedBB box = who.getEntityBoundingBox().grow(blocks);
            //?} else {
            /*net.minecraft.util.AxisAlignedBB box = who.boundingBox.expand(blocks, blocks, blocks);
            *///?}
            List<Entity> all = new ArrayList<>();
            for (Object each : level().getEntitiesWithinAABB(EntityItem.class, box))
                //? if >=1.8 {
                if (!((EntityItem) each).cannotPickup())
                //?} else {
                /*if (((EntityItem) each).delayBeforeCanPickup <= 0)
                *///?}
                    all.add((Entity) each);
            for (Object each : level().getEntitiesWithinAABB(EntityXPOrb.class, box))
                all.add((Entity) each);
            for (Entity each : all) {
                double x = who.posX - each.posX, y = who.posY + who.height * 0.5 - each.posY, z = who.posZ - each.posZ, far = Math.sqrt(x * x + y * y + z * z);
                if (far < 0.2)
                    continue;
                double speed = Math.min(0.5, 0.15 + far * 0.05) / far;
                each.motionX = x * speed;
                each.motionY = y * speed;
                each.motionZ = z * speed;
                each.velocityChanged = true;
            }
        }

        @Override
        public void dash(double speed) {
            //? if >=1.8 {
            Vec3d look = who.getLookVec();
            who.motionX = look.x * speed;
            who.motionY = look.y * speed;
            who.motionZ = look.z * speed;
            //?} else {
            /*Vec3 look = who.getLookVec();
            who.motionX = look.xCoord * speed;
            who.motionY = look.yCoord * speed;
            who.motionZ = look.zCoord * speed;
            *///?}
            who.velocityChanged = true;
            who.fallDistance = 0;
        }

        @Override
        public void craftingTable() {
            who.closeScreen();
            who.getNextWindowId();
            int x = (int) Math.floor(who.posX), y = (int) Math.floor(who.posY), z = (int) Math.floor(who.posZ);
            //? if >=1.8 {
            who.connection.sendPacket(new SPacketOpenWindow(who.currentWindowId, "minecraft:crafting_table", new TextComponentTranslation("tile.workbench.name")));
            who.openContainer = new ContainerWorkbench(who.inventory, level(), new BlockPos(x, y, z)) {
            //?} else {
            /*who.playerNetServerHandler.sendPacket(new S2DPacketOpenWindow(who.currentWindowId, 1, "Crafting", 9, true));
            who.openContainer = new ContainerWorkbench(who.inventory, level(), x, y, z) {
            *///?}
                @Override
                public boolean canInteractWith(EntityPlayer player) {
                    return true;
                }
            };
            who.openContainer.windowId = who.currentWindowId;
            //? if >=1.8 {
            who.openContainer.addListener(who);
            //?} else {
            /*who.openContainer.addCraftingToCrafters(who);
            *///?}
        }

        @Override
        public @Nullable NetworkService service() {
            for (int place = 0; place < 4; place++) {
                WornItem item = WornItem.on(who, place);
                IGrid grid = item == null ? null : WornItem.grid(WornItem.worn(who, place));
                if (grid != null)
                    return ((Ae2Engine) grid.getCache(Ae2Engine.class)).engine();
            }
            return null;
        }

        @Override
        public int slots() {
            return 37;
        }

        private @Nullable ItemStack stack(int slot) {
            //? if >=1.8 {
            return who.inventory.getStackInSlot(slot < READY ? slot : slot == READY ? OFF_HAND : slot - 1);
            //?} else {
            /*return slot == READY ? null : who.inventory.getStackInSlot(slot < READY ? slot : slot - 1);
            *///?}
        }

        @Override
        public @Nullable Key key(int slot) {
            return Stacks.key(stack(slot));
        }

        @Override
        public int count(int slot) {
            return Stacks.count(stack(slot));
        }

        @Override
        public void add(int slot, Key key, int count) {
            who.inventory.setInventorySlotContents(slot < READY ? slot : slot == READY ? OFF_HAND : slot - 1, Stacks.withCount(Stacks.of(key, 1), count(slot) + count));
        }

        @Override
        public int chosen() {
            return who.inventory.currentItem;
        }

        @Override
        public void choose(int slot) {
            who.inventory.currentItem = slot;
            //? if >=1.8 {
            who.connection.sendPacket(new SPacketHeldItemChange(slot));
            //?} else {
            /*who.playerNetServerHandler.sendPacket(new S09PacketHeldItemChange(slot));
            *///?}
        }

        @Override
        public long charge(int slot, long energy, boolean simulate) {
            ItemStack stack = stack(slot);
            int most = (int) Math.min(Integer.MAX_VALUE, energy);
            //? if >=1.8 {
            if (Stacks.isEmpty(stack) || !stack.hasCapability(CapabilityEnergy.ENERGY, null))
                return 0;
            return stack.getCapability(CapabilityEnergy.ENERGY, null).receiveEnergy(most, simulate);
            //?} else {
            /*return RF && !Stacks.isEmpty(stack) ? Rf.charge(stack, most, simulate) : 0;
            *///?}
        }

        //? if <1.8 {
        /*private static final boolean RF = cpw.mods.fml.common.ModAPIManager.INSTANCE.hasAPI("CoFHAPI|energy");

        // whose classes some other mod brings, or none
        private static final class Rf {
            static long charge(ItemStack stack, int most, boolean simulate) {
                if (!(stack.getItem() instanceof cofh.api.energy.IEnergyContainerItem item))
                    return 0;
                try {       // what the build knows of it has no methods
                    return ((Number) cofh.api.energy.IEnergyContainerItem.class.getMethod("receiveEnergy", ItemStack.class, int.class, boolean.class).invoke(item, stack, most, simulate)).longValue();
                } catch (ReflectiveOperationException e) {
                    return 0;
                }
            }
        }
        *///?}

        @Override
        public @Nullable Key blockAt(Pos pos) {
            //? if >=1.8 {
            BlockPos at = new BlockPos(pos.x(), pos.y(), pos.z());
            net.minecraft.block.state.IBlockState state = level().getBlockState(at);
            return Stacks.key(state.getBlock().getPickBlock(state, new RayTraceResult(new Vec3d(at), net.minecraft.util.EnumFacing.UP, at), level(), at, who));
            //?} else {
            /*return Stacks.key(level().getBlock(pos.x(), pos.y(), pos.z()).getPickBlock(new MovingObjectPosition(pos.x(), pos.y(), pos.z(), 1, Vec3.createVectorHelper(pos.x(), pos.y(), pos.z())),
                    level(), pos.x(), pos.y(), pos.z(), who));
            *///?}
        }
    }
}
