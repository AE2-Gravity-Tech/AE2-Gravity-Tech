package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.twinstar.algorithm.execution.InputRoles;
import com.lumina.twinstar.algorithm.execution.KeyIndex;
import com.lumina.twinstar.algorithm.model.Amount;
import com.lumina.twinstar.algorithm.model.InputKind;
import com.lumina.twinstar.algorithm.model.Pattern;
import com.lumina.twinstar.algorithm.model.PatternLocation;
import com.lumina.twinstar.algorithm.model.Rational;
import com.lumina.twinstar.graph.NodeSettings;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Turns a network's patterns into the engine's, slot by slot, so that a run is handed over the same way:
 * <ul>
 *   <li>a slot's first choice is its item, the others are alternatives;</li>
 *   <li>what comes back unchanged makes the slot a CONTAINER (one copy does for all runs); something else that is left (a bucket) is a
 *   byproduct: the pattern does not list it, so it is no route to it, but the job keeps it for later steps;</li>
 *   <li>a pattern in the hub is made by the black hole. That makes whatever the pattern says, so only recipes of the game are used:
 *   a processing pattern says whatever the player typed into it. One with a machine goes to that machine, slot by slot.</li>
 * </ul>
 */
final class PatternReader {
    private final KeyIndex index;
    /** What is no real thing: it counts as made as soon as a run's materials are in the machine, and is in no storage. */
    private final Predicate<Key> marks;

    PatternReader(KeyIndex index, Predicate<Key> marks) {
        this.index = index;
        this.marks = marks;
    }

    /**
     * Null when the engine does not use it.
     *
     * @param variants what else there is of a thing that differs only in its data (a worn tool)
     */
    @Nullable Pattern read(Network.Offer offer, NodeSettings settings, Function<Key, List<Key>> variants, int id) {
        NetworkPattern p = offer.pattern();
        if (offer.inHub() && settings.machine() != null)
            return p.outputs().isEmpty() || p.slots().isEmpty() ? null : forMachine(offer, settings, variants, id);
        if (p.outputs().isEmpty() || p.inputs().isEmpty() || offer.inHub() && p.kind() != NetworkPattern.Kind.RECIPE)
            return null;
        if (p.inputs().stream().anyMatch(in -> in.options().stream().anyMatch(s -> marks.test(s.key()))))
            return null;        // nobody could hand it over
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
        for (NetworkPattern.Stack out : p.outputs()) {
            b.output(index.idOf(out.key()), Amount.of(out.amount()));
            if (marks.test(out.key()))
                b.virtualOf(index.idOf(out.key()));
        }
        for (NetworkPattern.Stack rest : left)
            b.byproduct(index.idOf(rest.key()), rest.amount());
        return b.allowSubst(others).energyPerRun(energy).build(id);
    }

    private Pattern forMachine(Network.Offer offer, NodeSettings settings, Function<Key, List<Key>> variants, int id) {
        NetworkPattern p = offer.pattern();
        Pattern.Builder b = new Pattern.Builder().source(p.source()).priority(offer.priority()).machine(index.idOf(settings.machine()))
                .flow(settings.flow()).maxBatch(settings.maxBatch()).oneBatchAtATime(settings.oneBatch());
        boolean others = false;
        Rational energy = Rational.ZERO;
        Map<Key, Long> perOperation = new HashMap<>();
        for (NetworkPattern.Input in : p.inputs())
            perOperation.put(in.options().get(0).key(), Math.max(1, in.perOperation()));
        for (NetworkPattern.Stack in : p.slots()) {
            boolean catalyst = settings.catalysts().contains(in.key());
            int[] alternatives = settings.anyData().contains(in.key()) ? ids(variants.apply(in.key())) : new int[0];
            b.input(index.idOf(in.key()), Amount.of(in.amount()), catalyst ? InputKind.CONTAINER : InputKind.CONSUME, 0, alternatives);
            if (catalyst)
                b.role(InputRoles.CATALYST);
            others |= alternatives.length > 0;
            energy = energy.add(Rational.of(BigInteger.valueOf(in.amount()), BigInteger.valueOf(perOperation.getOrDefault(in.key(), 1L))));
        }
        for (Key tool : settings.tools()) {
            // it only clicks, and goes back to the job; in any state of wear
            int[] worn = ids(variants.apply(tool));
            b.input(index.idOf(tool), Amount.ONE, InputKind.CONTAINER, 0, worn).role(InputRoles.TOOL);
            others |= worn.length > 0;
        }
        for (NetworkPattern.Stack out : p.outputs()) {
            int item = index.idOf(out.key());
            b.output(item, Amount.of(out.amount()));
            if (marks.test(out.key()))
                b.virtualOf(item);
            else if (settings.noWait())
                b.dispatchDoneOf(item);
        }
        if (settings.anyProduct())
            b.ignoreNbtOf(index.idOf(p.outputs().get(0).key()));
        return b.allowSubst(others).energyPerRun(energy).build(id);
    }

    private int[] ids(List<Key> keys) {
        return keys.stream().mapToInt(index::idOf).toArray();
    }
}
