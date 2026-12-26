package com.lumina.ae2_gvt.compat.wtlib;

import java.util.function.BiConsumer;

import appeng.helpers.IPatternTerminalLogicHost;
import appeng.menu.SlotSemantic;
import appeng.menu.slot.RestrictedInputSlot;
import com.lumina.ae2_gvt.terminal.ITwinStarTermHost;
import com.lumina.ae2_gvt.terminal.TwinStarTermState;
import de.mari_023.ae2wtlib.AE2wtlibSlotSemantics;
import de.mari_023.ae2wtlib.terminal.WTMenuHost;
import appeng.menu.ISubMenu;
import appeng.parts.encoding.PatternEncodingLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What the wireless twin-star terminal opens: AE2's wireless terminal host (the link to the network, the power it draws) with
 * the pattern encoding logic and what the terminal remembers, both saved into the item itself, so they stay with the terminal
 * wherever it is carried.
 */
public class QuantumTerminalMenuHost extends WTMenuHost implements ITwinStarTermHost, IPatternTerminalLogicHost {
    private static final String KEY = "twin_star_terminal";

    private final PatternEncodingLogic logic = new PatternEncodingLogic(this);
    private final TwinStarTermState state = new TwinStarTermState(this::markForSave, this::isClientSide);
    private boolean loading;
    private final long openedAt;

    public QuantumTerminalMenuHost(Player player, Integer slot, ItemStack stack, BiConsumer<Player, ISubMenu> returnToMainMenu) {
        super(player, slot, stack, returnToMainMenu);
        this.openedAt = player.level().getGameTime();
        readFromNbt();      // the singularity and the view cells: ae2wtlib leaves it to each terminal
        CompoundTag tag = getItemStack().getTag();
        if (tag != null && tag.contains(KEY)) {
            CompoundTag saved = tag.getCompound(KEY);
            loading = true;
            try {
                logic.readFromNBT(saved);
                state.read(saved);
            } finally {
                loading = false;
            }
        }
    }

    /**
     * What taking items out of the network costs is paid from the terminal's battery; a creative player may open the terminal with
     * an empty battery, so for one it costs nothing, or the list would show the items and not give any.
     */
    @Override
    public double extractAEPower(double amount, appeng.api.config.Actionable mode, appeng.api.config.PowerMultiplier multiplier) {
        if (getPlayer().isCreative())
            return amount;
        return super.extractAEPower(amount, mode, multiplier);
    }

    /** The quantum entangled singularity the quantum bridge card works with. */
    @Override
    public void addSlots(BiConsumer<Slot, SlotSemantic> to) {
        to.accept(new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.QE_SINGULARITY, getSubInventory(INV_SINGULARITY), 0),
                AE2wtlibSlotSemantics.SINGULARITY);
    }

    @Override
    public PatternEncodingLogic getLogic() {
        return logic;
    }

    @Override
    public TwinStarTermState state() {
        return state;
    }

    @Override
    public Level getLevel() {
        return getPlayer().level();
    }

    @Override
    public void markForSave() {
        if (loading || isClientSide()) {
            return;     // the server's copy is the one that is kept
        }
        CompoundTag tag = new CompoundTag();
        logic.writeToNBT(tag);
        state.write(tag);
        getItemStack().getOrCreateTag().put(KEY, tag);
    }
}
