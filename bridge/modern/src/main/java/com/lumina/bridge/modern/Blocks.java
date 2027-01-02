package com.lumina.bridge.modern;

import com.lumina.bridge.ModId;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Command;
import com.lumina.bridge.content.ItemSpec;
import com.lumina.bridge.content.PartSpec;
import com.lumina.bridge.content.Registrar;
import com.lumina.bridge.content.TabSpec;
import com.lumina.bridge.content.TerminalSpec;
import com.lumina.bridge.screen.ScreenSpec;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
//? if >=26.1 {
/*import net.minecraft.resources.Identifier;
*///?} else {
import net.minecraft.resources.ResourceLocation;
//?}
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
//? if >=26.4 {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
*///?} else {
import net.minecraft.world.level.block.SoundType;
//?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
//? if >=1.21 {
import appeng.api.AECapabilities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
//?} else {
/*import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;
*///?}

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The mod's blocks, made of their {@link BlockSpec}s when the game asks for them. */
final class Blocks implements Registrar {
    private static Blocks here;
    private final IEventBus bus;

    @Override
    public void grown(String... crystals) {
        //? if >=1.21 && <26.1
        com.lumina.bridge.modern.compat.CrystalScience.register(bus, List.of(crystals));
    }

    private final Map<BlockSpec, Block> blocks = new LinkedHashMap<>();
    private final List<ItemSpec> items = new ArrayList<>();
    private final List<PartSpec> parts = new ArrayList<>();
    private final List<OwnController> controllers = new ArrayList<>();
    private final List<com.lumina.bridge.content.ControllerSpec> controllerSpecs = new ArrayList<>();
    private final List<com.lumina.bridge.content.ArmorSpec> armor = new ArrayList<>();
    private final Map<String, List<Item>> tabs = new LinkedHashMap<>();
    private final Map<String, Command> commands = new LinkedHashMap<>();

    Blocks(IEventBus bus) {
        here = this;
        this.bus = bus;
        bus.addListener(this::register);
        Terminals.start(bus);
        //? if >=1.21 {
        bus.addListener(this::capabilities);
        bus.addListener((appeng.api.parts.RegisterPartCapabilitiesEvent event) -> {
            //? if >=26.1 {
            /*event.register(Capabilities.Item.BLOCK, (part, side) -> part.items(), MachinePart.class);
            event.register(Capabilities.Fluid.BLOCK, (part, side) -> part.fluids(), MachinePart.class);
            *///?} else {
            event.register(Capabilities.ItemHandler.BLOCK, (part, side) -> part.items(), MachinePart.class);
            event.register(Capabilities.FluidHandler.BLOCK, (part, side) -> part.fluids(), MachinePart.class);
            //?}
        });
        bus.addListener(ModernScreens::packets);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ModernLife::exploded);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ModernLife::explodes);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Cards::clicked);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Dismantle::clicked);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(InAir::clicked);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) -> commands(e.getDispatcher()));
        //?} else {
        /*ModernScreens.packets();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ModernLife::exploded);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ModernLife::explodes);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Cards::clicked);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Dismantle::clicked);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(InAir::clicked);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) -> commands(e.getDispatcher()));
        *///?}
    }

    static java.util.Collection<Block> all() {
        return here.blocks.values();
    }

    static Block named(BlockSpec spec) {
        return here.blocks.get(spec);
    }

    @Override
    public void block(BlockSpec spec) {
        blocks.put(spec, null);
        ModernLooks.ROOM.add(ModId.ID + ":" + spec.id(), spec);
    }

    @Override
    public void look(BlockSpec spec) {
        ModernLooks.ROOM.add(ModId.ID + ":" + spec.id(), spec);
    }

    @Override
    public void item(ItemSpec spec) {
        items.add(spec);
    }

    @Override
    public void controller(com.lumina.bridge.content.ControllerSpec spec) {
        controllerSpecs.add(spec);
    }

    @Override
    public void armor(com.lumina.bridge.content.ArmorSpec spec) {
        armor.add(spec);
    }

    @Override
    public void key(com.lumina.bridge.content.KeySpec spec) {
        Wearers.KEYS.put(spec.id(), spec);
    }

    @Override
    public void terminal(TerminalSpec spec) {
        Terminals.add(spec);
    }

    @Override
    public void part(PartSpec spec) {
        parts.add(spec);
    }

    static List<PartSpec> parts() {
        return here.parts;
    }

    private final List<ModernLand.Kind> natural = new ArrayList<>();
    private final List<ModernLand.Own> worlds = new ArrayList<>();

    @Override
    public void natural(com.lumina.bridge.content.NaturalSpec spec) {
        natural.add(new ModernLand.Kind(spec));
    }

    @Override
    public void world(com.lumina.bridge.content.OwnWorldSpec spec) {
        worlds.add(new ModernLand.Own(spec));
        ModernLooks.SKIES.put(ModId.ID + ":" + spec.id(), spec.sky());
    }

    @Override
    public void matter(com.lumina.bridge.content.MatterSpec spec) {
        Matter.add(spec);
    }

    @Override
    public void scene(com.lumina.bridge.effect.SceneSpec spec) {
        ModernLooks.SCENES.add(spec);
    }

    /** They are coloured as AE2's cables are. */
    static final List<Item> PART_ITEMS = new ArrayList<>();

    @Override
    public void explosions(com.lumina.bridge.content.ExplosionWatch watch) {
        ModernLife.watch(watch);
    }

    @Override
    public void command(String words, Command run) {
        commands.put(words, run);
    }

    private final Map<String, com.lumina.bridge.content.Typed> typed = new LinkedHashMap<>();

    @Override
    public void typed(String words, com.lumina.bridge.content.Typed run) {
        typed.put(words, run);
    }

    private record Asker(CommandSourceStack source) implements com.lumina.bridge.content.Typed.Asker {
        @Override
        public void say(com.lumina.bridge.content.Text text) {
            source.sendSuccess(() -> ModernPlayer.component(text), false);
        }

        @Override
        public void fail(com.lumina.bridge.content.Text text) {
            source.sendFailure(ModernPlayer.component(text));
        }

        @Override
        public com.lumina.bridge.content.@org.jetbrains.annotations.Nullable Player player() {
            return source.getPlayer() == null ? null : new ModernPlayer(source.getPlayer());
        }
    }

    private static int typed(com.lumina.bridge.content.Typed run, CommandSourceStack source, String rest) {
        run.run(Worlds.of(source.getLevel()), Positions.of(BlockPos.containing(source.getPosition())), new Asker(source), rest);
        return 1;
    }

    /** All the words that are left; 26.4 opens no world with a command that has Brigadier's own. */
    private static com.mojang.brigadier.arguments.ArgumentType<String> words() {
        //? if >=26.4 {
        /*return net.minecraft.commands.arguments.StringArgument.greedyString();
        *///?} else {
        return com.mojang.brigadier.arguments.StringArgumentType.greedyString();
        //?}
    }

    private static LiteralArgumentBuilder<CommandSourceStack> forOperators(LiteralArgumentBuilder<CommandSourceStack> command) {
        //? if >=26.4 {
        /*return command.requires(Commands.hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS));
        *///?} elif >=26.1 {
        /*return command.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        *///?} else {
        return command.requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS));
        //?}
    }

    @Override
    public void screen(ScreenSpec spec) {
        ModernScreens.add(spec);
    }

    /** Word by word; two that begin alike are put together by the game. */
    private void commands(CommandDispatcher<CommandSourceStack> to) {
        commands.forEach((words, run) -> {
            String[] each = words.split(" ");
            LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(each[each.length - 1]).executes(c -> {
                CommandSourceStack source = c.getSource();
                Component said = ModernPlayer.component(run.run(Worlds.of(source.getLevel()), Positions.of(BlockPos.containing(source.getPosition()))));
                source.sendSuccess(() -> said, true);
                return 1;
            });
            for (int i = each.length - 2; i >= 0; i--)
                command = Commands.literal(each[i]).then(command);
            to.register(forOperators(command));
        });
        typed.forEach((words, run) -> {
            String[] each = words.split(" ");
            LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(each[each.length - 1]).executes(c -> typed(run, c.getSource(), ""))
                    .then(Commands.argument("more", words())
                            .executes(c -> typed(run, c.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "more").trim())));
            for (int i = each.length - 2; i >= 0; i--)
                command = Commands.literal(each[i]).then(command);
            to.register(forOperators(command));
        });
    }

    private void register(RegisterEvent event) {
        event.register(Registries.BLOCK, to -> blocks.replaceAll((spec, none) -> {
            Block block = Ours.make(spec, properties(spec));
            to.register(id(spec.id()), block);
            return block;
        }));
        event.register(Registries.BLOCK, to -> controllerSpecs.forEach(spec -> {
            BlockBehaviour.Properties of = BlockBehaviour.Properties.of().strength(6).mapColor(MapColor.METAL);
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.BLOCK, id(spec.id())));
            OwnController block = new OwnController(spec, of);
            to.register(id(spec.id()), block);
            controllers.add(block);
        }));
        event.register(Registries.ITEM, to -> controllers.forEach(block -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(block.spec.id()))).useBlockDescriptionPrefix();
            Item item = new BlockItem(block, of);
            to.register(id(block.spec.id()), item);
            tabs.computeIfAbsent(block.spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        event.register(Registries.BLOCK_ENTITY_TYPE, to -> controllers.forEach(block -> {
            BlockEntityType<appeng.blockentity.networking.ControllerBlockEntity>[] type = new BlockEntityType[1];
            //? if >=26.1 {
            /*type[0] = new BlockEntityType<>((pos, state) -> new appeng.blockentity.networking.ControllerBlockEntity(type[0], pos, state), block);
            *///?} else {
            type[0] = BlockEntityType.Builder.of((pos, state) -> new appeng.blockentity.networking.ControllerBlockEntity(type[0], pos, state), block).build(null);
            //?}
            block.made(type[0]);
            to.register(id(block.spec.id()), type[0]);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(type[0], block.asItem());
        }));
        event.register(Registries.STRUCTURE_TYPE, to -> natural.forEach(kind -> to.register(id(kind.spec.id()), kind.type)));
        event.register(Registries.STRUCTURE_PIECE, to -> natural.forEach(kind -> to.register(id(kind.spec.id()), kind.piece)));
        event.register(Registries.CHUNK_GENERATOR, to -> worlds.forEach(own -> to.register(id(own.spec.id()), own.codec)));
        event.register(Registries.ITEM, to -> blocks.forEach((spec, block) -> {
            if (spec.tab() == null)
                return;
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(spec.id()))).useBlockDescriptionPrefix();
            Item item = new BlockItem(block, of);
            to.register(id(spec.id()), item);
            tabs.computeIfAbsent(spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        //? if >=1.21 {
        event.register(appeng.api.stacks.AEKeyType.REGISTRY_KEY, to -> Matter.Kind.all().forEach(kind -> to.register(kind.getId(), kind)));
        //?} else {
        /*event.register(Registries.BLOCK, to -> Matter.Kind.all().forEach(appeng.api.stacks.AEKeyTypes::register));
        *///?}
        event.register(Registries.ITEM, to -> Matter.all().forEach(matter -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(matter.id())));
            to.register(id(matter.id()), matter.drawnAs = new Item(of));
        }));
        event.register(Registries.ITEM, to -> items.forEach(spec -> {
            Item.Properties of = new Item.Properties().stacksTo(spec.stack());
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(spec.id())));
            if (spec.drawnAs() != null) {
                MarkItem mark = new MarkItem(spec.drawnAs(), of);
                to.register(id(spec.id()), mark);
                MarkItem.ALL.add(mark);
                return;
            }
            Item item = spec.cell() != null ? new CellItem(spec.cell(), of) : spec.tool() == null ? new Item(of) : new ToolItem(spec.tool(), of);
            to.register(id(spec.id()), item);
            if (spec.tab() == null)
                return;
            tabs.computeIfAbsent(spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        event.register(Registries.ITEM, to -> armor.forEach(spec -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(spec.id())));
            Item item = new WornItem(spec, of);
            to.register(id(spec.id()), item);
            tabs.computeIfAbsent(spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        event.register(Registries.ITEM, to -> Terminals.all().forEach(spec -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(spec.id())));
            Item item = Terminals.item(spec, of);
            to.register(id(spec.id()), item);
            tabs.computeIfAbsent(spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        event.register(Registries.ITEM, to -> parts.forEach(spec -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            //of.setId(ResourceKey.create(Registries.ITEM, id(spec.id())));
            Item item = new appeng.items.parts.PartItem<>(of, MachinePart.class, part -> new MachinePart(part, spec));
            to.register(id(spec.id()), item);
            PART_ITEMS.add(item);
            tabs.computeIfAbsent(spec.tab(), t -> new ArrayList<>()).add(item);
        }));
        event.register(Registries.BLOCK_ENTITY_TYPE, to -> blocks.forEach((spec, block) -> {
            if (!(block instanceof MachineBlock machine))
                return;
            //? if >=26.1 {
            /*machine.type = new BlockEntityType<>((pos, state) -> new MachineEntity(machine, pos, state), machine);
            *///?} else {
            machine.type = BlockEntityType.Builder.of((pos, state) -> new MachineEntity(machine, pos, state), machine).build(null);
            //?}
            to.register(id(spec.id()), machine.type);
        }));
        event.register(Registries.MENU, to -> {
            to.register(id("machine"), ModernScreens.makeType());
            to.register(id("pattern_terminal"), Terminals.makeMenu());
        });
        event.register(Registries.CREATIVE_MODE_TAB, to -> {
            ResourceKey<CreativeModeTab> before = CreativeModeTabs.COMBAT;
            for (TabSpec tab : tabSpecs) {
                to.register(id(tab.id()), CreativeModeTab.builder().title(Component.translatable("itemGroup." + tab.id())).withTabsBefore(before)
                        .icon(() -> new ItemStack(item(tab.icon()))).displayItems((parameters, out) -> itemsOf(tab).forEach(out::accept)).build());
                before = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id(tab.id()));
            }
        });
    }

    private final List<TabSpec> tabSpecs = new ArrayList<>();

    @Override
    public void tab(TabSpec spec) {
        tabSpecs.add(spec);
    }

    private static Item item(String name) {
        //? if >=26.1 {
        /*return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id(name));
        *///?} else {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id(name));
        //?}
    }

    /** Those it lists, then those that only say they belong there. */
    private List<Item> itemsOf(TabSpec tab) {
        java.util.Set<Item> out = new java.util.LinkedHashSet<>(), listed = new java.util.HashSet<>();
        for (TabSpec each : tabSpecs)
            for (String name : each.items())
                if (item(name) != net.minecraft.world.item.Items.AIR) {
                    listed.add(item(name));
                    if (each == tab)
                        out.add(item(name));
                }
        for (Item each : tabs.getOrDefault(tab.id(), List.of()))
            if (!listed.contains(each))
                out.add(each);
        return List.copyOf(out);
    }

    private static BlockBehaviour.Properties properties(BlockSpec spec) {
        BlockBehaviour.Properties of = BlockBehaviour.Properties.of().strength(spec.hardness(), spec.resistance()).lightLevel(state -> spec.light());
        if (spec.needsTool())
            of.requiresCorrectToolForDrops();
        if (spec.nature().growth() != null)
            of.randomTicks();
        boolean bud = spec.nature().shape() == BlockSpec.Shape.BUD;
        if (spec.nature().clear())
            of.noOcclusion();
        if (spec.nature().shape() == BlockSpec.Shape.GHOST)
            //? if >=26.1 {
            /*of.noCollision();
            *///?} else {
            of.noCollission();
            //?}
        if (spec.nature().shape() == BlockSpec.Shape.CORE || spec.nature().shape() == BlockSpec.Shape.GHOST)      // too small to count as solid by itself, and water washes the others away
            of.forceSolidOn().pushReaction(net.minecraft.world.level.material.PushReaction
                    //? if >=26.4 {
                    /*.IMMOVEABLE);
                    *///?} else {
                    .BLOCK);
                    //?}
        if (spec.nature().fuse() != null)
            of.ignitedByLava();
        if (spec.nature().clear() && !bud)
            of.isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)
                    //? if >=26.4 {
                    /*.isViewBlocking((state, level, pos, box) -> false);
                    *///?} else {
                    .isViewBlocking((state, level, pos) -> false);
                    //?}
        //? if >=26.1
        //of.setId(ResourceKey.create(Registries.BLOCK, id(spec.id())));
        //? if >=26.4 {
        /*of.sound(switch (spec.material()) {
            case METAL -> BlockSoundSets.METAL;
            case STONE -> BlockSoundSets.STONE;
            case GLASS -> BlockSoundSets.GLASS;
            case CRYSTAL -> bud ? BlockSoundSets.AMETHYST_CLUSTER : BlockSoundSets.AMETHYST_BLOCK;
        });
        *///?} else {
        of.sound(switch (spec.material()) {
            case METAL -> SoundType.METAL;
            case STONE -> SoundType.STONE;
            case GLASS -> SoundType.GLASS;
            case CRYSTAL -> bud ? SoundType.AMETHYST_CLUSTER : SoundType.AMETHYST;
        });
        //?}
        return switch (spec.material()) {
            case METAL -> of.mapColor(MapColor.METAL);
            case STONE -> of.mapColor(MapColor.STONE);
            case GLASS -> of.noOcclusion();
            case CRYSTAL -> of.mapColor(MapColor.COLOR_PURPLE);
        };
    }

    //? if >=1.21 {
    private void capabilities(RegisterCapabilitiesEvent event) {
        for (OwnController controller : controllers) {
            event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, controller.type, (entity, none) -> entity);
            //? if >=26.1 {
            /*event.registerBlockEntity(Capabilities.Energy.BLOCK, controller.type, (entity, side) -> entity.getEnergyStorage(side));
            *///?} else {
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, controller.type, (entity, side) -> entity.getEnergyStorage(side));
            //?}
        }
        for (Block block : blocks.values())
            if (block instanceof MachineBlock machine) {
                event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, machine.type, (entity, none) -> entity);
                event.registerBlockEntity(AECapabilities.CRAFTING_MACHINE, machine.type, MachineEntity::handed);
                //? if >=26.1 {
                /*event.registerBlockEntity(Capabilities.Item.BLOCK, machine.type, MachineEntity::items);
                event.registerBlockEntity(Capabilities.Fluid.BLOCK, machine.type, MachineEntity::fluids);
                event.registerBlockEntity(Capabilities.Energy.BLOCK, machine.type, MachineEntity::cables);
                *///?} else {
                event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, machine.type, MachineEntity::items);
                event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, machine.type, MachineEntity::fluids);
                event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, machine.type, MachineEntity::cables);
                //?}
            }
    }
    //?}

    //? if >=26.1 {
    /*private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ModId.ID, path);
    }
    *///?} elif >=1.21 {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ModId.ID, path);
    }
    //?} else {
    /*private static ResourceLocation id(String path) {
        return new ResourceLocation(ModId.ID, path);
    }
    *///?}
}
