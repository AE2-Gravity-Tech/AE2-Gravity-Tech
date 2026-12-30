package com.lumina.bridge.modern;

import appeng.api.parts.IPartItem;
import appeng.parts.encoding.PatternEncodingTerminalPart;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
//? if >=26.1 {
/*import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
*///?} else {
import appeng.api.parts.IPartModel;
import appeng.parts.PartModel;
import net.minecraft.resources.ResourceLocation;
//?}
//? if >=1.21 && <26.1
import net.minecraft.core.HolderLookup;

/** A {@link TerminalSpec} on a cable. */
public final class TerminalPart extends PatternEncodingTerminalPart implements TerminalHost {
    private static final String KEPT = ModId.ID;
    private final TerminalSpec spec;
    private Data kept = new Data();

    TerminalPart(IPartItem<?> item, TerminalSpec spec) {
        super(item);
        this.spec = spec;
    }

    @Override
    public TerminalSpec spec() {
        return spec;
    }

    @Override
    public Data kept() {
        return kept;
    }

    @Override
    public void keep(Data data) {
        kept = data;
        markForSave();
    }

    @Override
    public boolean isNear(Player player) {
        return getHost() != null && getHost().getPart(getSide()) == this && getLevel() == player.level()
                && getBlockEntity().getBlockPos().distToCenterSqr(player.position()) <= 64;
    }

    @Override
    public MenuType<?> getMenuType(Player player) {
        return Terminals.menu;
    }

    //? if >=26.1 {
    /*@Override
    public void readFromNBT(ValueInput in) {
        super.readFromNBT(in);
        kept = in.read(KEPT, CompoundTag.CODEC).map(Nbt::fromNbt).orElseGet(Data::new);
    }

    @Override
    public void writeToNBT(ValueOutput out) {
        super.writeToNBT(out);
        if (kept.size() > 0)
            out.store(KEPT, CompoundTag.CODEC, Nbt.toNbt(kept));
    }
    *///?} else {
    //? if >=1.21 {
    @Override
    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
    //?} else {
    /*@Override
    public void readFromNBT(CompoundTag tag) {
        super.readFromNBT(tag);
    *///?}
        kept = Nbt.fromNbt(tag.getCompound(KEPT));
    }

    //? if >=1.21 {
    @Override
    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
    //?} else {
    /*@Override
    public void writeToNBT(CompoundTag tag) {
        super.writeToNBT(tag);
    *///?}
        if (kept.size() > 0)
            tag.put(KEPT, Nbt.toNbt(kept));
    }

    /** AE2's frame and lights round our own picture. */
    @Override
    public IPartModel getStaticModels() {
        ResourceLocation off = picture(spec, "off"), on = picture(spec, "on");
        return selectModel(new PartModel(MODEL_BASE, off, MODEL_STATUS_OFF), new PartModel(MODEL_BASE, on, MODEL_STATUS_ON),
                new PartModel(MODEL_BASE, on, MODEL_STATUS_HAS_CHANNEL));
    }

    static ResourceLocation picture(TerminalSpec spec, String state) {
        return ModernScreens.id("part/" + spec.id() + "_" + state);
    }
    //?}
}
