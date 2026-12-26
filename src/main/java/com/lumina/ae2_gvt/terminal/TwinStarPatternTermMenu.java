package com.lumina.ae2_gvt.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.lumina.twinstar.algorithm.ae2.PatternInputFaces;
import com.lumina.twinstar.algorithm.ae2.PatternIgnoreNbt;
import com.lumina.twinstar.algorithm.ae2.PatternInputGuiSlots;
import com.lumina.twinstar.algorithm.ae2.PatternDispatchDone;
import com.lumina.twinstar.algorithm.ae2.PatternOutputGuiSlots;
import com.lumina.ae2_gvt.items.DispatchMarker;
import com.lumina.twinstar.algorithm.ae2.PatternInputRoles;
import com.lumina.twinstar.algorithm.ae2.PatternInputTargets;
import com.lumina.twinstar.storage.TwinstarContent;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.menu.slot.FakeSlot;
import appeng.parts.encoding.EncodingMode;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * AE2's pattern encoding menu, locked to the processing layout, plus the machine ghost slot and the
 * sub-machine ones (blocks near the machine some materials go into; set in their own dialog), and
 * the machine faces each material goes in through (set in the amount dialog of an
 * input slot; used by interfaces set to "specified") or where else it goes (its sub-machines, in front
 * of the machine). Extending AE2's menu keeps its ME grid,
 * encoding and recipe-transfer handling.
 */
public class TwinStarPatternTermMenu extends PatternEncodingTermMenu {
    private static final String RECIPE_FILLED = "recipeFilled";
    private static final String SET_INPUT_FACES = "setInputFaces";
    private static final String SET_INPUT_TARGET = "setInputTarget";
    private static final String SET_INPUT_ROLE = "setInputRole";
    private static final String SET_INPUT_GUI_SLOT = "setInputGuiSlot";
    private static final String SET_OUTPUT_GUI_SLOT = "setOutputGuiSlot";
    private static final String SET_SEQUENCE_START = "setSequenceStart";
    private static final String SET_IGNORE_NBT = "setIgnoreNbt";
    private static final String SET_OUTPUT_DONE = "setOutputDone";
    private static final String USE_MARKER = "useMarker";

    private final ITwinStarTermHost host;
    private final FakeSlot machineSlot;
    private final List<FakeSlot> subMachineSlots = new ArrayList<>();
    private final FakeSlot toolSlot;
    /** Per processing input slot the face bits of what is in it ("" = not set), ';' between slots. */
    @GuiSync(201)
    public String inputFaces = "";
    /** Per processing input slot where what is in it goes ("" = into the machine), ';' between slots. */
    @GuiSync(203)
    public String inputTargets = "";
    /** Per processing input slot what it is besides used up (PatternInputRoles; "" = used up), ';' between slots. */
    @GuiSync(206)
    public String inputRoles = "";
    /** Per processing input slot the GUI slot its material goes into ("" = the first that takes it), ';' between slots. */
    @GuiSync(207)
    public String inputGuiSlots = "";
    /** Per processing output slot the GUI slot its product is taken out of ("" = any result slot), ';' between slots. */
    @GuiSync(208)
    public String outputGuiSlots = "";
    /** per machine (item id) the GUI slot a sequence pattern starts at, "id=n;id=n" (see the part) */
    @GuiSync(209)
    public String sequenceStarts = "";
    /** Per processing input slot, then per output slot: 1 when its NBT does not matter. */
    @GuiSync(204)
    public String ignoreNbtIn = "";
    @GuiSync(205)
    public String ignoreNbtOut = "";
    /** Per processing output slot: 1 when it counts as made once the run's materials are in the machine (a marker always does). */
    @GuiSync(210)
    public String outputDone = "";
    /** the encoded pattern slot as last seen: one put in loads its settings, like AE2 loads the rest */
    private ItemStack lastEncoded = ItemStack.EMPTY;
    /**
     * While AE2 encodes: the pattern it puts in the slot is not one put in by the player, so it must not reset the
     * faces and the other settings; it did, and every pattern came out without them.
     */
    private boolean encoding;

    public TwinStarPatternTermMenu(MenuType<?> menuType, int id, Inventory ip, ITwinStarTermHost host) {
        super(menuType, id, ip, host, true);
        this.host = host;
        this.machineSlot = new FakeSlot(host.state().getMachineInv(), 0);
        this.machineSlot.setHideAmount(true);
        this.addSlot(this.machineSlot, TwinStarTerminal.MACHINE_SLOT);
        this.toolSlot = new FakeSlot(host.state().getToolInv(), 0);
        this.toolSlot.setHideAmount(true);
        this.addSlot(this.toolSlot, TwinStarTerminal.TOOL_SLOT);
        for (int i = 0; i < TwinStarTerminal.SUB_MACHINES; i++) {
            FakeSlot sub = new FakeSlot(host.state().getSubMachineInv(), i);
            sub.setHideAmount(true);
            subMachineSlots.add(sub);
            this.addSlot(sub, TwinStarTerminal.SUB_MACHINE_SLOTS);
        }
        host.addSlots(this::addSlot);

        // one combined pattern type: no crafting / smithing / stonecutting modes
        this.mode = EncodingMode.PROCESSING;
        if (this.isServerSide()) {
            host.getLogic().setMode(EncodingMode.PROCESSING);
            lastEncoded = encodedSlot().getItem().copy();
        }
        registerClientAction(RECIPE_FILLED, this::receiveRecipeFilled);
        registerClientAction(SET_INPUT_FACES, String.class, this::receiveInputFaces);
        registerClientAction(SET_INPUT_TARGET, String.class, this::receiveInputTarget);
        registerClientAction(SET_INPUT_ROLE, String.class, this::receiveInputRole);
        registerClientAction(SET_INPUT_GUI_SLOT, String.class, this::receiveInputGuiSlot);
        registerClientAction(SET_OUTPUT_GUI_SLOT, String.class, this::receiveOutputGuiSlot);
        registerClientAction(SET_SEQUENCE_START, String.class, this::receiveSequenceStart);
        registerClientAction(SET_IGNORE_NBT, String.class, this::receiveIgnoreNbt);
        registerClientAction(SET_OUTPUT_DONE, String.class, this::receiveOutputDone);
        registerClientAction(USE_MARKER, String.class, this::receiveUseMarker);
    }

    private Slot encodedSlot() {
        return this.getSlots(SlotSemantics.ENCODED_PATTERN).get(0);
    }

    /**
     * AE2 encodes a processing pattern; we turn it into a synthesis pattern (same data) and stamp
     * the machine on it (or clear a stale one).
     */
    @Override
    public void encode() {
        if (this.isServerSide()) {
            String refused = refusal();
            if (refused != null) {
                // above the hotbar, not in chat
                getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable(refused)
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
                return;
            }
        }
        encoding = true;
        try {
            super.encode();
        } finally {
            encoding = false;
        }
        if (this.isClientSide()) {
            return;
        }
        Slot encoded = encodedSlot();
        ItemStack pattern = encoded.getItem();
        if (!PatternDetailsHelper.isEncodedPattern(pattern)) {
            return;
        }
        if (!pattern.is(TwinStarTerminal.PATTERN.get())) {
            pattern = pattern.transmuteCopy(TwinStarTerminal.PATTERN.get());
        }
        // the machine; with it, the sub-machines left to right (no repeats, not the machine itself)
        ItemStack machine = this.machineSlot.getItem();
        List<Holder<Item>> subs = new ArrayList<>();
        for (FakeSlot slot : subMachineSlots) {
            ItemStack m = slot.getItem();
            if (!m.isEmpty() && m.getItem() != machine.getItem() && subs.stream().noneMatch(h -> h.value() == m.getItem())) {
                subs.add(m.getItemHolder());
            }
        }
        if (machine.isEmpty()) {
            pattern.remove(TwinStarTerminal.PATTERN_MACHINE.get());
        } else {
            pattern.set(TwinStarTerminal.PATTERN_MACHINE.get(), machine.getItemHolder());
        }
        ItemStack tool = toolSlot.getItem();
        if (machine.isEmpty() || tool.isEmpty()) {
            pattern.remove(TwinStarTerminal.PATTERN_TOOL.get());
        } else {
            pattern.set(TwinStarTerminal.PATTERN_TOOL.get(), tool.getItemHolder());
        }
        if (machine.isEmpty() || subs.isEmpty()) {
            pattern.remove(TwinStarTerminal.PATTERN_SUB_MACHINES.get());
        } else {
            pattern.set(TwinStarTerminal.PATTERN_SUB_MACHINES.get(), List.copyOf(subs));
        }
        if (!machine.isEmpty()) {
            // the next pattern for this machine starts with them
            host.state().setLastSubMachines(machine.getItem(), subs.stream().map(Holder::value).toList());
        }
        pattern.remove(TwinstarContent.OLD_CHANCES.get());
        List<PatternInputFaces.Entry> faces = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots()) {
            GenericStack in = GenericStack.fromItemStack(slot.getItem());
            if (in == null || faces.stream().anyMatch(e -> e.key().equals(in.what()))) {
                continue;
            }
            int f = host.state().getInputFaces(in.what());
            if (f != 0) {
                faces.add(new PatternInputFaces.Entry(in.what(), f));
            }
        }
        if (faces.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_INPUT_FACES.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_INPUT_FACES.get(), new PatternInputFaces(faces));
        }
        List<PatternInputTargets.Entry> targets = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots()) {
            GenericStack in = GenericStack.fromItemStack(slot.getItem());
            if (in == null || targets.stream().anyMatch(e -> e.key().equals(in.what()))) {
                continue;
            }
            int t = host.state().getInputTarget(in.what());
            if (t != PatternInputTargets.DEFAULT) {
                targets.add(new PatternInputTargets.Entry(in.what(), t));
            }
        }
        List<PatternInputRoles.Entry> roles = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots()) {
            GenericStack in = GenericStack.fromItemStack(slot.getItem());
            if (in == null || roles.stream().anyMatch(e -> e.key().equals(in.what()))) {
                continue;
            }
            int r = host.state().getInputRole(in.what());
            if (r != PatternInputRoles.NORMAL) {
                roles.add(new PatternInputRoles.Entry(in.what(), r));
            }
        }
        List<PatternOutputGuiSlots.Entry> outGui = new ArrayList<>();
        for (FakeSlot slot : getProcessingOutputSlots()) {
            GenericStack out = GenericStack.fromItemStack(slot.getItem());
            if (out == null || outGui.stream().anyMatch(e -> e.key().equals(out.what()))) {
                continue;
            }
            int g = host.state().getOutputGuiSlot(out.what());
            if (g > 0) {
                outGui.add(new PatternOutputGuiSlots.Entry(out.what(), g));
            }
        }
        List<appeng.api.stacks.AEKey> done = new ArrayList<>();
        for (FakeSlot slot : getProcessingOutputSlots()) {
            GenericStack out = GenericStack.fromItemStack(slot.getItem());
            if (out != null && !done.contains(out.what()) && host.state().isDispatchDone(out.what())) {
                done.add(out.what());
            }
        }
        if (done.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_DISPATCH_DONE.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_DISPATCH_DONE.get(), new PatternDispatchDone(done));
        }
        if (outGui.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_OUTPUT_GUI_SLOTS.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_OUTPUT_GUI_SLOTS.get(), new PatternOutputGuiSlots(outGui));
        }
        // per material slot, in the order AE2 lists them (the filled ones): the same material can go into many places
        List<Integer> guiSlots = new ArrayList<>();
        FakeSlot[] inSlots = getProcessingInputSlots();
        for (int i = 0; i < inSlots.length; i++) {
            if (GenericStack.fromItemStack(inSlots[i].getItem()) != null) {
                guiSlots.add(host.state().getInputGuiSlot(i));
            }
        }
        if (guiSlots.stream().allMatch(g -> g == 0)) {
            pattern.remove(TwinstarContent.PATTERN_INPUT_GUI_SLOTS.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_INPUT_GUI_SLOTS.get(), new PatternInputGuiSlots(guiSlots));
        }
        if (roles.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_INPUT_ROLES.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_INPUT_ROLES.get(), new PatternInputRoles(roles));
        }
        if (targets.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_INPUT_TARGETS.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_INPUT_TARGETS.get(), new PatternInputTargets(targets));
        }
        List<appeng.api.stacks.AEKey> nbtIn = new ArrayList<>(), nbtOut = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots()) {
            GenericStack in = GenericStack.fromItemStack(slot.getItem());
            if (in != null && !nbtIn.contains(in.what()) && host.state().ignoresNbt(in.what(), false)) {
                nbtIn.add(in.what());
            }
        }
        for (FakeSlot slot : getProcessingOutputSlots()) {
            GenericStack out = GenericStack.fromItemStack(slot.getItem());
            if (out != null && !nbtOut.contains(out.what()) && host.state().ignoresNbt(out.what(), true)) {
                nbtOut.add(out.what());
            }
        }
        if (nbtIn.isEmpty() && nbtOut.isEmpty()) {
            pattern.remove(TwinstarContent.PATTERN_IGNORE_NBT.get());
        } else {
            pattern.set(TwinstarContent.PATTERN_IGNORE_NBT.get(), new PatternIgnoreNbt(nbtIn, nbtOut));
        }
        encoded.set(pattern);
        lastEncoded = pattern.copy();
        uploadToHub(encoded);
    }

    /**
     * The pattern just encoded goes straight into the twin-star hub of the network (the slot is then empty). With no active hub
     * on the network it stays in the slot as before; with one that has the same pattern already or no room it stays and says so.
     */
    private void uploadToHub(Slot encoded) {
        ItemStack pattern = encoded.getItem();
        var actionHost = getActionHost();
        var node = actionHost == null ? null : actionHost.getActionableNode();
        var grid = node == null ? null : node.getGrid();
        if (grid == null || !PatternDetailsHelper.isEncodedPattern(pattern))
            return;
        boolean sawHub = false, same = false;
        for (Class<?> type : grid.getMachineClasses()) {
            if (!com.lumina.ae2_gvt.blockentities.cpu.TwinStarHostBlockEntity.class.isAssignableFrom(type))
                continue;
            for (appeng.api.networking.IGridNode n : grid.getMachineNodes(type)) {
                if (!(n.getOwner() instanceof com.lumina.ae2_gvt.blockentities.cpu.TwinStarHostBlockEntity hub) || !hub.isHostActive())
                    continue;
                sawHub = true;
                for (int i = 0; i < hub.getStoredPatterns(); i++)
                    if (ItemStack.matches(hub.getPatterns().getStackInSlot(i), pattern))
                        same = true;
                if (same)
                    break;
                var handler = hub.getInsertOnlyHandler();
                if (!handler.insertItem(0, pattern.copyWithCount(1), true).isEmpty())
                    continue;                       // this hub is full: another one may have room
                handler.insertItem(0, pattern.copyWithCount(1), false);
                encoded.set(ItemStack.EMPTY);
                lastEncoded = ItemStack.EMPTY;
                say("ae2_gvt.pattern.uploaded", net.minecraft.ChatFormatting.AQUA);
                return;
            }
            if (same)
                break;
        }
        if (same)
            say("ae2_gvt.pattern.upload_same", net.minecraft.ChatFormatting.GOLD);
        else if (sawHub)
            say("ae2_gvt.pattern.upload_full", net.minecraft.ChatFormatting.GOLD);
    }

    /** A line above the hotbar, not in chat. */
    private void say(String key, net.minecraft.ChatFormatting color) {
        getPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable(key).withStyle(color), true);
    }

    /**
     * Why this pattern may not be encoded (a lang key), or null: it needs a machine; one naming a crafting
     * table or the like must be that block's real recipe, since the black hole makes what it says.
     */
    private @Nullable String refusal() {
        ItemStack machine = this.machineSlot.getItem();
        if (machine.isEmpty()) {
            return "ae2_gvt.pattern.refused.no_machine";
        }
        if (!com.lumina.twinstar.algorithm.ae2.PatternJudging.isJudged(machine.getItem())) {
            return null;
        }
        List<GenericStack> ins = new ArrayList<>();
        for (FakeSlot slot : getProcessingInputSlots()) {
            GenericStack in = GenericStack.fromItemStack(slot.getItem());
            if (in != null) {
                ins.add(in);
            }
        }
        List<GenericStack> outs = new ArrayList<>();
        for (FakeSlot slot : getProcessingOutputSlots()) {
            GenericStack out = GenericStack.fromItemStack(slot.getItem());
            if (out != null) {
                outs.add(out);
            }
        }
        var level = getPlayer().level();
        return com.lumina.twinstar.algorithm.ae2.PatternJudging.acceptsTyped(machine.getItem(), ins, outs, level) ? null : "ae2_gvt.pattern.refused.not_recipe";
    }

    /** A pattern put in: its machine and sub-machines go back in their slots, like AE2 puts back the rest. */
    private void loadMachines(ItemStack pattern) {
        Holder<Item> machine = pattern.get(TwinStarTerminal.PATTERN_MACHINE.get());
        host.state().getMachineInv().setItemDirect(0, machine == null ? ItemStack.EMPTY : new ItemStack(machine));
        Holder<Item> tool = pattern.get(TwinStarTerminal.PATTERN_TOOL.get());
        host.state().getToolInv().setItemDirect(0, tool == null ? ItemStack.EMPTY : new ItemStack(tool));
        List<Holder<Item>> subs = pattern.getOrDefault(TwinStarTerminal.PATTERN_SUB_MACHINES.get(), List.of());
        for (int i = 0; i < TwinStarTerminal.SUB_MACHINES; i++) {
            host.state().getSubMachineInv().setItemDirect(i, i < subs.size() ? new ItemStack(subs.get(i)) : ItemStack.EMPTY);
        }
    }

    @Override
    public void clear() {
        super.clear();
        if (this.isServerSide()) {
            host.state().clearInputFaces();
            host.state().clearInputTargets();
            host.state().clearInputRoles();
            host.state().clearInputGuiSlots();
            host.state().clearOutputGuiSlots();
            host.state().clearDispatchDone();
            host.state().clearIgnoreNbt();
            clearSubMachines();
        }
    }

    /**
     * A new pattern begins (cleared, or filled from JEI): the last one's sub-machines go, and those last
     * encoded with the machine now in its slot come in (JEI may put its own after this).
     */
    private void clearSubMachines() {
        fillSubMachines(machineSlot.getItem());
    }

    /** The sub-machine slots: those last encoded with {@code machine}, else empty. */
    private void fillSubMachines(ItemStack machine) {
        host.state().getToolInv().setItemDirect(0, ItemStack.EMPTY);
        List<Item> subs = machine.isEmpty() ? List.of() : host.state().getLastSubMachines(machine.getItem());
        for (int i = 0; i < TwinStarTerminal.SUB_MACHINES; i++) {
            host.state().getSubMachineInv().setItemDirect(i, i < subs.size() ? new ItemStack(subs.get(i)) : ItemStack.EMPTY);
        }
        machineSeen = machine.getItem();
    }

    /** the machine slot as last seen: a machine put in brings its sub-machines when none are set */
    private @Nullable Item machineSeen;

    @Override
    public void broadcastChanges() {
        if (this.isServerSide()) {
            ItemStack machineNow = machineSlot.getItem();
            Item machineItem = machineNow.isEmpty() ? null : machineNow.getItem();
            if (machineItem != machineSeen) {
                // what the last pattern left (faces, targets, GUI slots, catalysts, done on dispatch, tool, sub-machines) is
                // that machine's: another machine starts clean, with the sub-machines it was last encoded with
                boolean changed = machineSeen != null;
                machineSeen = machineItem;
                if (changed) {
                    host.state().clearMachineSettings();
                    fillSubMachines(machineNow);
                } else if (machineItem != null && subMachineSlots.stream().noneMatch(Slot::hasItem)) {
                    fillSubMachines(machineNow);
                }
            }
            ItemStack now = encodedSlot().getItem();
            if (!encoding && !ItemStack.matches(now, lastEncoded)) {
                lastEncoded = now.copy();
                if (PatternDetailsHelper.isEncodedPattern(now)) {
                    // a pattern put in: AE2 fills the grid from it. What an older version marked as only coming
                    // sometimes is not carried along
                    var maybe = now.get(TwinstarContent.OLD_CHANCES.get());
                    if (maybe != null) {
                        dropOutputs(maybe::has);
                    }
                    host.state().clearInputFaces();
                    PatternInputFaces f = now.get(TwinstarContent.PATTERN_INPUT_FACES.get());
                    if (f != null) {
                        f.entries().forEach(e -> host.state().setInputFaces(e.key(), e.faces()));
                    }
                    host.state().clearIgnoreNbt();
                    PatternIgnoreNbt n = now.get(TwinstarContent.PATTERN_IGNORE_NBT.get());
                    if (n != null) {
                        n.inputs().forEach(k -> host.state().setIgnoreNbt(k, false, true));
                        n.outputs().forEach(k -> host.state().setIgnoreNbt(k, true, true));
                    }
                    host.state().clearDispatchDone();
                    PatternDispatchDone doneNow = now.get(TwinstarContent.PATTERN_DISPATCH_DONE.get());
                    if (doneNow != null) {
                        doneNow.keys().forEach(k -> host.state().setDispatchDone(k, true));
                    }
                    host.state().clearOutputGuiSlots();
                    PatternOutputGuiSlots outGuiNow = now.get(TwinstarContent.PATTERN_OUTPUT_GUI_SLOTS.get());
                    if (outGuiNow != null) {
                        outGuiNow.entries().forEach(e -> host.state().setOutputGuiSlot(e.key(), e.slot()));
                    }
                    host.state().clearInputGuiSlots();
                    PatternInputGuiSlots guiNow = now.get(TwinstarContent.PATTERN_INPUT_GUI_SLOTS.get());
                    pendingGuiSlots = guiNow == null ? null : guiNow.slots();
                    applyPendingGuiSlots();
                    host.state().clearInputRoles();
                    PatternInputRoles roleNow = now.get(TwinstarContent.PATTERN_INPUT_ROLES.get());
                    if (roleNow != null) {
                        roleNow.entries().forEach(e -> host.state().setInputRole(e.key(), e.role()));
                    }
                    host.state().clearInputTargets();
                    PatternInputTargets t = now.get(TwinstarContent.PATTERN_INPUT_TARGETS.get());
                    if (t != null) {
                        t.entries().forEach(e -> host.state().setInputTarget(e.key(), e.target()));
                    }
                    loadMachines(now);
                    machineSeen = machineSlot.getItem().isEmpty() ? null : machineSlot.getItem().getItem();
                }
            }
            FakeSlot[] outs = getProcessingOutputSlots();
            StringBuilder ob = new StringBuilder();
            for (int i = 0; i < outs.length; i++) {
                if (i > 0) {
                    ob.append(';');
                }
                GenericStack out = GenericStack.fromItemStack(outs[i].getItem());
                int g = out == null ? 0 : host.state().getOutputGuiSlot(out.what());
                if (g != 0) {
                    ob.append(g);
                }
            }
            outputGuiSlots = ob.toString();
            StringBuilder sb2 = new StringBuilder();
            host.state().getSequenceStarts().forEach((id, n) -> sb2.append(sb2.isEmpty() ? "" : ";").append(id).append('=').append(n));
            sequenceStarts = sb2.toString();
            StringBuilder fb = new StringBuilder();
            FakeSlot[] ins = getProcessingInputSlots();
            for (int i = 0; i < ins.length; i++) {
                if (i > 0) {
                    fb.append(';');
                }
                GenericStack in = GenericStack.fromItemStack(ins[i].getItem());
                int f = in == null ? 0 : host.state().getInputFaces(in.what());
                if (f != 0) {
                    fb.append(f);
                }
            }
            inputFaces = fb.toString();
            StringBuilder tb = new StringBuilder();
            for (int i = 0; i < ins.length; i++) {
                if (i > 0) {
                    tb.append(';');
                }
                GenericStack in = GenericStack.fromItemStack(ins[i].getItem());
                int t = in == null ? 0 : host.state().getInputTarget(in.what());
                if (t != 0) {
                    tb.append(t);
                }
            }
            inputTargets = tb.toString();
            StringBuilder rb = new StringBuilder();
            for (int i = 0; i < ins.length; i++) {
                if (i > 0) {
                    rb.append(';');
                }
                GenericStack in = GenericStack.fromItemStack(ins[i].getItem());
                int r = in == null ? 0 : host.state().getInputRole(in.what());
                if (r != 0) {
                    rb.append(r);
                }
            }
            inputRoles = rb.toString();
            StringBuilder gb = new StringBuilder();
            for (int i = 0; i < ins.length; i++) {
                if (i > 0) {
                    gb.append(';');
                }
                GenericStack in = GenericStack.fromItemStack(ins[i].getItem());
                int g = in == null ? 0 : host.state().getInputGuiSlot(i);
                if (g != 0) {
                    gb.append(g);
                }
            }
            inputGuiSlots = gb.toString();
            applyPendingGuiSlots();
            ignoreNbtIn = nbtFlags(ins, false);
            ignoreNbtOut = nbtFlags(outs, true);
            StringBuilder db = new StringBuilder();
            for (FakeSlot slot : outs) {
                GenericStack g = GenericStack.fromItemStack(slot.getItem());
                db.append(g != null && (host.state().isDispatchDone(g.what()) || DispatchMarker.is(g.what())) ? '1' : '0');
            }
            outputDone = db.toString();
        }
        super.broadcastChanges();
    }

    // ── what an older version marked as only coming sometimes ──

    /** Client, after JEI's [+] filled the slots. */
    public void recipeFilled() {
        sendClientAction(RECIPE_FILLED);
    }

    /** The slots JEI filled arrived before this (same connection, in order). */
    private void receiveRecipeFilled() {
        clearSubMachines();
    }

    /**
     * Empties the processing output slots holding something {@code maybe} says only comes sometimes, the others move
     * up. Of the same thing in two slots the first stays: which of them is the sure one is not known.
     */
    private void dropOutputs(java.util.function.Predicate<appeng.api.stacks.AEKey> maybe) {
        FakeSlot[] outs = getProcessingOutputSlots();
        List<ItemStack> kept = new ArrayList<>();
        java.util.Set<appeng.api.stacks.AEKey> seen = new java.util.HashSet<>();
        boolean dropped = false;
        for (FakeSlot slot : outs) {
            GenericStack out = GenericStack.fromItemStack(slot.getItem());
            if (out == null) {
                continue;
            }
            boolean again = !seen.add(out.what());
            if (maybe.test(out.what()) && (again || java.util.Arrays.stream(outs).filter(o -> {
                GenericStack s = GenericStack.fromItemStack(o.getItem());
                return s != null && s.what().equals(out.what());
            }).count() == 1)) {
                dropped = true;
            } else {
                kept.add(slot.getItem().copy());
            }
        }
        if (!dropped) {
            return;
        }
        for (int i = 0; i < outs.length; i++) {
            outs[i].setFilterTo(i < kept.size() ? kept.get(i) : ItemStack.EMPTY);
        }
    }

    /** The face bits shown for processing input slot {@code index} (0 = not set). */
    public int getInputFaces(int index) {
        String[] parts = inputFaces.split(";", -1);
        if (index < 0 || index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Client: sets the faces of what is in processing input slot {@code index}. */
    public void setInputFaces(int index, int faces) {
        sendClientAction(SET_INPUT_FACES, index + ";" + faces);
    }

    private void receiveInputFaces(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            int faces = Integer.parseInt(parts[1]);
            FakeSlot[] ins = getProcessingInputSlots();
            if (index < 0 || index >= ins.length) {
                return;
            }
            GenericStack in = GenericStack.fromItemStack(ins[index].getItem());
            if (in != null) {
                host.state().setInputFaces(in.what(), faces);
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    private String nbtFlags(FakeSlot[] slots, boolean output) {
        StringBuilder sb = new StringBuilder();
        for (FakeSlot slot : slots) {
            GenericStack g = GenericStack.fromItemStack(slot.getItem());
            sb.append(g != null && host.state().ignoresNbt(g.what(), output) ? '1' : '0');
        }
        return sb.toString();
    }

    /** The NBT of what is in processing input ({@code output} false) or output slot {@code index} does not matter. */
    public boolean ignoresNbt(int index, boolean output) {
        String flags = output ? ignoreNbtOut : ignoreNbtIn;
        return index >= 0 && index < flags.length() && flags.charAt(index) == '1';
    }

    /** Client: whether the NBT of what is in that slot matters. */
    public void setIgnoreNbt(int index, boolean output, boolean ignore) {
        sendClientAction(SET_IGNORE_NBT, (output ? "o" : "i") + ";" + index + ";" + (ignore ? 1 : 0));
    }

    private void receiveIgnoreNbt(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 3) {
            return;
        }
        try {
            boolean output = parts[0].equals("o");
            int index = Integer.parseInt(parts[1]);
            FakeSlot[] slots = output ? getProcessingOutputSlots() : getProcessingInputSlots();
            if (index < 0 || index >= slots.length) {
                return;
            }
            GenericStack g = GenericStack.fromItemStack(slots[index].getItem());
            if (g != null) {
                host.state().setIgnoreNbt(g.what(), output, parts[2].equals("1"));
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** The product in processing output slot {@code index} counts as made once the run's materials are in the machine. */
    public boolean isOutputDone(int index) {
        return index >= 0 && index < outputDone.length() && outputDone.charAt(index) == '1';
    }

    /** Client: sets whether the product in that output slot counts as made when the materials are in. */
    public void setOutputDone(int index, boolean done) {
        sendClientAction(SET_OUTPUT_DONE, index + ";" + (done ? 1 : 0));
    }

    private void receiveOutputDone(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            FakeSlot[] outs = getProcessingOutputSlots();
            if (index < 0 || index >= outs.length) {
                return;
            }
            GenericStack out = GenericStack.fromItemStack(outs[index].getItem());
            if (out != null) {
                host.state().setDispatchDone(out.what(), parts[1].equals("1"));
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** Client: turns the product in that output slot into the dispatch marker (the amount stays). */
    public void useMarker(int index) {
        sendClientAction(USE_MARKER, String.valueOf(index));
    }

    private void receiveUseMarker(String arg) {
        try {
            int index = Integer.parseInt(arg);
            FakeSlot[] outs = getProcessingOutputSlots();
            if (index < 0 || index >= outs.length) {
                return;
            }
            GenericStack out = GenericStack.fromItemStack(outs[index].getItem());
            if (out != null) {
                outs[index].set(GenericStack.wrapInItemStack(new GenericStack(DispatchMarker.key(out.what(), getPlayer().level().registryAccess()), Math.max(1, out.amount()))));
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** Where processing input slot {@code index}'s material goes (0 = into the machine). */
    public int getInputTarget(int index) {
        String[] parts = inputTargets.split(";", -1);
        if (index < 0 || index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String machineId(ItemStack machine) {
        return machine.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(machine.getItem()).toString();
    }

    /** The GUI slot a sequence pattern for {@code machine} starts at (1 = the menu's first slot). */
    public int getSequenceStart(ItemStack machine) {
        String id = machineId(machine);
        for (String part : sequenceStarts.split(";")) {
            int eq = part.lastIndexOf('=');
            if (eq > 0 && part.substring(0, eq).equals(id)) {
                try {
                    return Integer.parseInt(part.substring(eq + 1));
                } catch (NumberFormatException e) {
                    return 1;
                }
            }
        }
        return 1;
    }

    /** Client: sets the GUI slot a sequence pattern for {@code machine} starts at. */
    public void setSequenceStart(ItemStack machine, int start) {
        sendClientAction(SET_SEQUENCE_START, machineId(machine) + "=" + start);
    }

    private void receiveSequenceStart(String arg) {
        int eq = arg.lastIndexOf('=');
        if (eq < 0) {
            return;
        }
        try {
            int start = Integer.parseInt(arg.substring(eq + 1));
            if (start >= 1 && start <= PatternInputGuiSlots.MAX) {
                host.state().setSequenceStart(arg.substring(0, eq), start);
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** The GUI slot processing output slot {@code index}'s product is taken out of (0 = any result slot). */
    public int getOutputGuiSlot(int index) {
        String[] parts = outputGuiSlots.split(";", -1);
        if (index < 0 || index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Client: sets the GUI slot the product in processing output slot {@code index} is taken out of. */
    public void setOutputGuiSlot(int index, int slot) {
        sendClientAction(SET_OUTPUT_GUI_SLOT, index + ";" + slot);
    }

    private void receiveOutputGuiSlot(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            int slot = Integer.parseInt(parts[1]);
            FakeSlot[] outs = getProcessingOutputSlots();
            if (index < 0 || index >= outs.length || slot < 0 || slot > PatternOutputGuiSlots.MAX) {
                return;
            }
            GenericStack out = GenericStack.fromItemStack(outs[index].getItem());
            if (out != null) {
                host.state().setOutputGuiSlot(out.what(), slot);
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** The GUI slot processing input slot {@code index}'s material goes into (0 = the first that takes it). */
    public int getInputGuiSlot(int index) {
        String[] parts = inputGuiSlots.split(";", -1);
        if (index < 0 || index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Client: sets the GUI slot the material in processing input slot {@code index} goes into. */
    public void setInputGuiSlot(int index, int slot) {
        sendClientAction(SET_INPUT_GUI_SLOT, index + ";" + slot);
    }

    private void receiveInputGuiSlot(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            int slot = Integer.parseInt(parts[1]);
            FakeSlot[] ins = getProcessingInputSlots();
            if (index < 0 || index >= ins.length || slot < 0 || slot > PatternInputGuiSlots.MAX) {
                return;
            }
            host.state().setInputGuiSlot(index, slot);
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** the GUI slots of a pattern that was put in, waiting for the grid to be filled from it (they go to its filled slots in order) */
    private @Nullable List<Integer> pendingGuiSlots;

    private void applyPendingGuiSlots() {
        if (pendingGuiSlots == null) {
            return;
        }
        FakeSlot[] ins = getProcessingInputSlots();
        int filled = 0;
        for (FakeSlot s : ins) {
            if (GenericStack.fromItemStack(s.getItem()) != null) {
                filled++;
            }
        }
        if (filled == 0) {
            return;     // the grid is not filled yet
        }
        int n = 0;
        for (int i = 0; i < ins.length && n < pendingGuiSlots.size(); i++) {
            if (GenericStack.fromItemStack(ins[i].getItem()) != null) {
                host.state().setInputGuiSlot(i, pendingGuiSlots.get(n++));
            }
        }
        pendingGuiSlots = null;
    }

    /** What processing input slot {@code index}'s material is besides used up ({@link PatternInputRoles}; 0 = used up). */
    public int getInputRole(int index) {
        String[] parts = inputRoles.split(";", -1);
        if (index < 0 || index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Client: sets what the material in processing input slot {@code index} is besides used up. */
    public void setInputRole(int index, int role) {
        sendClientAction(SET_INPUT_ROLE, index + ";" + role);
    }

    private void receiveInputRole(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            int role = Integer.parseInt(parts[1]);
            FakeSlot[] ins = getProcessingInputSlots();
            if (index < 0 || index >= ins.length || role < 0 || role >= PatternInputRoles.KINDS) {
                return;
            }
            GenericStack in = GenericStack.fromItemStack(ins[index].getItem());
            if (in != null) {
                host.state().setInputRole(in.what(), role);
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    /** Client: sets where what is in processing input slot {@code index} goes. */
    public void setInputTarget(int index, int target) {
        sendClientAction(SET_INPUT_TARGET, index + ";" + target);
    }

    private void receiveInputTarget(String arg) {
        String[] parts = arg.split(";");
        if (parts.length != 2) {
            return;
        }
        try {
            int index = Integer.parseInt(parts[0]);
            int target = Integer.parseInt(parts[1]);
            FakeSlot[] ins = getProcessingInputSlots();
            if (index < 0 || index >= ins.length) {
                return;
            }
            GenericStack in = GenericStack.fromItemStack(ins[index].getItem());
            if (in != null) {
                int kind = PatternInputTargets.kind(target);
                host.state().setInputTarget(in.what(), PatternInputTargets.of(kind, PatternInputTargets.distance(target)));
            }
        } catch (NumberFormatException e) {
            // a malformed request: ignore it
        }
    }

    public FakeSlot getMachineSlot() {
        return machineSlot;
    }

    public FakeSlot getToolSlot() {
        return toolSlot;
    }

    public List<FakeSlot> getSubMachineSlots() {
        return subMachineSlots;
    }

    @Override
    public void setMode(EncodingMode mode) {
        // the mode is fixed
    }
}
