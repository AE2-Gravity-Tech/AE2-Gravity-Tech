package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.look.Dress;
import com.lumina.bridge.look.Piece;

//? if >=1.8 {
import com.lumina.bridge.Face;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.property.IExtendedBlockState;
//?} else {
/*import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import com.gtnewhorizon.gtnhlib.blockstate.core.BlockState;
import com.gtnewhorizon.gtnhlib.blockstate.registry.BlockPropertyRegistry;
import com.gtnewhorizon.gtnhlib.client.model.BakedModelQuadContext;
import com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelDeserializer.Position;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelRegistry;
import com.gtnewhorizon.gtnhlib.client.model.loading.ResourceLoc;
import com.gtnewhorizon.gtnhlib.client.model.unbaked.JSONModel;
import com.gtnewhorizon.gtnhlib.client.renderer.cel.model.quad.ModelQuad;
import com.gtnewhorizon.gtnhlib.client.renderer.cel.model.quad.ModelQuadView;
import com.gtnewhorizon.gtnhlib.client.renderer.cel.model.quad.properties.ModelQuadFacing;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
*///?}

/** One of our blocks: as its model says, or in a formed structure as its {@link Dress} does. Only on a player's computer. */
//? if >=1.8 {
final class DressedModel extends BakedModelWrapper<IBakedModel> {
    private static final int WORDS = 7, DEPTH = 16, BRIGHTEST = 15 << 4;

    DressedModel(IBakedModel plain) {
        super(plain);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long random) {
        Dress dress = state instanceof IExtendedBlockState extended ? extended.getValue(SpecBlock.DRESS) : null;
        if (dress == null)
            return lit(originalModel.getQuads(state, side, random));
        List<BakedQuad> out = new ArrayList<>();
        if (dress.model() != null) {
            IBlockState formed = (dress.own() ? ((IExtendedBlockState) state).getClean() : Blocks.named(dress.model()).getDefaultState()).withProperty(SpecBlock.FORMED, true);
            out.addAll(Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(formed).getQuads(formed, side, random));
        }
        for (Dress.Layer layer : dress.layers())
            for (Piece piece : side == null ? layer.inside() : layer.pieces().getOrDefault(Face.values()[side.ordinal()], List.of()))
                    out.add(quad(piece, com.lumina.bridge.Positions.toMc(piece.face()), Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(ModId.ID + ":block/" + layer.picture()), LegacyLooks.width(layer)));
        return out;
    }

    /** What has no shade shines: the newer versions' models say how much, and this game's can only leave the shade away. */
    private static List<BakedQuad> lit(List<BakedQuad> quads) {
        if (quads.stream().allMatch(BakedQuad::shouldApplyDiffuseLighting))
            return quads;
        List<BakedQuad> out = new ArrayList<>();
        for (BakedQuad quad : quads) {
            if (quad.shouldApplyDiffuseLighting() || quad.getFormat() != DefaultVertexFormats.ITEM) {
                out.add(quad);
                continue;
            }
            int[] words = quad.getVertexData().clone();
            for (int i = 0; i < 4; i++)
                words[i * WORDS + 6] = BRIGHTEST << 16 | BRIGHTEST;       // the light, where the other form has the way it looks
            out.add(new BakedQuad(words, quad.getTintIndex(), quad.getFace(), quad.getSprite(), false, DefaultVertexFormats.BLOCK));
        }
        return out;
    }

    private static BakedQuad quad(Piece piece, EnumFacing side, TextureAtlasSprite picture, float width) {
        int[] words = new int[4 * WORDS];
        for (int i = 0; i < 4; i++) {
            int at = i * WORDS;
            for (int k = 0; k < 3; k++)
                words[at + k] = Float.floatToRawIntBits(piece.xyz()[i * 3 + k]);
            words[at + 3] = -1;
            words[at + 4] = Float.floatToRawIntBits(picture.getInterpolatedU(piece.uv()[i * 2] * width * DEPTH));
            words[at + 5] = Float.floatToRawIntBits(picture.getInterpolatedV(piece.uv()[i * 2 + 1] * DEPTH));
            words[at + 6] = side.getXOffset() * 127 & 0xff | (side.getYOffset() * 127 & 0xff) << 8 | (side.getZOffset() * 127 & 0xff) << 16;
        }
        return new BakedQuad(words, -1, side, picture, true, DefaultVertexFormats.ITEM);
    }

    @Override
    public ItemOverrideList getOverrides() {
        return originalModel.getOverrides();
    }
}
//?} else {
/*final class DressedModel implements BakedModel {
    private static final int DEPTH = 16;
    private static final Map<String, IIcon> PICTURES = new HashMap<>();

    private final BakedModel plain;
    private final @Nullable BakedModel formed;
    private final Map<ModelQuadFacing, List<ModelQuadView>> layers = new EnumMap<>(ModelQuadFacing.class);

    private DressedModel(BakedModel plain, @Nullable BakedModel formed, Dress dress) {
        this.plain = plain;
        this.formed = formed;
        for (Dress.Layer layer : dress.layers()) {
            IIcon picture = PICTURES.get(layer.picture());
            for (Piece piece : layer.inside())
                layers.computeIfAbsent(ModelQuadFacing.UNASSIGNED, s -> new ArrayList<>())
                        .add(quad(piece, ModelQuadFacing.fromForgeDir(ForgeDirection.VALID_DIRECTIONS[piece.face().ordinal()]), picture, LegacyLooks.width(layer)));
            layer.pieces().forEach((face, pieces) -> {
                ModelQuadFacing side = ModelQuadFacing.fromForgeDir(ForgeDirection.VALID_DIRECTIONS[face.ordinal()]);
                for (Piece piece : pieces)
                    layers.computeIfAbsent(side, s -> new ArrayList<>()).add(quad(piece, side, picture, LegacyLooks.width(layer)));
            });
        }
    }

    // with the blocks' own pictures, each time they are put together
    static void pictures(BlockSpec spec, IIconRegister register) {
        if (spec.joined() != null)
            PICTURES.put(spec.joined().picture(), register.registerIcon(ModId.ID + ":" + spec.joined().picture()));
        if (spec.over() != null)
            PICTURES.put(spec.over(), register.registerIcon(ModId.ID + ":" + spec.over()));
    }

    static BakedModel of(net.minecraft.block.Block block, BakedModelQuadContext context) {
        BakedModel plain = ModelRegistry.getBakedModel(context.getBlockState());
        if (context instanceof BakedModelQuadContext.Item)
            return block instanceof SpecBlock ours && ours.isBud() ? plain : Held.of(block);        // a crystal's is a FlatItem
        Dress dress = context instanceof BakedModelQuadContext.World in ? LegacyLooks.dress(in.getWorld(), in.getX(), in.getY(), in.getZ(), block) : null;
        if (dress == null)
            return plain;
        BakedModel formed = null;
        if (dress.model() != null) {
            BlockState state = dress.own() ? context.getBlockState().clone() : BlockPropertyRegistry.getBlockState(new ItemStack(Blocks.named(dress.model())));
            state.setPropertyValue("formed", "true");
            formed = ModelRegistry.getBakedModel(state);
        }
        return new DressedModel(plain, formed, dress);
    }

    @Override
    public List<ModelQuadView> getQuads(BakedModelQuadContext context) {
        List<ModelQuadView> on = layers.getOrDefault(context.getQuadFacing(), Collections.emptyList());
        if (formed == null)
            return on;
        List<ModelQuadView> out = new ArrayList<>(formed.getQuads(context));
        out.addAll(on);
        return out;
    }

    @Override
    public Position.ModelDisplay getDisplay(Position position, BakedModelQuadContext context) {
        return plain.getDisplay(position, context);
    }

    @Override
    public IIcon getParticle(BakedModelQuadContext context) {
        return plain.getParticle(context);
    }

    private static ModelQuad quad(Piece piece, ModelQuadFacing side, IIcon picture, float width) {
        ModelQuad quad = new ModelQuad();
        quad.setSprite(picture);
        quad.setColorIndex(-1);
        quad.setDirectionalShading(true);
        quad.setHasAmbientOcclusion(true);
        quad.setLightFace(side);
        for (int i = 0; i < 4; i++) {
            quad.setX(i, piece.xyz()[i * 3]);
            quad.setY(i, piece.xyz()[i * 3 + 1]);
            quad.setZ(i, piece.xyz()[i * 3 + 2]);
            quad.setColor(i, -1);
            quad.setTexU(i, picture.getInterpolatedU(piece.uv()[i * 2] * width * DEPTH));
            quad.setTexV(i, picture.getInterpolatedV(piece.uv()[i * 2 + 1] * DEPTH));
        }
        return quad;
    }

    // as an item: from the item's own file, which GTNHLib passes over for the block's. In a slot it would also
    // show the back, a quarter turn from where the newer versions have it: so the model is turned, for its shades
    // to turn with it, and the other ways to hold it turn back
    private static final class Held implements BakedModel {
        private static final int QUARTER = 90;
        private static final Map<net.minecraft.block.Block, Held> ALL = new HashMap<>();

        private final JSONModel from;
        private final BakedModel plain;
        private final Map<ModelQuadFacing, List<ModelQuadView>> turned = new EnumMap<>(ModelQuadFacing.class);

        private Held(JSONModel from) {
            this.from = from;
            plain = from.bake();
        }

        static Held of(net.minecraft.block.Block block) {
            JSONModel from = ModelRegistry.getJSONModel(new ResourceLoc.ModelLoc(ModId.ID, "item/" + Ours.of(block).id()));
            Held held = ALL.get(block);
            if (held == null || held.from != from)      // another one each time the pictures are read again
                ALL.put(block, held = new Held(from));
            return held;
        }

        @Override
        public List<ModelQuadView> getQuads(BakedModelQuadContext context) {
            List<ModelQuadView> out = turned.get(context.getQuadFacing());
            if (out == null) {
                out = new ArrayList<>();
                for (ModelQuadView quad : plain.getQuads(context))
                    out.add(turned(quad));
                turned.put(context.getQuadFacing(), out);
            }
            return out;
        }

        // north to the east
        private static ModelQuadView turned(ModelQuadView quad) {
            ModelQuad out = new ModelQuad(quad);
            for (int i = 0; i < 4; i++) {
                out.setX(i, 1 - quad.getZ(i));
                out.setZ(i, quad.getX(i));
            }
            return out;
        }

        @Override
        public Position.ModelDisplay getDisplay(Position position, BakedModelQuadContext context) {
            Position.ModelDisplay display = plain.getDisplay(position, context);
            if (position == Position.GUI)
                return display;
            org.joml.Vector3f turn = new org.joml.Vector3f(display.rotation());
            turn.y += QUARTER;
            return new Position.ModelDisplay(turn, display.translation(), display.scale());
        }

        @Override
        public IIcon getParticle(BakedModelQuadContext context) {
            return plain.getParticle(context);
        }
    }
}
*///?}
