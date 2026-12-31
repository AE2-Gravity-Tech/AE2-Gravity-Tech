package com.lumina.bridge.modern;

import appeng.api.integrations.igtooltip.ClientRegistration;
import appeng.api.integrations.igtooltip.CommonRegistration;
import appeng.api.integrations.igtooltip.TooltipProvider;
import net.minecraft.network.chat.Component;

/** What Jade, WTHIT and the like say of our machines, through AE2, which speaks with whichever is there. The game finds it by META-INF/services. */
public final class AboutBlocks implements TooltipProvider {
    private static final String LINES = "lines";

    @Override
    public void registerCommon(CommonRegistration registration) {
        registration.addBlockEntityData(
                //? if >=1.21
                ModernScreens.id("about"),
                MachineEntity.class, (player, entity, tag) -> {
            java.util.List<com.lumina.bridge.content.Text> about = entity.about();
            if (about.isEmpty())
                return;
            net.minecraft.nbt.ListTag lines = new net.minecraft.nbt.ListTag();
            for (com.lumina.bridge.content.Text line : about)
                lines.add(write(ModernPlayer.component(line), entity));
            tag.put(LINES, lines);
        });
    }

    @Override
    public void registerClient(ClientRegistration registration) {
        registration.addBlockEntityBody(MachineEntity.class, MachineBlock.class, ModernScreens.id("about"), (entity, context, tooltip) -> {
            //? if >=26.1 {
            /*for (net.minecraft.nbt.Tag line : context.serverData().getListOrEmpty(LINES))
                tooltip.addLine(net.minecraft.network.chat.ComponentSerialization.CODEC.parse(entity.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), line).result().orElse(Component.empty()));
            *///?} else {
            for (net.minecraft.nbt.Tag line : context.serverData().getList(LINES, net.minecraft.nbt.Tag.TAG_STRING))
                //? if >=1.21 {
                tooltip.addLine(Component.Serializer.fromJson(line.getAsString(), entity.getLevel().registryAccess()));
                //?} else {
                /*tooltip.addLine(Component.Serializer.fromJson(line.getAsString()));
                *///?}
            //?}
        });
    }

    private static net.minecraft.nbt.Tag write(Component line, MachineEntity entity) {
        //? if >=26.1 {
        /*return net.minecraft.network.chat.ComponentSerialization.CODEC.encodeStart(entity.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), line).getOrThrow();
        *///?} elif >=1.21 {
        return net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(line, entity.getLevel().registryAccess()));
        //?} else {
        /*return net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(line));
        *///?}
    }
}
