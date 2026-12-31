package com.lumina.bridge.modern;

import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.ArmorSpec;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
//? if >=26.1 {
/*import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
*///?} else {
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
//?}

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** A piece of armour of ours. It does not wear out; what it does for its wearer is in {@link Wearers}. */
//? if >=26.1 {
/*public final class WornItem extends Item {
*///?} else {
public final class WornItem extends ArmorItem {
//?}
    private static final int ENCHANTS = 100;
    static final List<WornItem> ALL = new ArrayList<>();
    private static final String LINK = "link";
    public final ArmorSpec spec;

    //? if >=26.1 {
    /*private static final ArmorType[] TYPES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};

    WornItem(ArmorSpec spec, Properties properties) {
        super(properties.stacksTo(1).fireResistant().enchantable(ENCHANTS).attributes(material(spec).createAttributes(TYPES[spec.piece().ordinal()]))
                .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, Equippable.builder(slot(spec)).setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE)
                        .setAsset(material(spec).assetId()).build()));
        this.spec = spec;
        ALL.add(this);
    }

    private static ArmorMaterial material(ArmorSpec spec) {
        return new ArmorMaterial(1, Map.of(TYPES[spec.piece().ordinal()], spec.defence()), ENCHANTS, SoundEvents.ARMOR_EQUIP_NETHERITE, spec.toughness(), spec.steady(),
                net.minecraft.tags.ItemTags.REPAIRS_NETHERITE_ARMOR, net.minecraft.resources.ResourceKey.create(EquipmentAssets.ROOT_ID, ModernScreens.id(spec.model())));
    }
    *///?} else {
    private static final Type[] TYPES = {Type.HELMET, Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS};

    WornItem(ArmorSpec spec, Properties properties) {
        super(material(spec), TYPES[spec.piece().ordinal()], properties.stacksTo(1).fireResistant());
        this.spec = spec;
        ALL.add(this);
    }

    //? if >=1.21 {
    private static net.minecraft.core.Holder<ArmorMaterial> material(ArmorSpec spec) {
        Map<Type, Integer> defence = new EnumMap<>(Type.class);
        defence.put(TYPES[spec.piece().ordinal()], spec.defence());
        return net.minecraft.core.Holder.direct(new ArmorMaterial(defence, ENCHANTS, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
                List.of(new ArmorMaterial.Layer(ModernScreens.id(spec.model()))), spec.toughness(), spec.steady()));
    }

    @Override
    public net.minecraft.resources.ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return picture();
    }
    //?} else {
    /*private static ArmorMaterial material(ArmorSpec spec) {
        return new ArmorMaterial() {
            @Override
            public int getDurabilityForType(Type type) {
                return 0;
            }

            @Override
            public int getDefenseForType(Type type) {
                return spec.defence();
            }

            @Override
            public int getEnchantmentValue() {
                return ENCHANTS;
            }

            @Override
            public net.minecraft.sounds.SoundEvent getEquipSound() {
                return SoundEvents.ARMOR_EQUIP_NETHERITE;
            }

            @Override
            public Ingredient getRepairIngredient() {
                return Ingredient.EMPTY;
            }

            @Override
            public String getName() {
                return ModId.ID + ":" + spec.model();
            }

            @Override
            public float getToughness() {
                return spec.toughness();
            }

            @Override
            public float getKnockbackResistance() {
                return spec.steady();
            }
        };
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return picture().toString();
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> to) {
        to.accept(com.lumina.bridge.modern.client.WornLook.of(this));
    }
    *///?}

    //?}

    /** What it looks like on the body, beside it what glows. */
    //? if >=26.1 {
    /*public net.minecraft.resources.Identifier picture() {
    *///?} else {
    public net.minecraft.resources.ResourceLocation picture() {
    //?}
        return ModernScreens.id("textures/worn/" + spec.model() + ".png");
    }

    public static List<WornItem> all() {
        return ALL;
    }

    static EquipmentSlot slot(ArmorSpec spec) {
        return Wearers.SLOTS[spec.piece().ordinal()];
    }

    static @Nullable WornItem on(LivingEntity who, EquipmentSlot slot) {
        return who.getItemBySlot(slot).getItem() instanceof WornItem worn && slot(worn.spec) == slot ? worn : null;
    }

    // ── its network, as with AE2's wireless terminals: laid into an access point ──

    static void start() {
        IGridLinkableHandler links = new IGridLinkableHandler() {
            @Override
            public boolean canLink(ItemStack stack) {
                return stack.getItem() instanceof WornItem || stack.getItem() instanceof ToolItem tool && ToolItem.LINKED.contains(tool);
            }

            @Override
            public void link(ItemStack stack, GlobalPos to) {
                //? if >=26.1 {
                /*String world = to.dimension().identifier().toString();
                *///?} else {
                String world = to.dimension().location().toString();
                //?}
                Data data = ToolItem.read(stack);
                ToolItem.write(stack, data.put(LINK, new Data().putString("world", world).putLong("pos", com.lumina.bridge.Positions.of(to.pos()).packed())));
            }

            @Override
            public void unlink(ItemStack stack) {
                Data data = ToolItem.read(stack);
                ToolItem.write(stack, data.put(LINK, new Data()));
            }
        };
        ALL.forEach(item -> GridLinkables.register(item, links));
        ToolItem.LINKED.forEach(item -> GridLinkables.register(item, links));
    }

    static @Nullable Data link(ItemStack stack) {
        Data data = ToolItem.read(stack);
        return data.getData(LINK).size() == 0 ? null : data.getData(LINK);
    }

    /** That of the network it is linked to; null when that cannot be reached. */
    static com.lumina.bridge.network.@Nullable NetworkService service(ItemStack stack) {
        Data link = link(stack);
        com.lumina.bridge.port.World at = link == null ? null : Worlds.named(link.getString("world"));
        net.minecraft.core.BlockPos pos = link == null ? null : com.lumina.bridge.Positions.toMc(new com.lumina.bridge.Pos(link.getLong("pos")));
        return at instanceof ModernWorld world && world.level().isLoaded(pos) && world.level().getBlockEntity(pos) instanceof appeng.api.implementations.blockentities.IWirelessAccessPoint point && point.isActive()
                && point.getGrid() != null ? point.getGrid().getService(Ae2Engine.class).engine() : null;
    }

    // ── what the player reads ──

    private List<Component> lines(ItemStack stack) {
        List<Component> out = new ArrayList<>();
        for (Text line : spec.wear().hint(ToolItem.read(stack)))
            out.add(ModernPlayer.component(line).copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        out.add((link(stack) == null ? appeng.core.localization.GuiText.Unlinked : appeng.core.localization.GuiText.Linked).text());
        return out;
    }

    //? if >=26.1 {
    /*@Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        lines(stack).forEach(lines);
    }
    *///?} elif >=1.21 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.addAll(lines(stack));
    }
    //?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.addAll(lines(stack));
    }
    *///?}
}
