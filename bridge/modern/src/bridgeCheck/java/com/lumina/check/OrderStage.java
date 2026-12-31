package com.lumina.check;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.ISubMenuHost;
import appeng.api.storage.ITerminalHost;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.Worlds;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21 {
import net.neoforged.neoforge.common.util.FakePlayerFactory;
//?} else {
/*import net.minecraftforge.common.util.FakePlayerFactory;
*///?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

import java.util.List;
import java.util.Map;

/** {@link OrderCheck}'s network, of the newer AE2's blocks. */
final class OrderStage implements OrderCheck.Stage {
    private final ServerLevel level;
    private CraftConfirmMenu confirm;
    private CraftingStatusMenu status;

    OrderStage(ServerLevel level) {
        this.level = level;
    }

    private static final Map<String, String> AE2 = Map.of("battery", "ae2:energy_cell", "energy", "ae2:creative_energy_cell", "drive", "ae2:drive", "provider", "ae2:pattern_provider",
            "assembler", "ae2:molecular_assembler", "cpu", "ae2:1k_crafting_storage", "wrench", "ae2:certus_quartz_wrench", "singularity", "ae2:singularity",
            //? if >=26.1 {
            /*"terminal", "ae2:me_chest");
            *///?} else {
            "terminal", "ae2:chest");
            //?}

    private static ItemStack stack(Key key, int count) {
        return key.handle(AEItemKey.class).toStack(count);
    }

    @Override
    public Key item(String name) {
        return GameCheck.item(AE2.getOrDefault(name, name));
    }

    @Override
    @SuppressWarnings("unchecked")
    public Key recipe(String made, int count, String... grid) {
        ItemStack[] in = new ItemStack[9];
        for (int i = 0; i < 9; i++)
            in[i] = i < grid.length && grid[i] != null ? stack(item(grid[i]), 1) : ItemStack.EMPTY;
        //? if >=26.1 {
        /*var id = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", made));
        var recipe = (net.minecraft.world.item.crafting.RecipeHolder<CraftingRecipe>) level.getServer().getRecipeManager().byKey(id).orElseThrow();
        *///?} elif >=1.21 {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", made);
        var recipe = (net.minecraft.world.item.crafting.RecipeHolder<CraftingRecipe>) level.getRecipeManager().byKey(id).orElseThrow();
        //?} else {
        /*var recipe = (CraftingRecipe) level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("minecraft", made)).orElseThrow();
        *///?}
        return Keys.of(AEItemKey.of(PatternDetailsHelper.encodeCraftingPattern(recipe, in, stack(item(made), count), false, false)));
    }

    @Override
    public Key forMachine(String in, int howMany, String out, int made) {
        GenericStack from = new GenericStack(item(in).handle(AEItemKey.class), howMany), to = new GenericStack(item(out).handle(AEItemKey.class), made);
        //? if >=1.21 {
        return Keys.of(AEItemKey.of(PatternDetailsHelper.encodeProcessingPattern(List.of(from), List.of(to))));
        //?} else {
        /*return Keys.of(AEItemKey.of(PatternDetailsHelper.encodeProcessingPattern(new GenericStack[]{from}, new GenericStack[]{to})));
        *///?}
    }

    @Override
    public void cell(Pos pos) {
        ((DriveBlockEntity) level.getBlockEntity(Positions.toMc(pos))).getInternalInventory().setItemDirect(0, stack(GameCheck.item("ae2:item_storage_cell_64k"), 1));
    }

    @Override
    public void cell(Pos pos, int slot, @org.jetbrains.annotations.Nullable Key cell) {
        ((DriveBlockEntity) level.getBlockEntity(Positions.toMc(pos))).getInternalInventory().setItemDirect(slot, cell == null ? ItemStack.EMPTY : stack(cell, 1));
    }

    @Override
    public boolean inDrive(Pos pos, int slot) {
        return !((DriveBlockEntity) level.getBlockEntity(Positions.toMc(pos))).getInternalInventory().getStackInSlot(slot).isEmpty();
    }

    @Override
    public void patterns(Pos provider, List<Key> patterns) {
        var logic = ((PatternProviderBlockEntity) level.getBlockEntity(Positions.toMc(provider))).getLogic();
        for (int i = 0; i < patterns.size(); i++)
            logic.getPatternInv().setItemDirect(i, stack(patterns.get(i), 1));
        logic.updatePatterns();
    }

    @Override
    public HostNode host(Pos pos, NetworkHost host) {
        return Worlds.host(Worlds.of(level), pos, host);
    }

    private MEStorage storage(Pos pos) {
        for (Direction side : Direction.values()) {
            var node = GridHelper.getExposedNode(level, Positions.toMc(pos), side);
            if (node != null)
                return node.getGrid().getStorageService().getInventory();
        }
        throw new AssertionError("no network at " + pos);
    }

    @Override
    public long stored(Pos pos, Key key) {
        return storage(pos).getAvailableStacks().get(Keys.toAe(key));
    }

    @Override
    public long store(Pos pos, Key key, long amount) {
        return storage(pos).insert(Keys.toAe(key), amount, Actionable.MODULATE, IActionSource.empty());
    }

    @Override
    public boolean isOnline(Pos pos) {
        for (Direction side : Direction.values()) {
            var node = GridHelper.getExposedNode(level, Positions.toMc(pos), side);
            if (node != null)
                return node.isActive();
        }
        return false;
    }

    @Override
    public void load(Pos pos, int blocks) {
        for (int x = pos.x() - blocks >> 4; x <= pos.x() + blocks >> 4; x++)
            for (int z = pos.z() - blocks >> 4; z <= pos.z() + blocks >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
    }

    @Override
    public void command(String words, Pos at) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level)
                .withPosition(net.minecraft.world.phys.Vec3.atCenterOf(Positions.toMc(at))), words);
    }

    @Override
    public void cable(Pos below, Pos pos) {
        appeng.api.parts.PartHelper.setPart(level, Positions.toMc(pos), null, null,
                (appeng.api.parts.IPartItem<?>) stack(GameCheck.item("ae2:fluix_glass_cable"), 1).getItem());
    }

    private com.lumina.bridge.modern.TerminalPart part(Pos cable) {
        return (com.lumina.bridge.modern.TerminalPart) appeng.api.parts.PartHelper.getPart(level, Positions.toMc(cable), Direction.SOUTH);
    }

    @Override
    public void part(Pos cable, com.lumina.bridge.Face side, String id) {
        appeng.api.parts.PartHelper.setPart(level, Positions.toMc(cable), Positions.toMc(side), null, (appeng.api.parts.IPartItem<?>) stack(GameCheck.item(id), 1).getItem());
    }

    @Override
    public Key water() {
        return Keys.of(appeng.api.stacks.AEFluidKey.of(net.minecraft.world.level.material.Fluids.WATER));
    }

    private com.lumina.bridge.modern.TerminalMenu open(Pos cable) {
        ServerPlayer player = player();
        player.setPos(cable.x() + 0.5, cable.y(), cable.z() + 2.5);
        return com.lumina.bridge.modern.Terminals.open(player, part(cable));
    }

    private static GenericStack generic(com.lumina.bridge.network.NetworkPattern.Stack stack) {
        return stack == null ? null : new GenericStack(Keys.toAe(stack.key()), stack.amount());
    }

    @Override
    public boolean hasRecipe(String name) {
        //? if >=26.1 {
        /*return level.getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("ae2_gvt", name))).isPresent();
        *///?} elif >=1.21 {
        return level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ae2_gvt", name)).isPresent();
        //?} else {
        /*return level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("ae2_gvt", name)).isPresent();
        *///?}
    }

    @Override
    public com.lumina.bridge.network.NetworkPattern.Stack crafted(Key... grid) {
        List<ItemStack> laid = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++)
            laid.add(i < grid.length && grid[i] != null ? stack(grid[i], 1) : ItemStack.EMPTY);
        ItemStack made = ItemStack.EMPTY;
        //? if >=26.1 {
        /*var in = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, laid);
        for (var recipe : level.recipeAccess().recipeMap().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, level).toList())
            made = recipe.value().assemble(in);
        *///?} elif >=1.21 {
        var in = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, laid);
        for (var recipe : level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, level))
            made = recipe.value().assemble(in, level.registryAccess());
        //?} else {
        /*var in = new net.minecraft.world.inventory.TransientCraftingContainer(new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
            @Override
            public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                return false;
            }
        }, 3, 3);
        for (int i = 0; i < 9; i++)
            in.setItem(i, laid.get(i));
        for (var recipe : level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, level))
            made = recipe.assemble(in, level.registryAccess());
        *///?}
        return made.isEmpty() ? null : new com.lumina.bridge.network.NetworkPattern.Stack(Keys.of(AEItemKey.of(made)), made.getCount());
    }

    @Override
    public Map<Key, Long> drops(Pos pos, boolean silk) {
        ItemStack tool = stack(item("minecraft:diamond_pickaxe"), 1);
        if (silk)
            //? if >=1.21 {
            tool.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
            //?} else {
            /*tool.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
            *///?}
        Map<Key, Long> out = new java.util.HashMap<>();
        for (ItemStack each : net.minecraft.world.level.block.Block.getDrops(level.getBlockState(Positions.toMc(pos)), level, Positions.toMc(pos), null, player(), tool))
            out.merge(Keys.of(AEItemKey.of(each)), (long) each.getCount(), Long::sum);
        return out;
    }

    @Override
    public void randomTick(Pos pos) {
        level.getBlockState(Positions.toMc(pos)).randomTick(level, Positions.toMc(pos), level.getRandom());
    }

    @Override
    public void explode(Pos pos, float power) {
        level.explode(null, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5, power, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
    }

    @Override
    public com.lumina.bridge.port.World other(String name, Pos pos) {
        for (ServerLevel each : level.getServer().getAllLevels())
            if (com.lumina.bridge.modern.Worlds.of(each).name().equals(name)) {
                each.setChunkForced(pos.x() >> 4, pos.z() >> 4, true);
                each.getChunk(pos.x() >> 4, pos.z() >> 4);
                return com.lumina.bridge.modern.Worlds.of(each);
            }
        throw new AssertionError("no world " + name);
    }

    @Override
    public void natural(String id, Pos pos) {
        command("place structure " + id + " " + pos.x() + " " + pos.y() + " " + pos.z(), pos);
    }

    @Override
    public void holdsMatter(Pos pos) {
        Map<appeng.api.stacks.AEKey, Long> kept = new java.util.HashMap<>();
        MEStorage store = new MEStorage() {
            @Override
            public long insert(appeng.api.stacks.AEKey what, long amount, Actionable mode, IActionSource source) {
                if (what instanceof AEItemKey || what instanceof appeng.api.stacks.AEFluidKey)
                    return 0;
                if (mode == Actionable.MODULATE)
                    kept.merge(what, amount, Long::sum);
                return amount;
            }

            @Override
            public long extract(appeng.api.stacks.AEKey what, long amount, Actionable mode, IActionSource source) {
                long out = Math.min(amount, kept.getOrDefault(what, 0L));
                if (mode == Actionable.MODULATE && out > 0)
                    kept.merge(what, -out, Long::sum);
                return out;
            }

            @Override
            public void getAvailableStacks(appeng.api.stacks.KeyCounter out) {
                kept.forEach(out::add);
            }

            @Override
            public net.minecraft.network.chat.Component getDescription() {
                return net.minecraft.network.chat.Component.literal("matter");
            }
        };
        for (Direction side : Direction.values()) {
            var node = GridHelper.getExposedNode(level, Positions.toMc(pos), side);
            if (node != null) {
                node.getGrid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(store));
                return;
            }
        }
        throw new AssertionError("no network at " + pos);
    }

    @Override
    public long charge(Pos pos, int energy) {
        //? if >=26.1 {
        /*var to = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, Positions.toMc(pos), Direction.UP);
        try (var move = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int in = to.insert(energy, move);
            move.commit();
            return in;
        }
        *///?} elif >=1.21 {
        return level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, Positions.toMc(pos), Direction.UP).receiveEnergy(energy, false);
        //?} else {
        /*return level.getBlockEntity(Positions.toMc(pos)).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(AssertionError::new)
                .receiveEnergy(energy, false);
        *///?}
    }

    @Override
    public long draw(Pos pos, int energy) {
        //? if >=26.1 {
        /*var from = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, Positions.toMc(pos), Direction.UP);
        try (var move = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int out = from.extract(energy, move);
            move.commit();
            return out;
        }
        *///?} elif >=1.21 {
        return level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, Positions.toMc(pos), Direction.UP).extractEnergy(energy, false);
        //?} else {
        /*return level.getBlockEntity(Positions.toMc(pos)).getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(AssertionError::new)
                .extractEnergy(energy, false);
        *///?}
    }

    @Override
    public boolean hand(Pos pos, Key pattern) {
        var details = PatternDetailsHelper.decodePattern(pattern.handle(AEItemKey.class), level);
        //? if >=1.21 {
        var machine = appeng.api.implementations.blockentities.ICraftingMachine.of(level, Positions.toMc(pos), Direction.UP);
        //?} else {
        /*var machine = appeng.api.implementations.blockentities.ICraftingMachine.of(level.getBlockEntity(Positions.toMc(pos)), Direction.UP);
        *///?}
        var inputs = new appeng.api.stacks.KeyCounter[details.getInputs().length];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = new appeng.api.stacks.KeyCounter();
            var in = details.getInputs()[i];
            inputs[i].add(in.getPossibleInputs()[0].what(), in.getPossibleInputs()[0].amount() * in.getMultiplier());
        }
        return machine != null && machine.acceptsPlans() && machine.pushPattern(details, inputs, Direction.UP);
    }

    private void click(ServerPlayer player, Pos pos) {
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(Positions.toMc(pos)), net.minecraft.core.Direction.UP, Positions.toMc(pos), false);
        //? if >=1.21 {
        net.neoforged.neoforge.common.CommonHooks
        //?} else {
        /*net.minecraftforge.common.ForgeHooks
        *///?}
                .onRightClickBlock(player, net.minecraft.world.InteractionHand.MAIN_HAND, Positions.toMc(pos), hit);
    }

    @Override
    public void copy(Pos from, Pos to) {
        ServerPlayer player = player();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack(GameCheck.item("ae2:memory_card"), 1));
        player.setShiftKeyDown(true);
        click(player, from);
        player.setShiftKeyDown(false);
        click(player, to);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    @Override
    public int pocket(Key key, int count) {
        var slots = player().getInventory();
        int had = 0;
        for (int i = 0; i < 36; i++)
            if (!slots.getItem(i).isEmpty() && Keys.of(AEItemKey.of(slots.getItem(i))).equals(key)) {
                had += slots.getItem(i).getCount();
                slots.setItem(i, ItemStack.EMPTY);
            }
        if (count > 0)
            slots.setItem(20, stack(key, count));
        return had;
    }

    @Override
    public void wrench(Pos pos) {
        ServerPlayer player = player();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack(item("wrench"), 1));
        player.setShiftKeyDown(true);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(Positions.toMc(pos)), net.minecraft.core.Direction.UP, Positions.toMc(pos), false);
        //? if >=1.21 {
        net.neoforged.neoforge.common.CommonHooks
        //?} else {
        /*net.minecraftforge.common.ForgeHooks
        *///?}
                .onRightClickBlock(player, net.minecraft.world.InteractionHand.MAIN_HAND, Positions.toMc(pos), hit);
        player.setShiftKeyDown(false);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private boolean marks;

    @Override
    public void marks(boolean on) {
        marks = on;
    }

    @Override
    public Key write(Pos cable, Key machine, com.lumina.bridge.network.NetworkPattern.Stack[] in, com.lumina.bridge.network.NetworkPattern.Stack out) {
        var menu = open(cable);
        menu.setCarried(machine == null ? ItemStack.EMPTY : stack(machine, 1));
        menu.act(player(), "machine", 0);
        menu.setCarried(ItemStack.EMPTY);
        var logic = part(cable).getLogic();
        logic.getEncodedInputInv().clear();
        logic.getEncodedOutputInv().clear();
        for (int i = 0; i < in.length; i++)
            logic.getEncodedInputInv().setStack(i, generic(in[i]));
        logic.getEncodedOutputInv().setStack(0, generic(out));
        logic.getBlankPatternInv().setItemDirect(0, stack(GameCheck.item("ae2:blank_pattern"), 1));
        menu.broadcastChanges();
        if (marks)
            menu.act(player(), "mark", 0);
        menu.encode();
        menu.broadcastChanges();
        ItemStack written = logic.getEncodedPatternInv().getStackInSlot(0).copy();
        logic.getEncodedPatternInv().setItemDirect(0, ItemStack.EMPTY);
        logic.getBlankPatternInv().setItemDirect(0, ItemStack.EMPTY);
        menu.broadcastChanges();
        return written.isEmpty() ? null : Keys.of(AEItemKey.of(written));
    }

    @Override
    public void look(Pos cable, Key pattern) {
        var menu = open(cable);
        var logic = part(cable).getLogic();
        logic.getEncodedPatternInv().setItemDirect(0, stack(pattern, 1));
        menu.broadcastChanges();
        logic.getEncodedPatternInv().setItemDirect(0, ItemStack.EMPTY);
        menu.broadcastChanges();
    }

    @Override
    public com.lumina.bridge.data.Data terminalData(Pos cable) {
        return part(cable).kept();
    }

    @Override
    public void breakBlock(Pos pos) {
        level.destroyBlock(Positions.toMc(pos), true);
    }

    @Override
    public String block(Pos pos) {
        return level.getBlockState(Positions.toMc(pos)).toString();
    }

    @Override
    public com.lumina.bridge.content.Wearer wearer(Pos at, Key... worn) {
        ServerPlayer player = player();
        player.setPos(at.x() + 0.5, at.y(), at.z() + 0.5);
        var places = List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET);
        for (int i = 0; i < places.size(); i++)
            player.setItemSlot(places.get(i), i < worn.length ? stack(worn[i], 1) : ItemStack.EMPTY);
        return com.lumina.bridge.modern.Wearers.of(player);
    }

    @Override
    public void wearerTick() {
        player().tickCount++;
        com.lumina.bridge.modern.Wearers.tick(player());
    }

    @Override
    public float strike(String how, float amount) {
        var by = player().damageSources();
        return how.equals("fall") ? com.lumina.bridge.modern.Wearers.lands(player()) ? 0 : amount : com.lumina.bridge.modern.Wearers.hurt(player(), how.equals("fire") ? by.onFire() : by.magic(), amount);
    }

    private ServerPlayer player() {
        return FakePlayerFactory.getMinecraft(level);
    }

    @Override
    public void orderAtTerminal(Pos pos, Key what, int amount) {
        confirm = new CraftConfirmMenu(1, player().getInventory(), (ISubMenuHost) level.getBlockEntity(Positions.toMc(pos)));
        if (!confirm.planJob(Keys.toAe(what), amount, CalculationStrategy.REPORT_MISSING_ITEMS))
            throw new AssertionError("the confirm screen finds no network");
    }

    @Override
    public String planAtTerminal() {
        confirm.broadcastChanges();
        if (!confirm.isValidMenu())
            throw new AssertionError("the confirm screen has closed");
        return confirm.getPlan() == null ? null : confirm.getPlan().isSimulation() ? "missing" : "complete";
    }

    @Override
    public void startAtTerminal() {
        confirm.startJob();
    }

    @Override
    public String statusScreen(Pos pos) {
        status = new CraftingStatusMenu(1, player().getInventory(), (ITerminalHost) level.getBlockEntity(Positions.toMc(pos)));
        status.broadcastChanges();
        status.broadcastChanges();
        for (var cpu : status.cpuList.cpus())
            if (cpu.serial() == status.getSelectedCpuSerial() && cpu.currentJob() != null)
                return cpu.currentJob().what().getId().toString();
        return "";
    }

    @Override
    public void cancelInStatusScreen() {
        status.cancelCrafting();
        status.broadcastChanges();
    }

    @Override
    public boolean isPlannedByAe2ForMachines(Pos pos, Key what) {
        var chest = (IActionHost) level.getBlockEntity(Positions.toMc(pos));
        var made = chest.getActionableNode().getGrid().getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(chest), Keys.toAe(what), 1,
                CalculationStrategy.REPORT_MISSING_ITEMS);
        // AE2 plans on its own thread while the server goes on, so it is not waited for
        return !made.getClass().getName().contains("lumina");
    }
}
