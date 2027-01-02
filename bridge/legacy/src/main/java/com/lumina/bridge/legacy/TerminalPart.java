package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;

import appeng.parts.reporting.PartPatternTerminal;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
//? if >=1.8 {
import javax.annotation.Nonnull;

import appeng.api.parts.IPartModel;
import appeng.parts.PartModel;

import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
//?} else {
/*import appeng.api.parts.IPartRenderHelper;
import appeng.client.texture.CableBusTextures;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.ForgeDirection;
*///?}

/** A {@link TerminalSpec} on a cable. It writes for machines only, whatever AE2 would have it do. */
public final class TerminalPart extends PartPatternTerminal implements TerminalHost {
    private static final String KEPT = ModId.ID;
    private final TerminalSpec spec;
    private Data kept = new Data();

    TerminalPart(ItemStack item, TerminalSpec spec) {
        super(item);
        this.spec = spec;
        super.setCraftingRecipe(false);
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
        getHost().markForSave();
    }

    @Override
    public boolean isCraftingRecipe() {
        return false;
    }

    @Override
    public void setCraftingRecipe(boolean crafting) {
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        kept = Nbt.fromNbt(tag.getCompoundTag(KEPT));
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (kept.size() > 0)
            tag.setTag(KEPT, Nbt.toNbt(kept));
    }

    @Override
    public boolean isNear(EntityPlayer player) {
        TileEntity tile = getHost() == null ? null : getHost().getTile();
        if (tile == null || tile.isInvalid() || getHost().getPart(getSide()) != this || player.isDead)
            return false;
        //? if >=1.8 {
        return tile.getWorld() == player.world && player.getDistanceSqToCenter(tile.getPos()) <= 64;
        //?} else {
        /*return tile.getWorldObj() == player.worldObj && player.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 0.5, tile.zCoord + 0.5) <= 64;
        *///?}
    }

    @Override
    public void show(EntityPlayerMP player) {
        TileEntity tile = getHost().getTile();
        //? if >=1.8 {
        player.openGui(LegacyEntry.self, LegacyScreens.ON_CABLE + getSide().ordinal(), tile.getWorld(), tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ());
        //?} else {
        /*player.openGui(LegacyEntry.self, LegacyScreens.ON_CABLE + getSide().ordinal(), tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord);
        *///?}
    }

    /** AE2 looks at the player's rights first, and opens its own when they lack them. */
    //? if >=1.8 {
    @Override
    public boolean onPartActivate(EntityPlayer player, EnumHand hand, Vec3d at) {
        if (player instanceof EntityPlayerMP who && !player.isSneaking() && getGui(player) == getGuiBridge()) {
            show(who);
            return true;
        }
        return super.onPartActivate(player, hand, at);
    }

    private static ResourceLocation picture(TerminalSpec spec, String state) {
        return new ResourceLocation(ModId.ID, "part/" + spec.id() + "_" + state);
    }

    static void models(TerminalSpec spec) {
        appeng.api.AEApi.instance().registries().partModels().registerModels(picture(spec, "off"), picture(spec, "on"));
    }

    /** AE2's frame and lights round our own picture. */
    @Nonnull
    @Override
    public IPartModel getStaticModels() {
        ResourceLocation off = picture(spec, "off"), on = picture(spec, "on");
        return selectModel(new PartModel(MODEL_BASE, off, MODEL_STATUS_OFF), new PartModel(MODEL_BASE, on, MODEL_STATUS_ON), new PartModel(MODEL_BASE, on, MODEL_STATUS_HAS_CHANNEL));
    }
    //?} else {
    /*@Override
    public boolean onPartActivate(EntityPlayer player, Vec3 at) {
        if (player instanceof EntityPlayerMP who && !player.isSneaking() && getGui(player) == getPatternGui()) {
            show(who);
            return true;
        }
        return super.onPartActivate(player, at);
    }

    // AE2 draws its own parts itself, with pictures from a fixed list; this is how, with ours: bright, medium, dark
    static final IIcon[] SHADES = new IIcon[3];

    @Override
    @SideOnly(Side.CLIENT)
    public void renderInventory(IPartRenderHelper to, RenderBlocks renderer) {
        frame(to);
        to.renderInventoryBox(renderer);
        int[] colours = {getColor().whiteVariant, getColor().mediumVariant, getColor().blackVariant};
        for (int i = 0; i < 3; i++) {
            to.setInvColor(colours[i]);
            to.renderInventoryFace(SHADES[i], ForgeDirection.SOUTH, renderer);
        }
        to.setBounds(4, 4, 13, 12, 12, 14);
        to.renderInventoryBox(renderer);
    }

    @SideOnly(Side.CLIENT)
    private static void frame(IPartRenderHelper to) {
        IIcon side = CableBusTextures.PartMonitorSides.getIcon(), back = CableBusTextures.PartMonitorBack.getIcon();
        // the front is only a rim, as on AE2's: without it one looks inside
        IIcon rim = appeng.api.AEApi.instance().definitions().parts().patternTerminal().maybeStack(1).get().getIconIndex();
        to.setBounds(2, 2, 14, 14, 14, 16);
        to.setTexture(side, side, back, rim, side, side);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderStatic(int x, int y, int z, IPartRenderHelper to, RenderBlocks renderer) {
        setRenderCache(to.useSimplifiedRendering(x, y, z, this, getRenderCache()));
        frame(to);
        to.renderBlock(x, y, z, renderer);
        Tessellator tess = Tessellator.instance;
        if (getLightLevel() > 0)
            tess.setBrightness(13 << 20 | 13 << 4);
        renderer.uvRotateBottom = renderer.uvRotateEast = renderer.uvRotateNorth = renderer.uvRotateSouth = renderer.uvRotateTop = renderer.uvRotateWest = getSpin();
        int[] colours = {getColor().whiteVariant, getColor().mediumVariant, getColor().blackVariant};
        for (int i = 0; i < 3; i++) {
            tess.setColorOpaque_I(colours[i]);
            to.renderFace(x, y, z, SHADES[i], ForgeDirection.SOUTH, renderer);
        }
        renderer.uvRotateBottom = renderer.uvRotateEast = renderer.uvRotateNorth = renderer.uvRotateSouth = renderer.uvRotateTop = renderer.uvRotateWest = 0;
        IIcon status = CableBusTextures.PartMonitorSidesStatus.getIcon();
        to.setTexture(status, status, CableBusTextures.PartMonitorBack.getIcon(), SHADES[0], status, status);
        to.setBounds(4, 4, 13, 12, 12, 14);
        to.renderBlock(x, y, z, renderer);
        boolean channel = (getClientFlags() & (POWERED_FLAG | CHANNEL_FLAG)) == (POWERED_FLAG | CHANNEL_FLAG), power = (getClientFlags() & POWERED_FLAG) != 0;
        tess.setBrightness(channel ? 14 << 20 | 14 << 4 : power ? 9 << 20 | 9 << 4 : 0);
        tess.setColorOpaque_I(channel ? getColor().blackVariant : power ? getColor().whiteVariant : 0);
        for (ForgeDirection side : new ForgeDirection[]{ForgeDirection.EAST, ForgeDirection.WEST, ForgeDirection.UP, ForgeDirection.DOWN})
            to.renderFace(x, y, z, CableBusTextures.PartMonitorSidesStatusLights.getIcon(), side, renderer);
    }
    *///?}
}
