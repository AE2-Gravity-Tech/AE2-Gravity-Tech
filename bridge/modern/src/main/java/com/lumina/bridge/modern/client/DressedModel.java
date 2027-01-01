package com.lumina.bridge.modern.client;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Positions;
import com.lumina.bridge.look.Dress;
import com.lumina.bridge.look.Piece;
import com.lumina.bridge.modern.ModernLooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
//? if >=26.1 {
/*import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.joml.Vector3f;
*///?} else {
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
//?}
//? if >=1.21 && <26.1 {
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
//?}
//? if <1.21 {
/*import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
*///?}
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One of our blocks: as its model says, or in a formed structure as its {@link Dress} does. */
//? if >=26.1 {
/*final class DressedModel implements DynamicBlockStateModel {
    // of the formed states, which are not dressed themselves
    private final Map<BlockState, BlockStateModel> models;
    private final Map<String, Material.Baked> pictures;
    private final BlockStateModel plain;

    private DressedModel(BlockStateModel plain, Map<BlockState, BlockStateModel> models, Map<String, Material.Baked> pictures) {
        this.plain = plain;
        this.models = models;
        this.pictures = pictures;
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<String, Material.Baked> pictures = new HashMap<>();
        for (String picture : ModernLooks.pictures())
            //? if >=26.4 {
            /^pictures.put(picture, event.getMaterialBaker().get(new Material(Identifier.fromNamespaceAndPath(ModId.ID, "block/" + picture)), () -> "formed " + picture));
            ^///?} else {
            pictures.put(picture, new Material.Baked(event.getTextureGetter().apply(Identifier.fromNamespaceAndPath(ModId.ID, "block/" + picture)), false));
            //?}
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        for (BlockState state : ModernLooks.states())
            models.computeIfPresent(state, (s, plain) -> new DressedModel(plain, models, pictures));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        Dress dress = ModernLooks.dress(level, pos, state);
        if (dress == null) {
            plain.collectParts(level, pos, state, random, parts);
            return;
        }
        if (dress.model() != null) {
            BlockState formed = ModernLooks.formed(dress, state);
            models.get(formed).collectParts(level, pos, formed, random, parts);
        }
        for (Dress.Layer layer : dress.layers())
            parts.add(new Part(layer, pictures.get(layer.picture())));
    }

    @Override
    public Material.Baked particleMaterial() {
        return plain.particleMaterial();
    }

    // a formed look may move where the plain one does not
    @Override
    public int materialFlags() {
        return plain.materialFlags() | BakedQuad.FLAG_ANIMATED | BakedQuad.FLAG_TRANSLUCENT;
    }

    private static final class Part implements BlockStateModelPart {
        private final Material.Baked picture;
        private final Map<Direction, List<BakedQuad>> quads = new HashMap<>();
        private final List<BakedQuad> inside;
        private final boolean glass;

        Part(Dress.Layer layer, Material.Baked picture) {
            this.picture = picture;
            BakedQuad.MaterialInfo info = BakedQuad.MaterialInfo.of(picture, layer.glass() ? Transparency.TRANSLUCENT : layer.clear() ? Transparency.TRANSPARENT : Transparency.NONE, -1,
                    //? if >=26.4 {
                    /^null,
                    ^///?} else {
                    true,
                    //?}
                    0, true);
            glass = layer.glass();
            layer.pieces().forEach((face, pieces) -> quads.put(Positions.toMc(face), quads(pieces, info)));
            inside = quads(layer.inside(), info);
        }

        private List<BakedQuad> quads(List<Piece> pieces, BakedQuad.MaterialInfo info) {
            List<BakedQuad> out = new ArrayList<>();
            for (Piece piece : pieces)
                out.add(new BakedQuad(at(piece, 0), at(piece, 1), at(piece, 2), at(piece, 3), uv(piece, 0), uv(piece, 1), uv(piece, 2), uv(piece, 3),
                        Positions.toMc(piece.face()), info));
            return out;
        }

        private static Vector3f at(Piece piece, int corner) {
            return new Vector3f(piece.xyz()[corner * 3], piece.xyz()[corner * 3 + 1], piece.xyz()[corner * 3 + 2]);
        }

        private long uv(Piece piece, int corner) {
            return net.minecraft.client.model.geom.builders.UVPair.pack(picture.sprite().getU(piece.uv()[corner * 2]), picture.sprite().getV(piece.uv()[corner * 2 + 1]));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            return side == null ? inside : quads.getOrDefault(side, List.of());
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public Material.Baked particleMaterial() {
            return picture;
        }

        @Override
        public int materialFlags() {
            return (picture.sprite().contents().isAnimated() ? BakedQuad.FLAG_ANIMATED : 0) | (glass ? BakedQuad.FLAG_TRANSLUCENT : 0);
        }
    }
}
*///?} else {
final class DressedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Dress> DRESS = new ModelProperty<>();
    private static final int WORDS = 8;
    /** 1.20.1 counts a picture in sixteenths. */
    private static final float DEPTH = 16;

    private final Map<String, TextureAtlasSprite> pictures = new java.util.concurrent.ConcurrentHashMap<>();

    private DressedModel(BakedModel plain) {
        super(plain);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : ModernLooks.states())
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (name, plain) -> new DressedModel(plain));
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData out = super.getModelData(level, pos, state, data);
        Dress dress = ModernLooks.dress(level, pos, state);
        return dress == null ? out : out.derive().with(DRESS, dress).build();
    }

    private static BakedModel model(BlockState formed) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(formed);
    }

    private static RenderType type(Dress.Layer layer) {
        return layer.glass() ? RenderType.translucent() : layer.clear() ? RenderType.cutout() : RenderType.solid();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        Dress dress = data.get(DRESS);
        if (dress == null)
            return super.getRenderTypes(state, random, data);
        List<ChunkRenderTypeSet> all = new ArrayList<>();
        if (dress.model() != null) {
            BlockState formed = ModernLooks.formed(dress, state);
            all.add(model(formed).getRenderTypes(formed, random, ModelData.EMPTY));
        }
        for (Dress.Layer layer : dress.layers())
            all.add(ChunkRenderTypeSet.of(type(layer)));
        return ChunkRenderTypeSet.union(all);
    }

    /** No type, as for the cracks of one being mined, asks for all. */
    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        Dress dress = data.get(DRESS);
        if (dress == null || state == null)
            return super.getQuads(state, side, random, data, type);
        List<BakedQuad> out = new ArrayList<>();
        if (dress.model() != null) {
            BlockState formed = ModernLooks.formed(dress, state);
            if (type == null || model(formed).getRenderTypes(formed, random, ModelData.EMPTY).contains(type))
                out.addAll(model(formed).getQuads(formed, side, random, ModelData.EMPTY, type));
        }
        for (Dress.Layer layer : dress.layers())
            if (type == null || type == type(layer))
                for (Piece piece : side == null ? layer.inside() : layer.pieces().getOrDefault(Face.values()[side.ordinal()], List.of()))
                    out.add(quad(piece, Positions.toMc(piece.face()), picture(layer.picture())));
        return out;
    }

    private TextureAtlasSprite picture(String name) {
        return pictures.computeIfAbsent(name, n -> Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                //? if >=1.21 {
                .apply(ResourceLocation.fromNamespaceAndPath(ModId.ID, "block/" + n)));
                //?} else {
                /*.apply(new ResourceLocation(ModId.ID, "block/" + n)));
                *///?}
    }

    private static BakedQuad quad(Piece piece, Direction side, TextureAtlasSprite picture) {
        int[] words = new int[4 * WORDS];
        for (int i = 0; i < 4; i++) {
            int at = i * WORDS;
            for (int k = 0; k < 3; k++)
                words[at + k] = Float.floatToRawIntBits(piece.xyz()[i * 3 + k]);
            words[at + 3] = -1;
            //? if >=1.21 {
            words[at + 4] = Float.floatToRawIntBits(picture.getU(piece.uv()[i * 2]));
            words[at + 5] = Float.floatToRawIntBits(picture.getV(piece.uv()[i * 2 + 1]));
            //?} else {
            /*words[at + 4] = Float.floatToRawIntBits(picture.getU(piece.uv()[i * 2] * DEPTH));
            words[at + 5] = Float.floatToRawIntBits(picture.getV(piece.uv()[i * 2 + 1] * DEPTH));
            *///?}
            words[at + 7] = side.getStepX() * 127 & 0xff | (side.getStepY() * 127 & 0xff) << 8 | (side.getStepZ() * 127 & 0xff) << 16;
        }
        return new BakedQuad(words, -1, side, picture, true);
    }
}
//?}
