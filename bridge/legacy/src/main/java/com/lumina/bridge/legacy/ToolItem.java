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
class ToolItem extends Item {
    /** One that a security terminal links to a network. */
    static final class Linked extends ToolItem implements appeng.api.features.INetworkEncodable {
        Linked(Tool tool) {
            super(tool);
        }

        @Override
        public String getEncryptionKey(ItemStack stack) {
            return WornItem.link(stack);
        }

        @Override
        public void setEncryptionKey(ItemStack stack, String key, String name) {
            if (stack.getTagCompound() == null)
                stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            stack.getTagCompound().setString("encryptionKey", key);
        }
    }

    /** 1.7.10 says "on nothing" too after each click on a block. */
    private static final int SAME_CLICK_TICKS = 2;
    private final Map<EntityPlayer, Long> usedOn = new WeakHashMap<>();
    private final Tool tool;

    ToolItem(Tool tool) {
        this.tool = tool;
    }

    boolean isNeedle() {
        return tool.isNeedle();
    }

    /** The picture of one that points somewhere, for who holds it. */
    @SideOnly(Side.CLIENT)
    int picture(ItemStack stack, net.minecraft.entity.@org.jetbrains.annotations.Nullable Entity by) {
        //? if >=1.8 {
        net.minecraft.entity.Entity who = by != null ? by : net.minecraft.client.Minecraft.getMinecraft().player;
        //?} else {
        /*net.minecraft.entity.Entity who = by != null ? by : net.minecraft.client.Minecraft.getMinecraft().thePlayer;
        *///?}
        return who == null ? 0 : com.lumina.bridge.look.Needle.picture(tool.pointsAt(new Stack(stack, null).data(), LegacyLand.name(who.dimension)), who.posX, who.posZ, who.rotationYaw);
    }

    //? if <1.8 {
    /*private net.minecraft.util.IIcon[] ways;

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister register) {
        super.registerIcons(register);
        if (!isNeedle())
            return;
        ways = new net.minecraft.util.IIcon[com.lumina.bridge.look.Needle.WAYS];
        for (int i = 0; i < ways.length; i++)
            ways[i] = register.registerIcon(getIconString() + "_" + i);
    }

    // flat pictures: they show the way, but no ring
    private net.minecraft.util.IIcon icon(ItemStack stack, EntityPlayer by, net.minecraft.util.IIcon usual) {
        return ways == null ? usual : ways[picture(stack, by) / com.lumina.bridge.look.Needle.RINGS];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public net.minecraft.util.IIcon getIconIndex(ItemStack stack) {
        return icon(stack, null, super.getIconIndex(stack));
    }

    @Override
    public net.minecraft.util.IIcon getIcon(ItemStack stack, int pass, EntityPlayer player, ItemStack used, int left) {
        return icon(stack, player, super.getIcon(stack, pass, player, used, left));
    }

    @Override
    public net.minecraft.util.IIcon getIcon(ItemStack stack, int pass) {
        return icon(stack, null, super.getIcon(stack, pass));
    }
    *///?}

    private record Stack(ItemStack stack, EntityPlayer by) implements Tool.Held {
        @Override
        public Data data() {
            return stack.getTagCompound() == null ? new Data() : Nbt.fromNbt(stack.getTagCompound());
        }

        @Override
        public void remember(Data data) {
            stack.setTagCompound(data.size() == 0 ? null : Nbt.toNbt(data));
        }

        @Override
        public boolean isLinked() {
            return !WornItem.link(stack).isEmpty();
        }

        @Override
        public com.lumina.bridge.network.@org.jetbrains.annotations.Nullable NetworkService service() {
            appeng.api.networking.IGrid grid = WornItem.grid(stack);
            return grid == null ? null : ((Ae2Engine) grid.getCache(Ae2Engine.class)).engine();
        }

        @Override
        public void useUp() {
            if (by.capabilities.isCreativeMode)
                return;
            //? if >=1.8 {
            stack.shrink(1);
            //?} else {
            /*if (--stack.stackSize <= 0)
                by.inventory.setInventorySlotContents(by.inventory.currentItem, null);
            *///?}
        }
    }

    /** Who said that Ctrl is down, and when: the click comes right after. */
    private static final Map<EntityPlayer, Long> CTRL = new WeakHashMap<>();
    private static final int HELD_TICKS = 10;

    static void ctrl(EntityPlayerMP player) {
        CTRL.put(player, player.getEntityWorld().getTotalWorldTime());
    }

    private static boolean wasCtrl(EntityPlayer player) {
        Long at = CTRL.remove(player);
        return at != null && Math.abs(player.getEntityWorld().getTotalWorldTime() - at) <= SAME_CLICK_TICKS + 3;
    }

    @Override
    public void onUpdate(ItemStack stack, World world, net.minecraft.entity.Entity by, int slot, boolean inHand) {
        if (inHand && by instanceof EntityPlayerMP player && world instanceof WorldServer server && player.ticksExisted % HELD_TICKS == 0)
            tool.held(new LegacyPlayer(player), new Stack(stack, player), Worlds.of(server), Pos.of((int) Math.floor(player.posX), (int) Math.floor(player.posY), (int) Math.floor(player.posZ)));
    }

    private boolean used(ItemStack stack, EntityPlayer player, World world, Pos pos, int side, float x, float y, float z) {
        if (!(player instanceof EntityPlayerMP who) || !(world instanceof WorldServer server))
            return false;
        //? if >=1.8 {
        appeng.api.parts.IPartHost cable = world.getTileEntity(new BlockPos(pos.x(), pos.y(), pos.z())) instanceof appeng.api.parts.IPartHost host ? host : null;
        appeng.api.parts.SelectedPart hit = cable == null ? null : cable.selectPart(new net.minecraft.util.math.Vec3d(x, y, z));
        //?} else {
        /*appeng.api.parts.IPartHost cable = world.getTileEntity(pos.x(), pos.y(), pos.z()) instanceof appeng.api.parts.IPartHost host ? host : null;
        appeng.api.parts.SelectedPart hit = cable == null ? null : cable.selectPart(net.minecraft.util.Vec3.createVectorHelper(x, y, z));
        *///?}
        Face part = hit == null || hit.part == null || hit.side == null || hit.side.ordinal() >= Face.values().length ? null : Face.values()[hit.side.ordinal()];
        if (!tool.usedOn(new LegacyPlayer(who), new Stack(stack, who), Worlds.of(server), new Tool.Click(pos, Face.values()[side], cable != null, part, wasCtrl(player))))
            return false;
        usedOn.put(player, world.getTotalWorldTime());
        return true;
    }

    /** On the player's computer. */
    private static void sayCtrl() {
        if (MachineGui.isCtrlKeyDown())
            LegacyScreens.ctrl();
    }

    private void inAir(ItemStack stack, EntityPlayer player) {
        Long on = usedOn.remove(player);
        if (player instanceof EntityPlayerMP who && (on == null || player.getEntityWorld().getTotalWorldTime() - on > SAME_CLICK_TICKS))
            tool.usedInAir(new LegacyPlayer(who), new Stack(stack, who));
    }

    //? if >=1.8 {
    /** The player's computer always says yes: the server is asked before the block is, and decides. */
    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float x, float y, float z, EnumHand hand) {
        if (world.isRemote)
            sayCtrl();
        return world.isRemote || used(player.getHeldItem(hand), player, world, Pos.of(pos.getX(), pos.getY(), pos.getZ()), side.ordinal(), x, y, z)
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
        for (Text line : tool.hint(new Stack(stack, null).data()))
            lines.add(LegacyPlayer.component(line).getFormattedText());
    }
    //?} else {
    /*// a player's computer that says yes here does not tell the server
    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        if (world.isRemote)
            sayCtrl();
        return !world.isRemote && used(stack, player, world, Pos.of(x, y, z), side, hitX, hitY, hitZ);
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
        for (Text line : tool.hint(new Stack(stack, null).data()))
            lines.add(LegacyPlayer.component(line).getFormattedText());
    }
    *///?}
}
