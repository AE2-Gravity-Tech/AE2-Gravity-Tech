package com.lumina.bridge.legacy;

import java.util.UUID;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;

import net.minecraft.entity.player.EntityPlayerMP;
//? if >=1.8 {
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
//?} else {
/*import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
*///?}

record LegacyPlayer(EntityPlayerMP player) implements Player {
    @Override
    public UUID id() {
        return player.getUniqueID();
    }

    @Override
    public boolean isSneaking() {
        return player.isSneaking();
    }

    @Override
    public void tell(Text text) {
        //? if >=1.8 {
        player.sendMessage(component(text));
        //?} else {
        /*player.addChatComponentMessage(component(text));
        *///?}
    }

    //? if >=1.8 {
    private static ITextComponent component(Text text) {
        return new TextComponentTranslation(text.key(), with(text));
    }
    //?} else {
    /*private static IChatComponent component(Text text) {
        return new ChatComponentTranslation(text.key(), with(text));
    }
    *///?}

    private static Object[] with(Text text) {
        return text.with().stream().map(o -> o instanceof Text t ? component(t) : o instanceof Key k ? name(k) : String.valueOf(o)).toArray();
    }

    /** The thing's name in the player's own language, where its item says which. */
    private static Object name(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        if (item == null)
            return key.displayName();
        //? if >=1.8 {
        return new TextComponentTranslation(item.toStack(1).getTranslationKey() + ".name");
        //?} else {
        /*return new ChatComponentTranslation(item.toStack(1).getUnlocalizedName() + ".name");
        *///?}
    }
}
