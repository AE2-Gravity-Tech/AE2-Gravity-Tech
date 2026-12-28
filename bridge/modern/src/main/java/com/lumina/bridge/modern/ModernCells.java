package com.lumina.bridge.modern;

import appeng.api.stacks.AEItemKey;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Cells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class ModernCells implements Cells {
    private final ModernWorld world;
    private final ModernHands hands;

    ModernCells(ModernWorld world) {
        this.world = world;
        this.hands = new ModernHands(world);
    }

    @Override
    public boolean isLoaded(Pos cell) {
        return world.isLoaded(cell);
    }

    @Override
    public List<Heap> lying(Pos cell) {
        List<Heap> out = new ArrayList<>();
        for (ItemEntity e : world.level().getEntitiesOfClass(ItemEntity.class, new AABB(Positions.toMc(cell))))
            if (e.isAlive() && !e.getItem().isEmpty())
                out.add(new Lying(e));
        return out;
    }

    private record Lying(ItemEntity e) implements Heap {
        @Override
        public Key key() {
            return Keys.of(AEItemKey.of(e.getItem()));
        }

        @Override
        public int count() {
            return e.getItem().getCount();
        }

        @Override
        public void setCount(int count) {
            if (count <= 0)
                e.discard();
            else
                e.setItem(e.getItem().copyWithCount(count));
        }

        @Override
        public void keep() {
            e.setUnlimitedLifetime();
        }
    }

    @Override
    public void lay(Pos cell, Key key, int count) {
        ItemEntity e = new ItemEntity(world.level(), cell.x() + 0.5, cell.y() + 0.05, cell.z() + 0.5, key.handle(AEItemKey.class).toStack(count), 0, 0, 0);
        e.setUnlimitedLifetime();
        e.setPickUpDelay(40);
        world.level().addFreshEntity(e);
    }

    @Override
    public int mostInHeap(Key key) {
        return Math.max(1, key.stackLimit());
    }

    @Override
    public @Nullable Key block(Pos cell) {
        AEItemKey k = AEItemKey.of(world.level().getBlockState(Positions.toMc(cell)).getBlock().asItem());
        return k == null || k.toStack(1).isEmpty() ? null : Keys.of(k);
    }

    @Override
    public boolean hasContents(Pos cell) {
        return world.level().getBlockEntity(Positions.toMc(cell)) != null;
    }

    @Override
    public boolean remove(Pos cell) {
        return world.level().removeBlock(Positions.toMc(cell), false);
    }

    @Override
    public boolean isBlockItem(Key key) {
        AEItemKey item = key.handle(AEItemKey.class);
        return item != null && item.getItem() instanceof BlockItem;
    }

    @Override
    public boolean place(Pos at, Key key) {
        ServerLevel level = world.level();
        BlockPos cell = Positions.toMc(at);
        if (!level.getBlockState(cell).canBeReplaced())
            return false;
        GuiFakePlayer p = hands.player(cell.above());
        ItemStack stack = key.handle(AEItemKey.class).toStack(1);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cell), Direction.UP, cell, false);
        try {
            return ((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, p, InteractionHand.MAIN_HAND, stack, hit)).consumesAction();
        } catch (RuntimeException e) {
            return false;
        } finally {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    @Override
    public @Nullable Face facing(Pos pos) {
        BlockState state = world.level().getBlockState(Positions.toMc(pos));
        if (state.hasProperty(BlockStateProperties.FACING))
            return Positions.of(state.getValue(BlockStateProperties.FACING));
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? Positions.of(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : null;
    }
}
