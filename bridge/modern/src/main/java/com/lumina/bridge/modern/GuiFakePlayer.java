package com.lumina.bridge.modern;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
//? if >=1.21 {
import net.neoforged.neoforge.common.util.FakePlayer;
//?} else {
/*import net.minecraftforge.common.util.FakePlayer;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * The fake player that works GUI machines. The loader's own fake player is given no GUIs ({@code openMenu} does nothing), so a block
 * that opens its GUI on a click (Immersive Engineering's multiblocks) opened nothing; this one makes the menu the block asks it to
 * open and keeps it as its open container, which is all the machine's slots are read and filled through.
 */
final class GuiFakePlayer extends FakePlayer {
    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("5c7a1e0e-7d1b-4c8e-9f7a-74776e737461"), "[Twinstar]");

    GuiFakePlayer(ServerLevel level) {
        super(level, PROFILE);
    }

    @Override
    public OptionalInt openMenu(@Nullable MenuProvider provider) {
        if (provider == null)
            return OptionalInt.empty();
        if (containerMenu != inventoryMenu)
            doCloseContainer();
        AbstractContainerMenu menu = provider.createMenu(1, getInventory(), this);
        if (menu == null)
            return OptionalInt.empty();
        containerMenu = menu;
        return OptionalInt.of(1);
    }
}
