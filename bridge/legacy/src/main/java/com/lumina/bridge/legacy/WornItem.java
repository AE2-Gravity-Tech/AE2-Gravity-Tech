package com.lumina.bridge.legacy;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.ArmorSpec;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;

import appeng.api.AEApi;
import appeng.api.features.INetworkEncodable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.core.localization.GuiText;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.EnumHelper;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
*///?}

import java.util.ArrayList;
import java.util.List;

/** A piece of armour of ours. It does not wear out; what it does for its wearer is in {@link Wearers}. A security terminal links it to a network. */
final class WornItem extends ItemArmor implements INetworkEncodable {
    private static final int ENCHANTS = 100;
    private static final String LINK = "encryptionKey";
    static final List<WornItem> ALL = new ArrayList<>();
    final ArmorSpec spec;

    WornItem(ArmorSpec spec) {
        //? if >=1.8 {
        super(material(spec), 0, new EntityEquipmentSlot[]{EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}[spec.piece().ordinal()]);
        //?} else {
        /*super(material(spec), 0, spec.piece().ordinal());
        *///?}
        this.spec = spec;
        setMaxDamage(0);
        ALL.add(this);
    }

    private static ArmorMaterial material(ArmorSpec spec) {
        int[] defence = new int[4];
        //? if >=1.8 {
        defence[3 - spec.piece().ordinal()] = spec.defence();
        return EnumHelper.addArmorMaterial(ModId.ID + "_" + spec.id(), ModId.ID + ":" + spec.model(), 1, defence, ENCHANTS, SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND, spec.toughness());
        //?} else {
        /*defence[spec.piece().ordinal()] = spec.defence();
        return EnumHelper.addArmorMaterial(ModId.ID + "_" + spec.id(), 1, defence, ENCHANTS);
        *///?}
    }

    /** What is worn at that place, from the head down. */
    static @Nullable ItemStack worn(EntityLivingBase who, int place) {
        //? if >=1.8 {
        return who.getItemStackFromSlot(new EntityEquipmentSlot[]{EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}[place]);
        //?} else {
        /*return who.getEquipmentInSlot(4 - place);
        *///?}
    }

    /** One of ours that belongs there; null for anything else. */
    static @Nullable WornItem on(EntityLivingBase who, int place) {
        ItemStack stack = worn(who, place);
        return !Stacks.isEmpty(stack) && stack.getItem() instanceof WornItem item && item.spec.piece().ordinal() == place ? item : null;
    }

    // ── on the body ──

    //? if >=1.8 {
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return ModId.ID + ":textures/worn/" + spec.model() + ".png";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModelBiped getArmorModel(EntityLivingBase who, ItemStack stack, EntityEquipmentSlot slot, ModelBiped usual) {
        return WornLook.of(this, usual);
    }
    //?} else {
    /*@Override
    public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type) {
        return ModId.ID + ":textures/worn/" + spec.model() + ".png";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModelBiped getArmorModel(EntityLivingBase who, ItemStack stack, int slot) {
        return WornLook.of(this, who);
    }
    *///?}

    // ── its network ──

    @Override
    public String getEncryptionKey(ItemStack stack) {
        return link(stack);
    }

    @Override
    public void setEncryptionKey(ItemStack stack, String key, String name) {
        if (stack.getTagCompound() == null)
            stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setString(LINK, key);
    }

    static String link(ItemStack stack) {
        return stack.getTagCompound() == null ? "" : stack.getTagCompound().getString(LINK);
    }

    static @Nullable IGrid grid(ItemStack stack) {
        String key = link(stack);
        if (key.isEmpty())
            return null;
        Object station = AEApi.instance().registries().locatable().getLocatableBy(Long.parseLong(key));
        return station instanceof IActionHost host && host.getActionableNode() != null && host.getActionableNode().isActive() ? host.getActionableNode().getGrid() : null;
    }

    // ── what the player reads ──

    private void describe(ItemStack stack, List<String> lines) {
        for (Text line : spec.wear().hint(stack.getTagCompound() == null ? new Data() : Nbt.fromNbt(stack.getTagCompound())))
            lines.add(LegacyPlayer.component(line).getFormattedText());
        lines.add((getEncryptionKey(stack).isEmpty() ? GuiText.Unlinked : GuiText.Linked).getLocal());
    }

    //? if >=1.8 {
    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
        describe(stack, lines);
    }
    //?} else {
    /*@Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean more) {
        describe(stack, lines);
    }
    *///?}
}
