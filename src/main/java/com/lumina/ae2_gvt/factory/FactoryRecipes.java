package com.lumina.ae2_gvt.factory;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.recipes.BorrowedRecipes;
import com.lumina.ae2_gvt.recipes.GravityProcessingRecipe;
import com.lumina.ae2_gvt.recipes.PatternMatch;
import com.lumina.lmb.assembly.AssemblyOrder;
import com.lumina.lmb.assembly.AssemblyRecipe;
import com.lumina.lmb.assembly.AssemblyRecipes;
import com.lumina.twinstar.algorithm.ae2.RecipeHolder;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** What the large gravity factory makes for the assemblies built into it. */
final class FactoryRecipes implements AssemblyRecipes {
    static final FactoryRecipes INSTANCE = new FactoryRecipes();

    private record Entry(RecipeHolder<GravityProcessingRecipe> holder) implements AssemblyRecipe {
        @Override
        public ResourceLocation id() {
            return holder.id();
        }

        @Override
        public List<GenericStack> outputs() {
            return holder.value().outputs();
        }

        @Override
        public long[] perRun() {
            return new long[] {holder.value().energy(), holder.value().gravitons(), holder.value().antigravitons()};
        }

        @Override
        public int circuit() {
            return FactoryCircuits.of(holder.id());
        }

        @Override
        public long most(Map<AEKey, Long> have, long limit) {
            return PatternMatch.most(holder.value(), have, limit);
        }

        @Override
        public Map<AEKey, Long> usedUp(Map<AEKey, Long> have, long runs) {
            return PatternMatch.usedUp(holder.value(), have, PatternMatch.slots(1), runs);
        }

        @Override
        public Set<AEKey> uses(Map<AEKey, Long> have) {
            return PatternMatch.uses(holder.value(), have);
        }

        @Override
        public boolean takes(AEKey key) {
            return PatternMatch.takes(holder.value(), key);
        }
    }

    /** The recipe of an order; null if it is another machine's, or gone. */
    static @Nullable GravityProcessingRecipe of(AssemblyOrder order, Level level) {
        return order.recipe(level) instanceof Entry entry ? entry.holder.value() : null;
    }

    @Override
    public @Nullable AssemblyRecipe find(Level level, ResourceLocation id) {
        for (var list : List.of(BorrowedRecipes.own(level), BorrowedRecipes.of(level)))
            for (var holder : list)
                if (holder.id().equals(id))
                    return new Entry(holder);
        return null;
    }

    @Override
    public @Nullable Match match(Level level, List<GenericStack> outputs, Map<AEKey, Long> pushed, @Nullable MEStorage network,
                                 @Nullable IActionSource by) {
        for (var holder : PatternMatch.candidates(level, outputs)) {
            // a catalyst is not used up: it may come with the pattern or just lie in the network
            var catalysts = LargeGravityFactoryBlockEntity.catalysts(holder.value(), network, by);
            long runs = PatternMatch.runs(holder.value(), outputs, pushed, catalysts);
            if (runs > 0)
                return new Match(new Entry(holder), runs, PatternMatch.usedUp(holder.value(), pushed, catalysts, runs));
        }
        return null;
    }

    @Override
    public List<? extends AssemblyRecipe> all(Level level) {
        return Stream.concat(BorrowedRecipes.own(level).stream(), BorrowedRecipes.of(level).stream()).map(Entry::new).toList();
    }

    @Override
    public List<? extends AssemblyRecipe> covered(Level level, Map<AEKey, Long> have) {
        if (level instanceof ServerLevel server)
            FactoryCircuits.update(server);
        return PatternMatch.covered(level, have).stream().map(Entry::new).toList();
    }
}
