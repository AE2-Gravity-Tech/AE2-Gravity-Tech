package com.lumina.ae2_gvt.integration.emi;

import java.util.List;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** An AE2 key of an addon (AE2 Lightning Tech's lightning) as an EMI stack, drawn the way AE2 draws that key. */
final class KeyEmiStack extends EmiStack {
    private final AEKey key;

    AEKey key() {
        return key;
    }

    KeyEmiStack(AEKey key, long amount) {
        this.key = key;
        this.amount = amount;
    }

    @Override
    public EmiStack copy() {
        EmiStack copy = new KeyEmiStack(key, amount);
        copy.setRemainder(getRemainder());
        copy.setChance(getChance());
        return copy;
    }

    @Override
    public boolean isEmpty() {
        return amount <= 0;
    }

    @Override
    public CompoundTag getNbt() {
        return null;
    }

    @Override
    public Object getKey() {
        return key;
    }

    @Override
    public ResourceLocation getId() {
        return key.getId();
    }

    @Override
    public List<Component> getTooltipText() {
        return List.of(key.getDisplayName());
    }

    @Override
    public Component getName() {
        return key.getDisplayName();
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float delta, int flags) {
        if ((flags & RENDER_ICON) != 0)
            AEKeyRendering.drawInGui(Minecraft.getInstance(), g, x, y, key);
    }
}
