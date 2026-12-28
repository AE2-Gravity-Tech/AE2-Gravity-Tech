package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.algorithm.model.Rational;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns a network's patterns into the engine's, slot by slot, so that a run is handed over the same way:
 * <ul>
 *   <li>a slot's first choice is its item, the others are alternatives;</li>
 *   <li>what comes back unchanged makes the slot a CONTAINER (one copy does for all runs); something else that is left (a bucket) is a
 *   byproduct: the pattern does not list it, so it is no route to it, but the job keeps it for later steps;</li>
 *   <li>a pattern in the hub is made by the black hole. That makes whatever the pattern says, so only recipes of the game are used:
 *   a processing pattern says whatever the player typed into it. Those for a machine come with the machines' interfaces.</li>
 * </ul>
 */
final class PatternReader {
    private final KeyIndex index;

    PatternReader(KeyIndex index) {
        this.index = index;
    }

    /** Null when the engine does not use it. */
    @Nullable Pattern read(Network.Offer offer, int id) {
        NetworkPattern p = offer.pattern();
        if (p.outputs().isEmpty() || p.inputs().isEmpty() || offer.inHub() && p.kind() != NetworkPattern.Kind.RECIPE)
            return null;
        Pattern.Builder b = new Pattern.Builder().source(p.source()).priority(offer.priority())
                .where(offer.inHub() ? PatternLocation.HUB_INTERNAL
                        : p.kind() == NetworkPattern.Kind.PROCESSING ? PatternLocation.EXTERNAL_PROCESS : PatternLocation.EXTERNAL_CRAFT);
        List<NetworkPattern.Stack> left = new ArrayList<>();
        Rational energy = Rational.ZERO;
        boolean others = false;
        for (NetworkPattern.Input in : p.inputs()) {
            NetworkPattern.Stack first = in.options().get(0);
            int[] alternatives = in.options().stream().skip(1).mapToInt(s -> index.idOf(s.key())).distinct().toArray();
            boolean back = first.key().equals(in.left());
            b.input(index.idOf(first.key()), Amount.of(first.amount()), back ? InputKind.CONTAINER : InputKind.CONSUME, 0, alternatives);
            if (in.left() != null && !back)
                left.add(new NetworkPattern.Stack(in.left(), first.amount()));
            others |= alternatives.length > 0;
            energy = energy.add(Rational.of(BigInteger.valueOf(first.amount()), BigInteger.valueOf(Math.max(1, in.perOperation()))));
        }
        for (NetworkPattern.Stack out : p.outputs())
            b.output(index.idOf(out.key()), Amount.of(out.amount()));
        for (NetworkPattern.Stack rest : left)
            b.byproduct(index.idOf(rest.key()), rest.amount());
        return b.allowSubst(others).energyPerRun(energy).build(id);
    }
}
