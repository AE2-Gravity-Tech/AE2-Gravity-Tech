package com.lumina.bridge.modern;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.menu.slot.FakeSlot;
import appeng.parts.encoding.EncodingMode;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** AE2's pattern terminal, writing for machines only, with a {@link Terminal} that has a say in what becomes of a pattern. */
public final class TerminalMenu extends PatternEncodingTermMenu implements Talks, TerminalSite {
    final TerminalHost host;
    /** On the server only. */
    private final @Nullable Terminal terminal;
    private ItemStack written = ItemStack.EMPTY;
    /** AE2 looks at everything again as soon as the pattern lies in its slot: it is not one that the player put there. */
    private boolean writing;
    Data shown = new Data();

    TerminalMenu(MenuType<?> type, int id, Inventory inventory, TerminalHost host) {
        super(type, id, inventory, host, true);
        this.host = host;
        host.addSlots(this::addSlot);
        mode = EncodingMode.PROCESSING;
        host.getLogic().setMode(EncodingMode.PROCESSING);
        terminal = isServerSide() ? host.spec().terminal().apply(this) : null;
        written = slot().getItem().copy();
    }

    private Slot slot() {
        return getSlots(SlotSemantics.ENCODED_PATTERN).get(0);
    }

    /** There is no other. */
    @Override
    public void setMode(EncodingMode mode) {
    }

    // ── writing ──

    private static NetworkPattern.@Nullable Stack stack(FakeSlot slot) {
        GenericStack in = GenericStack.fromItemStack(slot.getItem());
        return in == null ? null : new NetworkPattern.Stack(Keys.of(in.what()), in.amount());
    }

    @Override
    public void encode() {
        if (terminal == null) {
            super.encode();
            return;
        }
        ServerPlayer player = (ServerPlayer) getPlayer();
        ModernPlayer who = new ModernPlayer(player);
        Component cutOff = host.cutOff();
        if (cutOff != null) {
            who.hint(cutOff);
            return;
        }
        List<NetworkPattern.@Nullable Stack> in = new ArrayList<>();
        List<NetworkPattern.Stack> out = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots())
            in.add(stack(slot));
        for (FakeSlot slot : getProcessingOutputSlots())
            if (stack(slot) != null)
                out.add(stack(slot));
        Terminal.Writing wish = terminal.write(who, in, out);
        if (wish.refused())
            return;
        ItemStack before = slot().getItem().copy();
        writing = true;
        super.encode();
        ItemStack now = slot().getItem();
        if (PatternDetailsHelper.isEncodedPattern(now) && !(ItemStack.matches(before, now) && out.isEmpty())) {
            if (wish.instead() != null)
                slot().set(wish.instead().handle(AEItemKey.class).toStack(1));
            if (terminal.written(who, Keys.of(AEItemKey.of(slot().getItem()))))
                slot().set(ItemStack.EMPTY);
        } else
            terminal.unwritten(who, out.isEmpty() || in.stream().allMatch(java.util.Objects::isNull));
        written = slot().getItem().copy();
        writing = false;
    }

    @Override
    public void broadcastChanges() {
        if (terminal != null) {
            ItemStack now = slot().getItem();
            if (!writing && !ItemStack.matches(now, written)) {
                written = now.copy();
                if (PatternDetailsHelper.isEncodedPattern(now))
                    terminal.put(Keys.of(AEItemKey.of(now)));
            }
            // a recipe put in has changed it
            if (host.getLogic().getMode() != EncodingMode.PROCESSING)
                host.getLogic().setMode(EncodingMode.PROCESSING);
        }
        super.broadcastChanges();
        if (terminal == null)
            return;
        Data now = new Data();
        terminal.show(now);
        if (!now.equals(shown)) {
            shown = now;
            ModernScreens.show((ServerPlayer) getPlayer(), containerId, now);
        }
    }

    // ── its view ──

    @Override
    public void shown(Data data) {
        shown = data;
    }

    @Override
    public void act(ServerPlayer from, String what, int value) {
        if (terminal != null && stillValid(from))
            terminal.act(new ModernPlayer(from), what, value);
    }

    // ── what the terminal can ask ──

    @Override
    public @Nullable NetworkService service() {
        IGridNode node = getActionHost() == null ? null : getActionHost().getActionableNode();
        return node == null || node.getGrid() == null ? null : node.getGrid().getService(Ae2Engine.class).engine();
    }

    @Override
    public Data data() {
        return host.kept();
    }

    @Override
    public void remember(Data data) {
        host.keep(data);
    }

    @Override
    public boolean isWorkstation(Key machine) {
        return Workstations.is(machine);
    }

    @Override
    public @Nullable Key workstationOf(Key pattern) {
        return Workstations.of(pattern, getPlayer().level());
    }

    @Override
    public @Nullable Key recipe(Key workstation, List<NetworkPattern.@Nullable Stack> in, List<NetworkPattern.Stack> out) {
        return Workstations.pattern(workstation, in, out, (net.minecraft.server.level.ServerLevel) getPlayer().level());
    }

    @Override
    public List<NetworkPattern.@Nullable Stack> products() {
        List<NetworkPattern.@Nullable Stack> out = new ArrayList<>();
        for (FakeSlot slot : getProcessingOutputSlots())
            out.add(stack(slot));
        return out;
    }

    @Override
    public void products(List<NetworkPattern.@Nullable Stack> products) {
        FakeSlot[] slots = getProcessingOutputSlots();
        for (int i = 0; i < slots.length; i++) {
            NetworkPattern.Stack to = i < products.size() ? products.get(i) : null;
            slots[i].set(to == null ? ItemStack.EMPTY : GenericStack.wrapInItemStack(new GenericStack(Keys.toAe(to.key()), to.amount())));
        }
    }

    @Override
    public void open(Player player, PageSpec page, Desk desk) {
        ServerPlayer who = ((ModernPlayer) player).player();
        who.closeContainer();
        PageLine.open(player, page, desk, () -> !who.hasDisconnected() && host.isNear(who), ModernScreens.toPlayer(who));
    }

    @Override
    public void open(Player player) {
        MenuOpener.open(Terminals.menu, ((ModernPlayer) player).player(), getLocator());
    }
}
