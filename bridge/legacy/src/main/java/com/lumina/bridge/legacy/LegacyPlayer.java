package com.lumina.bridge.legacy;

import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.effect.Mark;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;
import com.lumina.bridge.screen.ScreenSpec;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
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
    public boolean isCreative() {
        return player.capabilities.isCreativeMode;
    }

    private net.minecraft.world.WorldServer level() {
        //? if >=1.8 {
        return (net.minecraft.world.WorldServer) player.world;
        //?} else {
        /*return (net.minecraft.world.WorldServer) player.worldObj;
        *///?}
    }

    @Override
    public boolean isHere(com.lumina.bridge.port.World world) {
        //? if >=1.8 {
        return !player.hasDisconnected() && !player.isDead && Worlds.of(level()).equals(world);
        //?} else {
        /*return player.playerNetServerHandler.netManager.isChannelOpen() && !player.isDead && Worlds.of(level()).equals(world);
        *///?}
    }

    @Override
    public com.lumina.bridge.Face looks() {
        com.lumina.bridge.Face[] ways = {com.lumina.bridge.Face.SOUTH, com.lumina.bridge.Face.WEST, com.lumina.bridge.Face.NORTH, com.lumina.bridge.Face.EAST};
        return ways[(int) Math.floor(player.rotationYaw / 90 + 0.5) & 3];
    }

    @Override
    public boolean build(com.lumina.bridge.Pos pos, com.lumina.bridge.content.Structures.Block block) {
        //? if >=1.8 {
        net.minecraft.util.math.BlockPos at = new net.minecraft.util.math.BlockPos(pos.x(), pos.y(), pos.z());
        if (!level().isBlockModifiable(player, at))
            return false;
        net.minecraftforge.common.util.BlockSnapshot before = net.minecraftforge.common.util.BlockSnapshot.getBlockSnapshot(level(), at);
        if (!LegacyStructures.INSTANCE.place(Worlds.of(level()), pos, block))
            return false;
        if (!net.minecraftforge.event.ForgeEventFactory.onPlayerBlockPlace(player, before, net.minecraft.util.EnumFacing.UP, net.minecraft.util.EnumHand.MAIN_HAND).isCanceled())
            return true;
        //?} else {
        /*if (!level().canMineBlock(player, pos.x(), pos.y(), pos.z()))
            return false;
        net.minecraftforge.common.util.BlockSnapshot before = net.minecraftforge.common.util.BlockSnapshot.getBlockSnapshot(level(), pos.x(), pos.y(), pos.z());
        if (!LegacyStructures.INSTANCE.place(Worlds.of(level()), pos, block))
            return false;
        if (!net.minecraftforge.event.ForgeEventFactory.onPlayerBlockPlace(player, before, net.minecraftforge.common.util.ForgeDirection.UP).isCanceled())
            return true;
        *///?}
        before.restore(true, true);
        return false;
    }

    @Override
    public boolean mayTake(com.lumina.bridge.Pos pos) {
        // the game's own way of asking tells the player's computer more than is meant here
        //? if >=1.8 {
        net.minecraft.util.math.BlockPos at = new net.minecraft.util.math.BlockPos(pos.x(), pos.y(), pos.z());
        return level().isBlockModifiable(player, at)
                && !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.world.BlockEvent.BreakEvent(level(), at, level().getBlockState(at), player));
        //?} else {
        /*return level().canMineBlock(player, pos.x(), pos.y(), pos.z()) && !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.world.BlockEvent.BreakEvent(
                pos.x(), pos.y(), pos.z(), level(), level().getBlock(pos.x(), pos.y(), pos.z()), level().getBlockMetadata(pos.x(), pos.y(), pos.z()), player));
        *///?}
    }

    @Override
    public void show(com.lumina.bridge.Pos at, com.lumina.bridge.data.Data what) {
        LegacyScreens.send(player, new LegacyLooks.Told(at, new com.lumina.bridge.data.Data().put(LegacyLooks.SCENE, what)));
    }

    @Override
    public String world() {
        //? if >=1.8 {
        return Worlds.of((net.minecraft.world.WorldServer) player.world).name();
        //?} else {
        /*return Worlds.of((net.minecraft.world.WorldServer) player.worldObj).name();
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
    public @Nullable Key inHand() {
        //? if >=1.8 {
        return Stacks.key(player.getHeldItemMainhand());
        //?} else {
        /*return Stacks.key(player.getHeldItem());
        *///?}
    }

    @Override
    public @Nullable Key holding() {
        return Stacks.key(player.inventory.getItemStack());
    }

    @Override
    public int holdingCount() {
        return Stacks.count(player.inventory.getItemStack());
    }

    @Override
    public void hold(Key key, int count) {
        player.inventory.setItemStack(Stacks.of(key, count));
        player.updateHeldItem();
    }

    @Override
    public void letGo(int count) {
        int left = holdingCount() - count;
        player.inventory.setItemStack(left <= 0 ? Stacks.EMPTY : Stacks.withCount(player.inventory.getItemStack().copy(), left));
        player.updateHeldItem();
    }

    @Override
    public int store(Key key, int count) {
        ItemStack stack = Stacks.of(key, count);
        player.inventory.addItemStackToInventory(stack);
        return count - Stacks.count(stack);
    }

    @Override
    public int fetch(Key key, int count) {
        int got = 0;
        for (int i = 0; i < 36 && got < count; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (Stacks.isEmpty(stack) || !Keys.of(stack).equals(key))
                continue;
            int n = Math.min(count - got, Stacks.count(stack));
            player.inventory.decrStackSize(i, n);
            got += n;
        }
        return got;
    }

    @Override
    public NetworkPattern.@Nullable Stack holdingInside() {
        ItemStack held = player.inventory.getItemStack();
        if (Stacks.isEmpty(held))
            return null;
        //? if >=1.8 {
        FluidStack in = net.minecraftforge.fluids.FluidUtil.getFluidContained(held);
        //?} else {
        /*FluidStack in = held.getItem() instanceof net.minecraftforge.fluids.IFluidContainerItem of ? of.getFluid(held)
                : net.minecraftforge.fluids.FluidContainerRegistry.getFluidForFilledItem(held);
        *///?}
        return in == null || in.amount <= 0 ? null : new NetworkPattern.Stack(Keys.of(in), in.amount);
    }

    @Override
    public void mark(String name, List<Mark> marks, int ticks) {
        LegacyScreens.mark(player, name, marks, ticks);
    }

    @Override
    public void beside(com.lumina.bridge.data.Data data) {
        LegacyScreens.beside(player, data);
    }

    @Override
    public com.lumina.bridge.Pos at() {
        return com.lumina.bridge.Pos.of((int) Math.floor(player.posX), (int) Math.floor(player.posY), (int) Math.floor(player.posZ));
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
        ((Standing) machine).open(player, screen);
    }

    @Override
    public void open(PageSpec page, Site machine) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeScreen();
        Standing at = (Standing) machine;
        PageLine.open(this, page, machine, () -> at.isNear(player), LegacyScreens.toPlayer(player));
    }

    @Override
    public void open(PageSpec page, com.lumina.bridge.screen.Desk desk) {
        if (player instanceof GuiFakePlayer)
            return;
        player.closeScreen();
        PageLine.open(this, page, desk, () -> !player.isDead, LegacyScreens.toPlayer(player));
    }

    /** Blocks' names have other keys in these versions; the name files are made the same way, in content.gradle.kts. */
    private static String key(Text text) {
        String key = text.key(), item = "item." + com.lumina.bridge.ModId.ID + ".";
        // names of blocks and items are written otherwise here; a longer key is a hint about one
        return key.startsWith("block.") ? "tile." + key.substring("block.".length()) + ".name" : key.startsWith(item) && key.indexOf('.', item.length()) < 0 ? key + ".name" : key;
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
