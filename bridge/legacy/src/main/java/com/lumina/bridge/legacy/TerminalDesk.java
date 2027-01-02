package com.lumina.bridge.legacy;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.content.Terminal;
import com.lumina.bridge.content.TerminalSite;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.network.NetworkService;
import com.lumina.bridge.screen.Desk;
import com.lumina.bridge.screen.PageLine;
import com.lumina.bridge.screen.PageSpec;

import appeng.api.AEApi;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingPatternDetails;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;

/** A {@link Terminal} at one of AE2's pattern containers, on the server: what the containers for a part and for an item have in common. */
final class TerminalDesk implements TerminalSite {
    private final TerminalHost host;
    private final EntityPlayerMP player;
    private final Container container;
    /** The slot for the written pattern. */
    private final Supplier<@Nullable ItemStack> slot;
    private final Consumer<@Nullable ItemStack> into;
    private final Terminal terminal;
    private final Products laid;
    private @Nullable Key last;
    /** AE2 looks at everything again as soon as the pattern lies in its slot: it is not one that the player put there. */
    private boolean writing;
    private Data shown = new Data();

    /** Where the products are laid out: each AE2 keeps them in another way. */
    interface Products {
        List<NetworkPattern.@Nullable Stack> get();

        void set(int place, NetworkPattern.@Nullable Stack to);
    }

    TerminalDesk(TerminalHost host, EntityPlayerMP player, Container container, Supplier<@Nullable ItemStack> slot, Consumer<@Nullable ItemStack> into,
                 Products laid) {
        this.host = host;
        this.player = player;
        this.container = container;
        this.slot = slot;
        this.into = into;
        this.laid = laid;
        terminal = host.spec().terminal().apply(this);
        last = Stacks.key(slot.get());
    }

    private static boolean isWritten(@Nullable Key key) {
        return key != null && LegacyItems.INSTANCE.isPattern(key);
    }

    /** @param ae2 writes the pattern into the slot, or does nothing when it lacks something */
    void write(List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out, Runnable ae2) {
        LegacyPlayer who = new LegacyPlayer(player);
        if (out.isEmpty() || in.stream().allMatch(java.util.Objects::isNull)) {
            terminal.unwritten(who, true);
            return;
        }
        Terminal.Writing wish = terminal.write(who, in, out);
        if (wish.refused())
            return;
        writing = true;
        ae2.run();
        Key now = Stacks.key(slot.get());
        if (isWritten(now)) {
            into.accept(Stacks.of(wish.instead() != null ? wish.instead() : plain(now), 1));
            if (terminal.written(who, Stacks.key(slot.get())))
                into.accept(Stacks.EMPTY);
        } else
            terminal.unwritten(who, false);
        last = Stacks.key(slot.get());
        writing = false;
        container.detectAndSendChanges();
    }

    /** AE2 for 1.7.10 writes who made it, and when: then no two would be the same pattern. */
    private static Key plain(Key pattern) {
        ItemStack stack = Stacks.of(pattern, 1);
        NBTTagCompound tag = stack.getTagCompound();
        tag.removeTag("author");
        tag.removeTag("encodedAt");
        return Keys.of(stack);
    }

    /** Once a tick. */
    void tick() {
        Key now = Stacks.key(slot.get());
        if (!writing && (now == null ? last != null : !now.equals(last))) {
            last = now;
            if (isWritten(now))
                terminal.put(now);
        }
        Data says = new Data();
        terminal.show(says);
        if (!says.equals(shown)) {
            shown = says;
            LegacyScreens.show(player, container.windowId, says);
        }
    }

    void act(EntityPlayerMP from, String what, int value) {
        if (host.isNear(from))
            terminal.act(new LegacyPlayer(from), what, value);
    }

    // ── what the terminal can ask ──

    @Override
    public @Nullable NetworkService service() {
        IGridNode node = host.getActionableNode();
        return node == null || node.getGrid() == null ? null : ((Ae2Engine) node.getGrid().getCache(Ae2Engine.class)).engine();
    }

    @Override
    public Data data() {
        return host.kept();
    }

    @Override
    public void remember(Data data) {
        host.keep(data);
    }

    private static Key table() {
        //? if >=1.8 {
        return Keys.of(new ItemStack(Blocks.CRAFTING_TABLE));
        //?} else {
        /*return Keys.of(new ItemStack(Blocks.crafting_table));
        *///?}
    }

    @Override
    public boolean isWorkstation(Key machine) {
        return machine.sameVariety(table());
    }

    @Override
    public @Nullable Key workstationOf(Key pattern) {
        ICraftingPatternDetails details = Ae2Grid.pattern(Stacks.of(pattern, 1), (WorldServer) player.getEntityWorld());
        return details != null && details.isCraftable() ? table() : null;
    }

    @Override
    public @Nullable Key recipe(Key workstation, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out) {
        InventoryCrafting grid = new InventoryCrafting(new appeng.container.ContainerNull(), 3, 3);
        NBTTagList from = new NBTTagList(), to = new NBTTagList();
        for (int i = 0; i < in.size(); i++) {
            NetworkPattern.Stack stack = in.get(i);
            if (stack != null && (i >= 9 || stack.amount() != 1 || stack.key().handle(Keys.ItemHandle.class) == null))
                return null;
            if (stack != null)
                grid.setInventorySlotContents(i, Stacks.of(stack.key(), 1));
            if (i < 9)
                from.appendTag(stack == null ? new NBTTagCompound() : Stacks.of(stack.key(), 1).writeToNBT(new NBTTagCompound()));
        }
        if (out.size() != 1 || out.get(0).key().handle(Keys.ItemHandle.class) == null)
            return null;
        //? if >=1.8 {
        IRecipe recipe = CraftingManager.findMatchingRecipe(grid, player.world);
        //?} else {
        /*IRecipe recipe = appeng.util.Platform.findMatchingRecipe(grid, player.worldObj);
        *///?}
        ItemStack made = recipe == null ? null : recipe.getCraftingResult(grid);
        if (Stacks.isEmpty(made) || !Keys.of(made).equals(out.get(0).key()) || Stacks.count(made) != out.get(0).amount())
            return null;
        to.appendTag(made.writeToNBT(new NBTTagCompound()));
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("in", from);
        tag.setTag("out", to);
        tag.setBoolean("crafting", true);
        tag.setBoolean("substitute", false);
        //? if >=1.8 {
        ItemStack pattern = AEApi.instance().definitions().items().encodedPattern().maybeStack(1).orElse(ItemStack.EMPTY);
        //?} else {
        /*ItemStack pattern = AEApi.instance().definitions().items().encodedPattern().maybeStack(1).get();
        *///?}
        pattern.setTagCompound(tag);
        return Keys.of(pattern);
    }

    @Override
    public List<NetworkPattern.@Nullable Stack> products() {
        return laid.get();
    }

    @Override
    public void products(List<NetworkPattern.@Nullable Stack> products) {
        for (int i = 0; i < products.size(); i++)
            laid.set(i, products.get(i));
    }

    @Override
    public void open(Player to, PageSpec page, Desk desk) {
        EntityPlayerMP who = ((LegacyPlayer) to).player();
        who.closeScreen();
        PageLine.open(to, page, desk, () -> host.isNear(who), LegacyScreens.toPlayer(who));
    }

    @Override
    public void open(Player to) {
        host.show(((LegacyPlayer) to).player());
    }
}
