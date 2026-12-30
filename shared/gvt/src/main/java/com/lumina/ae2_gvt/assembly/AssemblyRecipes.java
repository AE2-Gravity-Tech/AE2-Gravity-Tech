package com.lumina.ae2_gvt.assembly;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import com.lumina.bridge.port.Contents;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** What a machine can make for the assemblies built into it; see {@link Assemblies#register}. */
public interface AssemblyRecipes {
    /** Changes whenever the recipes do. */
    Object version();

    @Nullable AssemblyRecipe find(String id);

    /**
     * What a pattern that makes {@code outputs} out of just what is {@code sent} asks for; null when it is no recipe of this machine. Things that are
     * not used up may be left out of the pattern when {@code network} has them; with no network they count as there.
     */
    @Nullable Match match(List<Stack> outputs, Map<Key, Long> sent, @Nullable Contents network);

    List<? extends AssemblyRecipe> all();

    /** Those that amounts like these are enough for; the ones with more materials first. */
    List<? extends AssemblyRecipe> covered(Map<Key, Long> have);

    /**
     * @param runs in one copy of the pattern
     * @param used what they use up; the rest of what was sent goes back
     */
    record Match(AssemblyRecipe recipe, long runs, Map<Key, Long> used) {
    }
}
