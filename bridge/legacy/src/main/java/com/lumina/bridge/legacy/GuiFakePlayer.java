package com.lumina.bridge.legacy;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.authlib.GameProfile;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
//? if >=1.8 {
import net.minecraft.inventory.ContainerChest;
import net.minecraft.world.IInteractionObject;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
//?} else {
/*import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.network.NetworkRegistry;
import net.minecraft.inventory.ContainerBrewingStand;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ContainerDispenser;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.ContainerHopper;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
*///?}

/**
 * The fake player that works GUI machines. Forge's own is given no GUIs; this one makes the container a block asks it to open and keeps
 * it as its open one, telling no client, which is all the machine's slots are read and filled through.
 */
final class GuiFakePlayer extends FakePlayer {
    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("5c7a1e0e-7d1b-4c8e-9f7a-74776e737461"), "[Twinstar]");

    GuiFakePlayer(WorldServer world) {
        super(world, PROFILE);
    }

    private void show(@Nullable Container container) {
        if (container == null)
            return;
        close();
        openContainer = container;
        openContainer.windowId = 1;
    }

    boolean hasOpen() {
        return openContainer != inventoryContainer;
    }

    void close() {
        if (hasOpen()) {
            Container open = openContainer;
            openContainer = inventoryContainer;
            open.onContainerClosed(this);
        }
    }

    /** A mod's GUI: its handler makes the container, as for a player. */
    @Override
    public void openGui(Object mod, int id, World world, int x, int y, int z) {
        ModContainer owner = FMLCommonHandler.instance().findContainerFor(mod);
        if (owner != null)
            show(NetworkRegistry.INSTANCE.getRemoteGuiContainer(owner, this, id, world, x, y, z));
    }

    //? if >=1.8 {
    @Override
    public void displayGui(IInteractionObject gui) {
        show(gui.createContainer(inventory, this));
    }

    @Override
    public void displayGUIChest(IInventory chest) {
        show(chest instanceof IInteractionObject gui ? gui.createContainer(inventory, this) : new ContainerChest(inventory, chest, this));
    }

    // what a GUI throws back on closing (a crafting grid) stays with the player
    @Override
    public @Nullable EntityItem dropItem(ItemStack stack, boolean traceItem) {
        inventory.addItemStackToInventory(stack);
        return null;
    }

    @Override
    public @Nullable EntityItem dropItem(ItemStack stack, boolean dropAround, boolean traceItem) {
        inventory.addItemStackToInventory(stack);
        return null;
    }
    //?} else {
    /*@Override
    public void displayGUIWorkbench(int x, int y, int z) {
        show(new ContainerWorkbench(inventory, worldObj, x, y, z));
    }

    @Override
    public void displayGUIChest(IInventory chest) {
        show(new ContainerChest(inventory, chest));
    }

    @Override
    public void func_146093_a(TileEntityHopper hopper) {
        show(new ContainerHopper(inventory, hopper));
    }

    @Override
    public void func_146101_a(TileEntityFurnace furnace) {
        show(new ContainerFurnace(inventory, furnace));
    }

    @Override
    public void func_146102_a(TileEntityDispenser dispenser) {
        show(new ContainerDispenser(inventory, dispenser));
    }

    @Override
    public void func_146098_a(TileEntityBrewingStand stand) {
        show(new ContainerBrewingStand(inventory, stand));
    }

    // what a GUI throws back on closing (a crafting grid) stays with the player
    @Override
    public EntityItem dropPlayerItemWithRandomChoice(ItemStack stack, boolean traceItem) {
        inventory.addItemStackToInventory(stack);
        return null;
    }

    @Override
    public EntityItem func_146097_a(ItemStack stack, boolean dropAround, boolean traceItem) {
        if (stack != null)
            inventory.addItemStackToInventory(stack);
        return null;
    }
    *///?}
}
