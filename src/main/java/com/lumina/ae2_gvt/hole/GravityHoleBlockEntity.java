package com.lumina.ae2_gvt.hole;

import com.lumina.twinstar.platform.BulkDrop;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.recipes.HoleConversionRecipe;
import com.lumina.ae2_gvt.recipes.Recipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A hole's nutrients: every dropped item that touches the hole is swallowed, one nutrient per item;
 * each crystal stage grown eats one ({@link GravityHoleBlock#randomTick}). Nothing is pulled in from
 * a distance.
 * <p>
 * What a hole turns an item into, and so does not eat, is up to the {@code ae2_gvt:hole_conversion} recipes (a
 * black hole turns an AE2 singularity into an anti-singularity). Items in the {@code ae2_gvt:hole_blacklist} tag (the
 * crystals and their dusts) are left alone by both holes.
 */
public class GravityHoleBlockEntity extends BlockEntity {
    /** The holes loaded on the client, for {@code client.HoleRenderer} (one set per client, weakly held). */
    public static final Set<GravityHoleBlockEntity> CLIENT_HOLES = Collections.newSetFromMap(new WeakHashMap<>());
    /** an item touching the drawn hole, with a little room for one resting on it */
    private static final double TOUCH = GravityHole.RADIUS + 0.05;

    private static final TagKey<Item> BLACKLIST = TagKey.create(Registries.ITEM,
            new ResourceLocation(AE2GravityTech.MODID, "hole_blacklist"));

    private long nutrients;
    private final HoleOutput output = new HoleOutput();
    /** the face the last push came in by */
    private Direction fedFrom;

    public GravityHoleBlockEntity(BlockPos pos, BlockState state) {
        super(GravityHole.BLOCK_ENTITY.get(), pos, state);
    }

    public boolean isWhite() {
        return getBlockState().getBlock() instanceof GravityHoleBlock b && b.isWhite();
    }

    public long nutrients() {
        return nutrients;
    }

    void eat() {
        if (nutrients > 0) {
            nutrients--;
            setChanged();
        }
    }

    private List<HoleConversionRecipe> conversions() {
        return RecipeHolder.allOf(level.getRecipeManager().getAllRecipesFor(Recipes.HOLE_CONVERSION.get())).stream()
                        .map(RecipeHolder::value).filter(r -> r.hole().covers(isWhite())).toList();
    }

    /**
     * What a pattern provider (or a pipe) sees on face {@code side}: slot 0 takes what this hole converts, and at once;
     * the slots after it hold what came of it. Food is not taken this way, or a storage bus would feed everything to it.
     */
    public IItemHandler itemHandler(@Nullable Direction side) {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return 1 + HoleOutput.KINDS;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return output.get(slot - 1);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot != 0 || stack.isEmpty() || level == null || level.isClientSide())
                    return stack;
                HoleConversionRecipe conversion = conversions().stream().filter(r -> r.ingredient().test(stack)).findFirst()
                        .orElse(null);
                if (conversion == null || !output.fits(conversion.result()))
                    return stack;
                if (!simulate) {
                    output.add(conversion.result(), (long) conversion.result().getCount() * stack.getCount());
                    fedFrom = side;
                    setChanged();
                }
                return ItemStack.EMPTY;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                ItemStack taken = output.extract(slot - 1, amount, simulate);
                if (!simulate && !taken.isEmpty())
                    setChanged();
                return taken;
            }

            @Override
            public int getSlotLimit(int slot) {
                return Integer.MAX_VALUE;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && conversions().stream().anyMatch(r -> r.ingredient().test(stack));
            }
        };
    }

    /** Back to whatever fed the hole, if it takes things: a pattern provider waits for its results to be put into it. */
    private void handBack() {
        if (output.isEmpty() || fedFrom == null)
            return;
        BlockEntity neighbor = level.getBlockEntity(getBlockPos().relative(fedFrom));
        IItemHandler target = neighbor == null ? null
                : neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, fedFrom.getOpposite()).orElse(null);
        if (target != null && output.pushInto(target))
            setChanged();
    }

    void spill(ServerLevel server) {
        BlockPos p = getBlockPos();
        output.spill(server, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
    }

    void serverTick() {
        handBack();
        BlockPos p = getBlockPos();
        AABB hole = new AABB(p.getX() + 0.5 - TOUCH, p.getY() + 0.5 - TOUCH, p.getZ() + 0.5 - TOUCH,
                p.getX() + 0.5 + TOUCH, p.getY() + 0.5 + TOUCH, p.getZ() + 0.5 + TOUCH);
        boolean ate = false;
        List<HoleConversionRecipe> conversions = null;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, hole)) {
            if (!item.isAlive())
                continue;
            ItemStack stack = item.getItem();
            // what the hole makes is left lying on it, not eaten; what it converts is turned and put back on top of it
            if (conversions == null)
                conversions = conversions();
            if (conversions.stream().anyMatch(r -> ItemStack.isSameItemSameTags(r.result(), stack)))
                continue;
            HoleConversionRecipe conversion = conversions.stream().filter(r -> r.ingredient().test(stack)).findFirst().orElse(null);
            if (conversion != null) {
                item.discard();
                BulkDrop.spawn((net.minecraft.server.level.ServerLevel) level, p.getX() + 0.5, p.getY() + 0.5 + TOUCH + 0.05, p.getZ() + 0.5, conversion.result(),
                        (long) conversion.result().getCount() * stack.getCount(), 0.1);
                continue;
            }
            if (stack.is(BLACKLIST))
                continue;
            nutrients += stack.getCount();
            item.discard();
            ate = true;
        }
        if (ate)
            setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide())
            CLIENT_HOLES.add(this);
    }

    @Override
    public void setRemoved() {
        CLIENT_HOLES.remove(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        CLIENT_HOLES.remove(this);
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("nutrients", nutrients);
        tag.put("output", output.save());
        if (fedFrom != null)
            tag.putString("fedFrom", fedFrom.getName());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        nutrients = tag.getLong("nutrients");
        output.load(tag);
        fedFrom = Direction.byName(tag.getString("fedFrom"));
    }

    /** one per face, and one for none */
    @SuppressWarnings("unchecked")
    private final LazyOptional<IItemHandler>[] handlers = new LazyOptional[7];

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap != ForgeCapabilities.ITEM_HANDLER || isRemoved())
            return super.getCapability(cap, side);
        int i = side == null ? 6 : side.ordinal();
        if (handlers[i] == null)
            handlers[i] = LazyOptional.of(() -> itemHandler(side));
        return handlers[i].cast();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (int i = 0; i < handlers.length; i++) {
            if (handlers[i] != null)
                handlers[i].invalidate();
            handlers[i] = null;
        }
    }
}
