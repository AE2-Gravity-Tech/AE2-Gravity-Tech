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
        if (spec.nature().fuse() != null)
            return new Fused(spec, of);
        return switch (spec.nature().shape()) {
            case STAIRS -> new Stairs(spec, of);
            case SLAB -> new Slab(spec, of);
            case BUD -> new Bud(spec, of);
            case CUBE, CORE, GHOST -> SpecBlock.of(spec, of);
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
        if (loot == BlockSpec.Loot.NONE)
            return List.of();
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

    /** Burns as the game's TNT does, and is marked so that {@link ModernLife#explodes} knows it. */
    final class Fused extends net.minecraft.world.level.block.TntBlock implements Ours {
        private static final String MARK = "ae2_gvt_fuse";
        private final BlockSpec spec;

        Fused(BlockSpec spec, BlockBehaviour.Properties of) {
            super(of);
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

        static @Nullable Block of(net.minecraft.world.entity.item.PrimedTnt tnt) {
            //? if >=26.1 {
            /*String name = tnt.getPersistentData().getStringOr(MARK, "");
            *///?} else {
            String name = tnt.getPersistentData().getString(MARK);
            //?}
            for (Block each : Blocks.all())
                if (each instanceof Fused ours && ours.spec.id().equals(name))
                    return each;
            return null;
        }

        private net.minecraft.world.entity.item.PrimedTnt light(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.@Nullable LivingEntity by) {
            var tnt = new net.minecraft.world.entity.item.PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, by);
            tnt.getPersistentData().putString(MARK, spec.id());
            //? if >=1.21
            tnt.setBlockState(defaultBlockState());
            return tnt;
        }

        // whatever lights it, flint and steel, fire, redstone, comes here
        //? if >=26.4 {
        /*@Override
        public boolean onCaughtFire(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.core.@Nullable Direction face,
                                    net.minecraft.world.entity.@Nullable LivingEntity by, @Nullable ItemStack with) {
        *///?} elif >=26.1 {
        /*@Override
        public boolean onCaughtFire(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.core.@Nullable Direction face,
                                    net.minecraft.world.entity.@Nullable LivingEntity by) {
        *///?} else {
        @Override
        public void onCaughtFire(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.core.@Nullable Direction face,
                                 net.minecraft.world.entity.@Nullable LivingEntity by) {
        //?}
            if (!level.isClientSide()) {
                var tnt = light(level, pos, by);
                level.addFreshEntity(tnt);
                level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), net.minecraft.sounds.SoundEvents.TNT_PRIMED, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                level.gameEvent(by, net.minecraft.world.level.gameevent.GameEvent.PRIME_FUSE, pos);
            }
            //? if >=26.1
            //return true;
        }

        @Override
        //? if >=26.1 {
        /*public void wasExploded(ServerLevel level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        *///?} else {
        public void wasExploded(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        //?}
            if (level.isClientSide())
                return;
            var tnt = light(level, pos, explosion.getIndirectSourceEntity());
            int fuse = tnt.getFuse();
            tnt.setFuse((short) (level.getRandom().nextInt(fuse / 4) + fuse / 8));
            level.addFreshEntity(tnt);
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
