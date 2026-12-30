package com.lumina.bridge.legacy;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.content.Tool;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
//? if >=1.8 {
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
*///?}

/** An item with a {@link Tool}. */
final class ToolItem extends Item {
    /** 1.7.10 says "on nothing" too after each click on a block. */
    private static final int SAME_CLICK_TICKS = 2;
    private final Map<EntityPlayer, Long> usedOn = new WeakHashMap<>();
    private final Tool tool;

    ToolItem(Tool tool) {
        this.tool = tool;
    }

    private record Stack(ItemStack stack) implements Tool.Held {
        @Override
        public Data data() {
            return stack.getTagCompound() == null ? new Data() : Nbt.fromNbt(stack.getTagCompound());
        }

        @Override
        public void remember(Data data) {
            stack.setTagCompound(data.size() == 0 ? null : Nbt.toNbt(data));
        }
    }

    private boolean used(ItemStack stack, EntityPlayer player, World world, Pos pos, int side) {
        if (!(player instanceof EntityPlayerMP who) || !(world instanceof WorldServer server)
                || !tool.usedOn(new LegacyPlayer(who), new Stack(stack), Worlds.of(server), pos, Face.values()[side]))
            return false;
        usedOn.put(player, world.getTotalWorldTime());
        return true;
    }

    private void inAir(ItemStack stack, EntityPlayer player) {
        Long on = usedOn.remove(player);
        if (player instanceof EntityPlayerMP who && (on == null || player.getEntityWorld().getTotalWorldTime() - on > SAME_CLICK_TICKS))
            tool.usedInAir(new LegacyPlayer(who), new Stack(stack));
    }

    //? if >=1.8 {
    /** The player's computer always says yes: the server is asked before the block is, and decides. */
    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float x, float y, float z, EnumHand hand) {
        return world.isRemote || used(player.getHeldItem(hand), player, world, Pos.of(pos.getX(), pos.getY(), pos.getZ()), side.ordinal())
                ? EnumActionResult.SUCCESS : EnumActionResult.PASS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        inAir(player.getHeldItem(hand), player);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
        for (Text line : tool.hint(new Stack(stack).data()))
            lines.add(LegacyPlayer.component(line).getFormattedText());
    }
    //?} else {
    /*// a player's computer that says yes here does not tell the server
    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return !world.isRemote && used(stack, player, world, Pos.of(x, y, z), side);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        inAir(stack, player);
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean more) {
        for (Text line : tool.hint(new Stack(stack).data()))
            lines.add(LegacyPlayer.component(line).getFormattedText());
    }
    *///?}
}
