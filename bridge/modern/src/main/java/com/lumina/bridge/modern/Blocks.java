package com.lumina.bridge.modern;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.content.Registrar;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
//? if >=26.4 {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
*///?} else {
import net.minecraft.world.level.block.SoundType;
//?}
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
    private final Map<BlockSpec, SpecBlock> blocks = new LinkedHashMap<>();
    private final Map<String, List<Item>> tabs = new LinkedHashMap<>();

    Blocks(IEventBus bus) {
        bus.addListener(this::register);
        //? if >=1.21
        bus.addListener(this::capabilities);
    }

    @Override
    public void block(BlockSpec spec) {
        blocks.put(spec, null);
    }

    private void register(RegisterEvent event) {
        event.register(Registries.BLOCK, to -> blocks.replaceAll((spec, none) -> {
            SpecBlock block = SpecBlock.of(spec, properties(spec));
            to.register(id(spec.id()), block);
            return block;
        }));
        event.register(Registries.ITEM, to -> blocks.forEach((spec, block) -> {
            Item.Properties of = new Item.Properties();
            //? if >=26.1
            /*of.setId(ResourceKey.create(Registries.ITEM, id(spec.id()))).useBlockDescriptionPrefix();*/
            Item item = new BlockItem(block, of);
            to.register(id(spec.id()), item);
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
        event.register(Registries.CREATIVE_MODE_TAB, to -> tabs.forEach((tab, items) -> to.register(id(tab), CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + tab)).icon(() -> new ItemStack(items.get(0)))
                .displayItems((parameters, out) -> items.forEach(out::accept)).build())));
    }

    private static BlockBehaviour.Properties properties(BlockSpec spec) {
        BlockBehaviour.Properties of = BlockBehaviour.Properties.of().strength(spec.hardness(), spec.resistance()).lightLevel(state -> spec.light());
        //? if >=26.1
        /*of.setId(ResourceKey.create(Registries.BLOCK, id(spec.id())));*/
        //? if >=26.4 {
        /*of.sound(switch (spec.material()) {
            case METAL -> BlockSoundSets.METAL;
            case STONE -> BlockSoundSets.STONE;
            case GLASS -> BlockSoundSets.GLASS;
        });
        *///?} else {
        of.sound(switch (spec.material()) {
            case METAL -> SoundType.METAL;
            case STONE -> SoundType.STONE;
            case GLASS -> SoundType.GLASS;
        });
        //?}
        return switch (spec.material()) {
            case METAL -> of.mapColor(MapColor.METAL);
            case STONE -> of.mapColor(MapColor.STONE);
            case GLASS -> of.noOcclusion();
        };
    }

    //? if >=1.21 {
    private void capabilities(RegisterCapabilitiesEvent event) {
        for (SpecBlock block : blocks.values())
            if (block instanceof MachineBlock machine) {
                event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, machine.type, (entity, none) -> entity);
                //? if >=26.1 {
                /*event.registerBlockEntity(Capabilities.Item.BLOCK, machine.type, MachineEntity::items);
                *///?} else {
                event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, machine.type, MachineEntity::items);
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
