package com.lumina.bridge.legacy;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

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
    public void tell(Text text) {
        //? if >=1.8 {
        player.sendMessage(component(text));
        //?} else {
        /*player.addChatComponentMessage(component(text));
        *///?}
    }

    @Override
    public void hint(Text text) {
        //? if >=1.8 {
        player.sendStatusMessage(component(text), true);
        //?} else {
        /*tell(text);      // there is nothing over the hotbar for that yet
        *///?}
    }

    @Override
    public @Nullable Key holding() {
        return Stacks.key(player.inventory.getItemStack());
    }

    @Override
    public boolean isSneaking() {
        return player.isSneaking();
    }

    //? if >=1.8 {
    static ITextComponent component(Text text) {
        return new TextComponentTranslation(key(text), with(text));
    }
    //?} else {
    /*static IChatComponent component(Text text) {
        return new ChatComponentTranslation(key(text), with(text));
    }
    *///?}

    @Override
    public void open(ScreenSpec screen, Site machine) {
        LegacyScreens.open(player, screen, (MachineTile) machine);
    }

    @Override
    public void open(PageSpec page, Site machine) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeScreen();
        MachineTile at = (MachineTile) machine;
        PageLine.open(this, page, machine, () -> !player.isDead && !at.isInvalid() && at.level() == player.getEntityWorld()
                && player.getDistanceSq(at.pos().x() + 0.5, at.pos().y() + 0.5, at.pos().z() + 0.5) <= 64, LegacyScreens.toPlayer(player));
    }

    /** Blocks' names have other keys in these versions; the name files are made the same way, in content.gradle.kts. */
    private static String key(Text text) {
        return text.key().startsWith("block.") ? "tile." + text.key().substring("block.".length()) + ".name" : text.key();
    }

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
