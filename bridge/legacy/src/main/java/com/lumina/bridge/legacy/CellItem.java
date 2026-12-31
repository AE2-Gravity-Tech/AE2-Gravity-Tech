package com.lumina.bridge.legacy;

import com.lumina.bridge.content.Cell;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Contents;

import appeng.api.AEApi;
import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.config.Upgrades;
import appeng.api.storage.ICellHandler;
import appeng.api.storage.ICellWorkbenchItem;
import appeng.api.storage.ISaveProvider;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.core.localization.GuiText;
import appeng.items.contents.CellConfig;
import appeng.items.contents.CellUpgrades;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import appeng.api.implementations.tiles.IChestOrDrive;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.ICellInventory;
import appeng.api.storage.ICellInventoryHandler;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.IStorageChannel;
import appeng.me.storage.DriveWatcher;
import appeng.tile.storage.TileDrive;
import appeng.api.config.IncludeExclude;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
//?} else {
/*import appeng.api.implementations.tiles.IChestOrDrive;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.data.IAEStackType;
import appeng.me.storage.MEInventoryHandler;
import appeng.tile.inventory.IAEStackInventory;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEFluidStackType;
import appeng.util.item.AEItemStackType;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.inventory.IInventory;
*///?}

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** An item with a {@link Cell}. */
final class CellItem extends Item implements ICellWorkbenchItem {
    private static final int CARDS = 2;
    private static final String STORED = "stored", FUZZY = "FuzzyMode";
    static final List<CellItem> ALL = new ArrayList<>();
    /** AE2 asks for the items and for the fluids of one apart: both must see the same. By the stack itself. */
    private static final Map<ItemStack, Inside> OPEN = new WeakHashMap<>();
    final Cell cell;

    CellItem(Cell cell) {
        this.cell = cell;
        ALL.add(this);
    }

    /** Lets AE2 open the cells and put cards in them; once all items are there. */
    static void start() {
        AEApi.instance().registries().cell().addCellHandler(new Opens());
        for (CellItem each : ALL)
            if (each.cell.cards() != null)
                for (Upgrades card : new Upgrades[]{Upgrades.FUZZY, Upgrades.INVERTER,
                        //? if <1.8
                        /*Upgrades.DISTRIBUTION, Upgrades.VOID_OVERFLOW*/
                })
                    card.registerItem(new ItemStack(each), 1);
    }

    /** Null when it cannot be read now. */
    static @Nullable Inside open(ItemStack stack, @Nullable ISaveProvider host) {
        NBTTagCompound said = stack.getTagCompound() == null ? new NBTTagCompound() : (NBTTagCompound) stack.getTagCompound().copy();
        said.removeTag(STORED);
        Inside there = OPEN.get(stack);
        if (there != null && there.held.host == host && there.held.said.equals(said))
            return there;
        Held held = new Held((CellItem) stack.getItem(), stack, host, said);
        Cell.Open open = held.item.cell.open(held);
        if (open == null)
            return null;
        there = new Inside(held, open);
        held.said = stack.getTagCompound() == null ? new NBTTagCompound() : (NBTTagCompound) stack.getTagCompound().copy();
        held.said.removeTag(STORED);
        OPEN.put(stack, there);
        return there;
    }

    static final class Inside {
        final Held held;
        final Cell.Open open;

        private Inside(Held held, Cell.Open open) {
            this.held = held;
            this.open = open;
        }

        private int status() {
            //? if >=1.8 {
            switch (open.state()) {
                case EMPTY:
                    return 4;
                case SOME:
                    return 1;
                case NO_NEW:
                    return 2;
                default:
                    return 3;
            }
            //?} else {
            /*return open.state().ordinal() + 1;
            *///?}
        }
    }

    // ── what AE2 sees ──

    //? if >=1.8 {
    private static final class Opens implements ICellHandler {
        @Override
        public <T extends IAEStack<T>> @Nullable ICellInventoryHandler<T> getCellInventory(ItemStack stack, @Nullable ISaveProvider host, IStorageChannel<T> channel) {
            if (!isCell(stack) || channel != Ae2Stacks.items() && channel != Ae2Stacks.fluids())
                return null;
            // a drive or chest asks for one sort after the other and is content with the first it gets
            if (channel == Ae2Stacks.fluids() && host instanceof IChestOrDrive)
                return null;
            Inside inside = open(stack, host);
            if (inside != null && host instanceof TileDrive drive)
                fluids(drive, stack, inside);
            return inside == null ? null : new View<>(inside.open, channel);
        }

        /** What a drive offers of each sort is made anew while it asks. */
        private void fluids(TileDrive drive, ItemStack stack, Inside inside) {
            Map<IStorageChannel<?>, List<IMEInventoryHandler>> all = ReflectionHelper.getPrivateValue(TileDrive.class, drive, "inventoryHandlers");
            DriveWatcher<IAEFluidStack> own = new DriveWatcher<>(new View<>(inside.open, Ae2Stacks.fluids()), stack, this, drive);
            own.setPriority(drive.getPriority());
            all.get(Ae2Stacks.fluids()).add(own);
        }

        @Override
        public <T extends IAEStack<T>> int getStatusForCell(ItemStack stack, ICellInventoryHandler<T> handler) {
            Inside inside = isCell(stack) ? open(stack, of(stack)) : null;
            return inside == null ? 0 : inside.status();
        }

        @Override
        public <T extends IAEStack<T>> double cellIdleDrain(ItemStack stack, ICellInventoryHandler<T> handler) {
            return isCell(stack) ? ((CellItem) stack.getItem()).cell.drain() : 0;
        }
    //?} else {
    /*// the pictures and the screen of a chest are those of AE2's creative cell
    private static final class Opens extends appeng.core.features.registries.entries.CreativeCellHandler {
        @Override
        public @Nullable IMEInventoryHandler getCellInventory(ItemStack stack, @Nullable ISaveProvider host, IAEStackType<?> type) {
            if (!isCell(stack) || type != AEItemStackType.ITEM_STACK_TYPE && type != AEFluidStackType.FLUID_STACK_TYPE)
                return null;
            // a drive or chest asks for one sort after the other and is content with the first it gets
            if (type == AEFluidStackType.FLUID_STACK_TYPE && host instanceof IChestOrDrive)
                return null;
            Inside inside = open(stack, host);
            if (inside != null && host instanceof TileDrive drive)
                fluids(drive, inside);
            return inside == null ? null : new View(inside.open, type);
        }

        // what a drive offers of each sort is made anew while it asks
        private static void fluids(TileDrive drive, Inside inside) {
            Map<IAEStackType<?>, List<IMEInventoryHandler>> all = ReflectionHelper.getPrivateValue(TileDrive.class, drive, "cellsMap");
            MEInventoryHandler own = new MEInventoryHandler(new View(inside.open, AEFluidStackType.FLUID_STACK_TYPE), AEFluidStackType.FLUID_STACK_TYPE);
            own.setPriority(drive.getPriority());
            all.get(AEFluidStackType.FLUID_STACK_TYPE).add(own);
        }

        @Override
        public int getStatusForCell(ItemStack stack, IMEInventory handler) {
            Inside inside = isCell(stack) ? open(stack, of(stack)) : null;
            return inside == null ? 0 : inside.status();
        }

        @Override
        public double cellIdleDrain(ItemStack stack, IMEInventory handler) {
            return isCell(stack) ? ((CellItem) stack.getItem()).cell.drain() : 0;
        }
    *///?}

        /** Who holds it already. */
        private static @Nullable ISaveProvider of(ItemStack stack) {
            Inside there = OPEN.get(stack);
            return there == null ? null : there.held.host;
        }

        @Override
        public boolean isCell(@Nullable ItemStack stack) {
            return !Stacks.isEmpty(stack) && stack.getItem() instanceof CellItem;
        }
    }

    /** The items or the fluids of something, for AE2. */
    //? if >=1.8 {
    static final class View<T extends IAEStack<T>> implements ICellInventoryHandler<T> {
        private final Contents contents;
        private final IStorageChannel<T> channel;

        View(Contents contents, IStorageChannel<T> channel) {
            this.contents = contents;
            this.channel = channel;
        }

        @Override
        public IStorageChannel<T> getChannel() {
            return channel;
        }

        private boolean isItems() {
            return channel == Ae2Stacks.items();
        }

        @Override
        public @Nullable T injectItems(T stack, Actionable mode, IActionSource source) {
            return left(stack, mode);
        }

        @Override
        public @Nullable T extractItems(T stack, Actionable mode, IActionSource source) {
            return out(stack, mode);
        }

        @Override
        public IItemList<T> getAvailableItems(IItemList<T> list) {
            return all(list);
        }

        @Override
        public @Nullable ICellInventory<T> getCellInv() {
            return null;
        }

        @Override
        public boolean isPreformatted() {
            return false;
        }

        @Override
        public boolean isFuzzy() {
            return false;
        }

        @Override
        public IncludeExclude getIncludeExcludeMode() {
            return IncludeExclude.WHITELIST;
        }
    //?} else {
    /*static final class View<T extends IAEStack<T>> implements IMEInventoryHandler<T> {
        private final Contents contents;
        private final IAEStackType<?> type;

        View(Contents contents, IAEStackType<?> type) {
            this.contents = contents;
            this.type = type;
        }

        @Override
        public IAEStackType<?> getStackType() {
            return type;
        }

        @Override
        public appeng.api.storage.StorageChannel getChannel() {
            return isItems() ? appeng.api.storage.StorageChannel.ITEMS : appeng.api.storage.StorageChannel.FLUIDS;
        }

        private boolean isItems() {
            return type == AEItemStackType.ITEM_STACK_TYPE;
        }

        @Override
        public @Nullable T injectItems(T stack, Actionable mode, BaseActionSource source) {
            return left(stack, mode);
        }

        @Override
        public @Nullable T extractItems(T stack, Actionable mode, BaseActionSource source) {
            return out(stack, mode);
        }

        @Override
        public IItemList<T> getAvailableItems(IItemList<T> list) {
            return all(list);
        }

        @Override
        public IItemList<T> getAvailableItems(IItemList<T> list, int iteration) {
            return all(list);
        }

        @Override
        public @Nullable T getAvailableItem(T wanted, int iteration) {
            T most = wanted.copy();
            most.setStackSize(Long.MAX_VALUE);
            return out(most, Actionable.SIMULATE);
        }
    *///?}

        private static <T extends IAEStack<T>> @Nullable T sized(T stack, long amount) {
            if (amount <= 0)
                return null;
            T out = stack.copy();
            out.setStackSize(amount);
            return out;
        }

        private @Nullable T left(@Nullable T stack, Actionable mode) {
            return stack == null ? null : sized(stack, stack.getStackSize() - contents.insert(Ae2Stacks.key(stack), stack.getStackSize(), mode == Actionable.SIMULATE));
        }

        private @Nullable T out(@Nullable T stack, Actionable mode) {
            return stack == null ? null : sized(stack, contents.extract(Ae2Stacks.key(stack), stack.getStackSize(), mode == Actionable.SIMULATE));
        }

        /** Several add to the same list: a count stops at its end. */
        @SuppressWarnings("unchecked")
        private IItemList<T> all(IItemList<T> list) {
            contents.forEach((key, amount) -> {
                T stack = (T) (isItems() ? Ae2Stacks.item(key, amount) : Ae2Stacks.fluid(key, amount));
                if (stack == null)
                    return;
                T there = list.findPrecise(stack);
                if (there != null && there.getStackSize() + amount < 0)
                    stack.setStackSize(Long.MAX_VALUE - there.getStackSize());
                list.addStorage(stack);
            });
            return list;
        }

        @Override
        public AccessRestriction getAccess() {
            return AccessRestriction.READ_WRITE;
        }

        @Override
        public boolean isPrioritized(T stack) {
            return false;
        }

        @Override
        public boolean canAccept(T stack) {
            return true;
        }

        @Override
        public int getPriority() {
            return 0;
        }

        @Override
        public int getSlot() {
            return 0;
        }

        @Override
        public boolean validForPass(int pass) {
            return true;
        }
    }

    // ── what the cell sees ──

    /** Each change is written on the item at once: AE2 for these versions does not say when it is saved. */
    static final class Held implements Cell.Held, Cell.Rules {
        private final CellItem item;
        /** Weakly: it is what {@link #OPEN} finds this by. */
        private final java.lang.ref.WeakReference<ItemStack> stack;
        private final @Nullable ISaveProvider host;
        private NBTTagCompound said;
        private final Map<Key, Long> amounts = new LinkedHashMap<>();
        /** As they lie in the item's data. */
        private final Map<Key, NBTTagCompound> written = new LinkedHashMap<>();
        private final List<IAEStack<?>> list = new ArrayList<>();
        private final @Nullable FuzzyMode fuzzy;
        private final boolean inverted, shares, voids;

        Held(CellItem item, ItemStack stack, @Nullable ISaveProvider host, NBTTagCompound said) {
            this.item = item;
            this.stack = new java.lang.ref.WeakReference<>(stack);
            this.host = host;
            this.said = said;
            if (item.cell.isListed()) {
                CellUpgrades cards = new CellUpgrades(stack, CARDS);
                fuzzy = cards.getInstalledUpgrades(Upgrades.FUZZY) > 0 ? item.getFuzzyMode(stack) : null;
                inverted = cards.getInstalledUpgrades(Upgrades.INVERTER) > 0;
                //? if >=1.8 {
                shares = voids = false;
                CellConfig config = new CellConfig(stack);
                for (int i = 0; i < config.getSlots(); i++)
                    if (!Stacks.isEmpty(config.getStackInSlot(i))) {
                        ItemStack each = config.getStackInSlot(i);
                        list.add(Ae2Stacks.item(Keys.of(each), 1));
                        net.minecraftforge.fluids.FluidStack in = net.minecraftforge.fluids.FluidUtil.getFluidContained(each);
                        if (in != null)     // the workbench has only items: a bucket stands for its water, too
                            list.add(Ae2Stacks.fluid(Keys.of(in), 1));
                    }
                //?} else {
                /*shares = cards.getInstalledUpgrades(Upgrades.DISTRIBUTION) > 0;
                voids = cards.getInstalledUpgrades(Upgrades.VOID_OVERFLOW) > 0;
                CellConfig config = new CellConfig(stack);
                for (int i = 0; i < config.getSizeInventory(); i++)
                    if (config.getAEStackInSlot(i) != null)
                        list.add(config.getAEStackInSlot(i));
                *///?}
            } else {
                fuzzy = null;
                inverted = shares = voids = false;
            }
            NBTTagList stored = stack.getTagCompound() == null ? new NBTTagList() : stack.getTagCompound().getTagList(STORED, 10);
            for (int i = 0; i < stored.tagCount(); i++) {
                NBTTagCompound each = stored.getCompoundTagAt(i);
                Key key = LegacyItems.INSTANCE.read(Nbt.fromNbt(each.getCompoundTag("key")));
                if (key != null) {
                    amounts.put(key, each.getLong("n"));
                    written.put(key, each);
                }
            }
        }

        private NBTTagCompound tag() {
            ItemStack stack = this.stack.get();
            if (stack == null)      // thrown away meanwhile
                return new NBTTagCompound();
            if (stack.getTagCompound() == null)
                stack.setTagCompound(new NBTTagCompound());
            return stack.getTagCompound();
        }

        @Override
        public void changed() {
            if (host != null)
                host.saveChanges(null);
        }

        @Override
        public Map<Key, Long> amounts() {
            return Collections.unmodifiableMap(amounts);
        }

        @Override
        public void set(Key key, long amount) {
            NBTTagCompound there = written.get(key);
            if (amount > 0) {
                amounts.put(key, amount);
                if (there == null) {
                    there = new NBTTagCompound();
                    there.setTag("key", Nbt.toNbt(LegacyItems.INSTANCE.write(key)));
                    written.put(key, there);
                    if (!tag().hasKey(STORED))
                        tag().setTag(STORED, new NBTTagList());
                    tag().getTagList(STORED, 10).appendTag(there);
                }
                there.setLong("n", amount);
            } else if (there != null) {
                amounts.remove(key);
                written.remove(key);
                NBTTagList rest = new NBTTagList();
                written.values().forEach(rest::appendTag);
                if (written.isEmpty())
                    tag().removeTag(STORED);
                else
                    tag().setTag(STORED, rest);
            }
            changed();
        }

        @Override
        public Cell.Rules rules() {
            return this;
        }

        @Override
        public int perByte(Key key) {
            Integer own = Blocks.PER_BYTE.get(key.id());
            return own != null ? own : 8 * Math.max(1, key.amountPerUnit());
        }

        @Override
        public Object sort(Key key) {
            return Blocks.PER_BYTE.containsKey(key.id()) ? key : key.kind();
        }

        @Override
        public boolean mayHold(Key key) {
            Keys.ItemHandle handle = key.handle(Keys.ItemHandle.class);
            if (handle == null || !(handle.item() instanceof ICellWorkbenchItem))
                return true;
            ItemStack inner = handle.toStack(1);
            if (inner.getItem() instanceof CellItem) {
                Inside inside = open(inner, null);
                return inside == null || inside.open.exact() != null || inside.open.state() == Cell.State.EMPTY;
            }
            return isEmpty(inner);
        }

        private static boolean isEmpty(ItemStack cell) {
            //? if >=1.8 {
            ICellInventoryHandler<?> items = AEApi.instance().registries().cell().getCellInventory(cell, null, Ae2Stacks.items());
            ICellInventoryHandler<?> fluids = AEApi.instance().registries().cell().getCellInventory(cell, null, Ae2Stacks.fluids());
            return (items == null || items.getCellInv() == null || items.getCellInv().getStoredItemTypes() == 0)
                    && (fluids == null || fluids.getCellInv() == null || fluids.getCellInv().getStoredItemTypes() == 0);
            //?} else {
            /*for (IAEStackType<?> type : appeng.api.storage.data.AEStackTypeRegistry.getAllTypes())
                if (AEApi.instance().registries().cell().getCellInventory(cell, null, type) instanceof appeng.api.storage.ICellInventoryHandler<?> inside && inside.getCellInv() != null
                        && inside.getCellInv().getStoredItemTypes() > 0)
                    return false;
            return true;
            *///?}
        }

        @Override
        public Data data() {
            ItemStack stack = this.stack.get();
            return stack == null || stack.getTagCompound() == null ? new Data() : Nbt.fromNbt(stack.getTagCompound());
        }

        @Override
        public void remember(Data data) {
            ItemStack stack = this.stack.get();
            if (stack != null)
                stack.setTagCompound(data.size() == 0 ? null : Nbt.toNbt(data));
            changed();
        }

        private boolean isListed(Key key) {
            for (IAEStack<?> each : list)
                if (Ae2Stacks.key(each).equals(key) || fuzzy != null && each instanceof IAEItemStack item && Ae2Stacks.item(key, 1) != null && item.fuzzyComparison(Ae2Stacks.item(key, 1), fuzzy))
                    return true;
            return false;
        }

        @Override
        public boolean lets(Key key) {
            return list.isEmpty() || isListed(key) != inverted;
        }

        @Override
        public int listed() {
            return list.size();
        }

        @Override
        public boolean isInverted() {
            return inverted;
        }

        @Override
        public boolean isFuzzy() {
            return fuzzy != null;
        }

        @Override
        public boolean shares() {
            return shares;
        }

        @Override
        public boolean voids() {
            return voids;
        }
    }

    // ── the cell workbench ──

    @Override
    public boolean isEditable(ItemStack stack) {
        return cell.isListed();
    }

    //? if >=1.8 {
    @Override
    public IItemHandler getUpgradesInventory(ItemStack stack) {
        return new CellUpgrades(stack, CARDS);
    }

    @Override
    public IItemHandler getConfigInventory(ItemStack stack) {
        return new CellConfig(stack);
    }
    //?} else {
    /*@Override
    public IInventory getUpgradesInventory(ItemStack stack) {
        return new CellUpgrades(stack, CARDS);
    }

    @Override
    public IAEStackInventory getConfigAEInventory(ItemStack stack) {
        return new CellConfig(stack);
    }
    *///?}

    @Override
    public FuzzyMode getFuzzyMode(ItemStack stack) {
        String mode = stack.getTagCompound() == null ? "" : stack.getTagCompound().getString(FUZZY);
        for (FuzzyMode each : FuzzyMode.values())
            if (each.name().equals(mode))
                return each;
        return FuzzyMode.IGNORE_ALL;
    }

    @Override
    public void setFuzzyMode(ItemStack stack, FuzzyMode mode) {
        if (stack.getTagCompound() == null)
            stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setString(FUZZY, mode.name());
    }

    // ── what the player sees ──

    private void describe(ItemStack stack, List<String> lines) {
        for (Text line : cell.hint())
            lines.add(LegacyPlayer.component(line).getFormattedText());
        if (!cell.isListed())
            return;
        Held held = new Held(this, stack, null, new NBTTagCompound());
        Cell.Space space = cell.open(held).space();
        lines.add(space.used() + " " + GuiText.Of.getLocal() + " " + space.bytes() + " " + GuiText.BytesUsed.getLocal());
        lines.add(space.types() + " " + GuiText.Of.getLocal() + " " + space.mostTypes() + " " + GuiText.Types.getLocal());
        if (held.listed() > 0)
            lines.add(GuiText.Partitioned.getLocal() + " - " + (held.inverted ? GuiText.Excluded : GuiText.Included).getLocal() + " " + (held.fuzzy != null ? GuiText.Fuzzy : GuiText.Precise).getLocal());
    }

    /** An empty one comes apart, with its cards. */
    private void takeApart(ItemStack stack, EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP who) || cell.parts().isEmpty() || !player.isSneaking())
            return;
        Inside inside = open(stack, null);
        if (inside == null || inside.open.state() != Cell.State.EMPTY) {
            new LegacyPlayer(who).tell(Text.of("message.ae2_gvt.cell_not_empty"));
            return;
        }
        List<ItemStack> out = new ArrayList<>();
        for (String part : cell.parts())
            out.add(Stacks.of(LegacyItems.INSTANCE.named(part), 1));
        CellUpgrades cards = new CellUpgrades(stack, CARDS);
        //? if >=1.8 {
        for (int i = 0; i < cards.getSlots(); i++)
            if (!Stacks.isEmpty(cards.getStackInSlot(i)))
                out.add(cards.getStackInSlot(i).copy());
        stack.shrink(1);
        //?} else {
        /*for (int i = 0; i < cards.getSizeInventory(); i++)
            if (!Stacks.isEmpty(cards.getStackInSlot(i)))
                out.add(cards.getStackInSlot(i).copy());
        player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        *///?}
        for (ItemStack each : out)
            if (!player.inventory.addItemStackToInventory(each))
                player.entityDropItem(each, 0);
        player.inventoryContainer.detectAndSendChanges();
    }

    //? if >=1.8 {
    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        takeApart(player.getHeldItem(hand), player);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
        describe(stack, lines);
    }
    //?} else {
    /*@Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        takeApart(stack, player);
        return player.inventory.getCurrentItem() == null ? null : stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean more) {
        describe(stack, lines);
    }
    *///?}
}
