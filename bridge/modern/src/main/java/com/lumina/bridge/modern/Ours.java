package com.lumina.bridge.modern;

import com.lumina.bridge.Positions;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.look.Eighths;
import net.minecraft.core.BlockPos;
//? if >=1.21 {
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
//?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** One of our blocks, made of its {@link BlockSpec}: a {@link SpecBlock}, or of one of the game's own kinds where the shape is one of the game's. */
interface Ours {
    BlockSpec spec();

    static Block make(BlockSpec spec, BlockBehaviour.Properties of) {
        return switch (spec.nature().shape()) {
            case STAIRS -> new Stairs(spec, of);
            case SLAB -> new Slab(spec, of);
            case BUD -> new Bud(spec, of);
            case CUBE -> SpecBlock.of(spec, of);
        };
    }

    /** Null for a block that is not ours. */
    static @Nullable BlockSpec of(Block block) {
        return block instanceof Ours ours ? ours.spec() : null;
    }

    /** What it fills of its place. */
    static int eighths(BlockState state) {
        if (state.getBlock() instanceof Stairs)
            return Eighths.stairs(Positions.of(state.getValue(StairBlock.FACING)), state.getValue(StairBlock.HALF) == Half.TOP, state.getValue(StairBlock.SHAPE).getSerializedName());
        if (state.getBlock() instanceof Slab)
            return state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE ? Eighths.ALL : state.getValue(SlabBlock.TYPE) == SlabType.TOP ? Eighths.UPPER : Eighths.LOWER;
        return Eighths.ALL;
    }

    /** So there is no loot table to keep for each version. */
    static List<ItemStack> drops(BlockSpec spec, Block block, int count, LootParams.Builder with) {
        BlockSpec.Loot loot = spec.nature().loot();
        if (loot == null || loot.silk() && level(Enchantments.SILK_TOUCH, with) > 0)
            return List.of(new ItemStack(block, count));
        int more = loot.fortune() ? level(Enchantments
                //? if >=1.21 {
                .FORTUNE
                //?} else {
                /*.BLOCK_FORTUNE
                *///?}
                , with) : 0;
        ItemStack stack = new ModernItems().named(loot.item()).handle(appeng.api.stacks.AEItemKey.class).toStack(1);
        stack.setCount(1 + (more > 0 ? with.getLevel().getRandom().nextInt(more + 1) : 0));
        return List.of(stack);
    }

    //? if >=1.21 {
    private static int level(ResourceKey<Enchantment> what, LootParams.Builder with) {
        var tool = with.getOptionalParameter(LootContextParams.TOOL);
        Holder<Enchantment> holder = with.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(what);
        return tool == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(holder, tool);
    }
    //?} else {
    /*private static int level(Enchantment what, LootParams.Builder with) {
        ItemStack tool = with.getOptionalParameter(LootContextParams.TOOL);
        return tool == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(what, tool);
    }
    *///?}

    static void grow(BlockSpec spec, ServerLevel level, BlockPos pos, RandomSource random) {
        if (spec.nature().growth() != null)
            spec.nature().growth().grow(Worlds.of(level), Positions.of(pos), random::nextInt);
    }

    final class Stairs extends StairBlock implements Ours {
        private final BlockSpec spec;

        Stairs(BlockSpec spec, BlockBehaviour.Properties of) {
            super(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), of);
            this.spec = spec;
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
            return drops(spec, this, 1, with);
        }
    }

    final class Slab extends SlabBlock implements Ours {
        private final BlockSpec spec;

        Slab(BlockSpec spec, BlockBehaviour.Properties of) {
            super(of);
            this.spec = spec;
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
            return drops(spec, this, state.getValue(TYPE) == SlabType.DOUBLE ? 2 : 1, with);
        }
    }

    /** The game's own grows nothing either: that is the budding block's work. */
    final class Bud extends AmethystClusterBlock implements Ours {
        private final BlockSpec spec;

        Bud(BlockSpec spec, BlockBehaviour.Properties of) {
            super(spec.nature().height(), spec.nature().margin(), of);
            this.spec = spec;
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
            return drops(spec, this, 1, with);
        }
    }
}
