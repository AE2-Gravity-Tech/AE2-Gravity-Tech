package com.lumina.bridge.modern;

import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.Nbt;
import com.lumina.bridge.effect.EffectSpec;
import com.lumina.bridge.look.Dress;
import com.lumina.bridge.look.Looks;
import com.lumina.bridge.modern.client.ClientEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
//? if >=1.21
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** How our blocks look while their structure is formed: what the server tells of it, and who draws it. */
public final class ModernLooks {
    static final Dress.Room ROOM = new Dress.Room();

    private ModernLooks() {
    }

    static void send(ServerPlayer player, Told packet) {
        if (!(player instanceof GuiFakePlayer))
            ModernScreens.send(player, packet);
    }

    // ── for the models ──

    public static List<String> pictures() {
        return ROOM.pictures();
    }

    private static @Nullable String id(Block block) {
        BlockSpec spec = Ours.of(block);
        return spec == null ? null : ModId.ID + ":" + spec.id();
    }

    /** Null when the block there looks as it is. Any thread. */
    public static @Nullable Dress dress(BlockGetter level, BlockPos pos, BlockState state) {
        String id = id(state.getBlock());
        return id == null ? null : ROOM.of(id, pos.getX(), pos.getY(), pos.getZ(), new Dress.Blocks() {
            @Override
            public @Nullable String at(int x, int y, int z) {
                return id(level.getBlockState(new BlockPos(x, y, z)).getBlock());
            }

            @Override
            public int eighths(int x, int y, int z) {
                return Ours.eighths(level.getBlockState(new BlockPos(x, y, z)));
            }
        });
    }

    /** The state whose model a dress begins with. */
    public static BlockState formed(Dress dress, BlockState placed) {
        return (dress.own() ? placed : Blocks.named(dress.model()).defaultBlockState()).setValue(SpecBlock.FORMED, true);
    }

    /** Machines that draw something round them, by the type of their block entity. */
    public static Map<BlockEntityType<MachineEntity>, EffectSpec> effects() {
        Map<BlockEntityType<MachineEntity>, EffectSpec> out = new LinkedHashMap<>();
        for (Block block : Blocks.all())
            if (block instanceof MachineBlock machine && machine.spec.effect() != null)
                out.put(machine.type, machine.spec.effect());
        return out;
    }

    /** Those that have a look for where the level draws none. */
    public static Map<BlockEntityType<MachineEntity>, java.util.function.Consumer<com.lumina.bridge.effect.Brush>> stills() {
        Map<BlockEntityType<MachineEntity>, java.util.function.Consumer<com.lumina.bridge.effect.Brush>> out = new LinkedHashMap<>();
        for (Block block : Blocks.all())
            if (block instanceof MachineBlock machine && com.lumina.bridge.look.Stills.ALL.containsKey(machine.spec.id()))
                out.put(machine.type, com.lumina.bridge.look.Stills.ALL.get(machine.spec.id()));
        return out;
    }

    /** As they are in the world. */
    public static List<BlockState> states() {
        List<BlockState> out = new ArrayList<>();
        for (Block block : Blocks.all())
            for (BlockState state : block.getStateDefinition().getPossibleStates())
                if (!state.hasProperty(SpecBlock.FORMED) || !state.getValue(SpecBlock.FORMED))
                    out.add(state);
        return out;
    }

    // ── for the scenes ──

    /** No lines round it when it is pointed at: what bends the picture would bend them. */
    public static boolean isUnmarked(BlockState state) {
        BlockSpec spec = Ours.of(state.getBlock());
        return spec != null && spec.nature().shape() == BlockSpec.Shape.CORE;
    }

    /** The mod's scenes, and its worlds with a sky of their own. */
    public static final List<com.lumina.bridge.effect.SceneSpec> SCENES = new ArrayList<>();
    public static final Map<String, com.lumina.bridge.effect.SceneSpec> SKIES = new LinkedHashMap<>();
    /** On the player's computer: our machines there are, by the names of their blocks. */
    static final Map<String, java.util.Set<MachineEntity>> SEEN = new java.util.concurrent.ConcurrentHashMap<>();
    /** What {@link #SCENES} are told, in the way of how a structure looks. */
    static final String SCENE = "scene";

    public static List<Pos> seen(net.minecraft.world.level.Level level, String id) {
        List<Pos> out = new ArrayList<>();
        for (MachineEntity each : SEEN.getOrDefault(id, java.util.Set.of()))
            if (each.getLevel() == level && !each.isRemoved())
                out.add(each.pos());
        return out;
    }

    /** All our machines. */
    public static List<Pos> seen(net.minecraft.world.level.Level level) {
        List<Pos> out = new ArrayList<>();
        SEEN.keySet().forEach(id -> out.addAll(seen(level, id)));
        return out;
    }

    /** From the server: how a structure looks from now on, or, without a place, that there is none yet in this world. */
    record Told(@Nullable Pos at, @Nullable Data shown)
            //? if >=1.21
            implements CustomPacketPayload
    {
        static final Told NONE = new Told(null, null);

        void write(FriendlyByteBuf buf) {
            buf.writeBoolean(at != null);
            if (at == null)
                return;
            buf.writeLong(at.packed());
            buf.writeBoolean(shown != null);
            if (shown != null)
                buf.writeNbt(Nbt.toNbt(shown));
        }

        static Told read(FriendlyByteBuf buf) {
            return buf.readBoolean() ? new Told(new Pos(buf.readLong()), buf.readBoolean() ? Nbt.fromNbt(ModernScreens.readNbt(buf)) : null) : NONE;
        }

        /** On the player's computer. */
        void arrived() {
            if (shown != null && shown.contains("synced")) {
                com.lumina.bridge.recipe.Synced.told(shown.getData("synced"));
                return;
            }
            if (shown != null && shown.contains(ExactAmounts.EXACT)) {
                ExactAmounts.arrived(shown);
                return;
            }
            if (shown != null && shown.contains(SCENE)) {
                ClientEntry.told(at, shown.getData(SCENE));
                return;
            }
            Looks looks = ROOM.looks();
            if (looks == null)
                return;
            if (at == null) {
                looks.cleared();
                return;
            }
            int[] corners = looks.changed(at, shown);
            if (corners != null)
                ClientEntry.redraw(corners);
        }

        //? if >=1.21 {
        static final Type<Told> TYPE = new Type<>(ModernScreens.id("told"));

        @Override
        public Type<Told> type() {
            return TYPE;
        }
        //?}
    }
}
