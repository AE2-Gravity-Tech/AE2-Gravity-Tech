package com.lumina.bridge.modern;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.FluidTanks;
import appeng.api.stacks.AEFluidKey;
//? if >=26.1 {
/*import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.List;
*///?} elif >=1.21 {
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
//?} else {
/*import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
*///?}

/** A machine's {@link FluidTanks} as pipes of other mods see them. */
//? if >=26.1 {
/*final class TankHandler extends SnapshotJournal<Integer> implements ResourceHandler<FluidResource> {
    // moved for good only when the transaction is, as in SlotHandler; below 0 is taken out
    private record Move(Key key, int amount) {
    }

    private final FluidTanks tanks;
    private final List<Move> moves = new ArrayList<>();

    TankHandler(FluidTanks tanks) {
        this.tanks = tanks;
    }

    @Override
    protected Integer createSnapshot() {
        return moves.size();
    }

    @Override
    protected void revertToSnapshot(Integer before) {
        moves.subList(before, moves.size()).clear();
    }

    @Override
    protected void onRootCommit(Integer before) {
        for (Move m : moves)
            if (m.amount > 0)
                tanks.fill(m.key, m.amount, false);
            else
                tanks.drain(m.key, -m.amount, false);
        moves.clear();
    }

    @Override
    public int size() {
        return tanks.size();
    }

    @Override
    public FluidResource getResource(int tank) {
        Key key = tanks.key(tank);
        return key == null ? FluidResource.EMPTY : FluidResource.of(key.handle(AEFluidKey.class).toStack(1));
    }

    @Override
    public long getAmountAsLong(int tank) {
        return tanks.amount(tank);
    }

    @Override
    public long getCapacityAsLong(int tank, FluidResource what) {
        return what.isEmpty() ? 0 : tanks.amount(tank) + (long) tanks.fill(key(what), Integer.MAX_VALUE, true);
    }

    @Override
    public boolean isValid(int tank, FluidResource what) {
        return !what.isEmpty() && tanks.fill(key(what), 1, true) > 0;
    }

    private static Key key(FluidResource what) {
        return Keys.of(AEFluidKey.of(what.toStack(1)));
    }

    // one kind of move of a fluid in a transaction; the tanks themselves say which of them it is
    private int move(Key key, int amount, boolean in, TransactionContext transaction) {
        int before = 0;
        for (Move m : moves)
            if (m.key.equals(key)) {
                if (m.amount > 0 != in)
                    return 0;
                before += Math.abs(m.amount);
            } else if (in) {
                return 0;       // it may want the same empty tank
            }
        int most = in ? tanks.fill(key, before + amount, true) : tanks.drain(key, before + amount, true);
        int moved = Math.max(0, most - before);
        if (moved > 0) {
            updateSnapshots(transaction);
            moves.add(new Move(key, in ? moved : -moved));
        }
        return moved;
    }

    @Override
    public int insert(int tank, FluidResource what, int amount, TransactionContext transaction) {
        // asked tank by tank: only the first says yes, or the same amount would be promised three times
        return tank != 0 || what.isEmpty() || amount <= 0 ? 0 : move(key(what), amount, true, transaction);
    }

    @Override
    public int extract(int tank, FluidResource what, int amount, TransactionContext transaction) {
        return what.isEmpty() || amount <= 0 || !key(what).equals(tanks.key(tank)) ? 0 : move(key(what), amount, false, transaction);
    }
}
*///?} else {
final class TankHandler implements IFluidHandler {
    private static final int LARGEST = 16_000;
    private final FluidTanks tanks;

    TankHandler(FluidTanks tanks) {
        this.tanks = tanks;
    }

    private static Key key(FluidStack stack) {
        return Keys.of(AEFluidKey.of(stack));
    }

    private static FluidStack stack(Key key, int amount) {
        return key == null || amount <= 0 ? FluidStack.EMPTY : key.handle(AEFluidKey.class).toStack(amount);
    }

    @Override
    public int getTanks() {
        return tanks.size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return stack(tanks.key(tank), tanks.amount(tank));
    }

    @Override
    public int getTankCapacity(int tank) {
        return LARGEST;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty();
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        return stack.isEmpty() ? 0 : tanks.fill(key(stack), stack.getAmount(), action.simulate());
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        return stack.isEmpty() ? FluidStack.EMPTY : stack(key(stack), tanks.drain(key(stack), stack.getAmount(), action.simulate()));
    }

    @Override
    public FluidStack drain(int most, FluidAction action) {
        for (int i = 0; i < tanks.size(); i++) {
            Key key = tanks.key(i);
            if (key != null && tanks.amount(i) > 0)
                return stack(key, tanks.drain(key, most, action.simulate()));
        }
        return FluidStack.EMPTY;
    }
}
//?}
