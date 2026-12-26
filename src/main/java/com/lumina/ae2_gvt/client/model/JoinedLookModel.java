package com.lumina.ae2_gvt.client.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.lmb.client.ClientStructures;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * A block as the formed hexagram hub draws it: joined to its neighbours of the same block
 * ({@link ConnectedQuarterModel}, one 17-tile sheet), so the crystal wedges and seams and the machine
 * frames of the floor and ceiling each read as one surface. Only a look - the world holds the real blocks,
 * and those are what it joins to. Model JSON:
 * {"loader": "ae2_gvt:joined_look", "sheet": "ae2_gvt:block/gravity_block_joined", "block": "ae2_gvt:gravity_block"}
 * and, where wanted, "translucent": true, "glows": true (lit whatever the light) and "joins": [other blocks it joins to, such as
 * its own stairs and slab, which this draws too]. The large gravity
 * factory's casing and window are drawn this way all the time, formed or not.
 * (sheets from tools/crystal_joined_textures.py and tools/hub_structure_textures.py).
 */
public final class JoinedLookModel extends ConnectedQuarterModel {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "joined_look");

    private final Set<Block> blocks;
    private final boolean glows;
    private final Map<BlockState, Integer> filled = new ConcurrentHashMap<>();

    private JoinedLookModel(TextureAtlasSprite sheet, Set<Block> blocks, boolean translucent, boolean glows) {
        super(sheet, translucent ? RenderType.translucent() : RenderType.solid(), 1);
        this.blocks = blocks;
        this.glows = glows;
    }

    @Override
    protected boolean connects(BlockAndTintGetter level, BlockPos pos, Direction side) {
        return joins(level, pos) && !joins(level, pos.relative(side));
    }

    /** One of its blocks, or a hatch that has taken the look of one in a formed structure. */
    private boolean joins(BlockAndTintGetter level, BlockPos pos) {
        return blocks.contains(ClientStructures.joinedAs(pos, level.getBlockState(pos)).getBlock());
    }

    @Override
    protected boolean glows() {
        return glows;
    }

    @Override
    protected int filled(BlockState state) {
        if (!(state.getBlock() instanceof SlabBlock) && !(state.getBlock() instanceof StairBlock))
            return super.filled(state);
        return filled.computeIfAbsent(state, s -> {
            int eighths = 0;
            for (AABB box : s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs())
                for (int i = 0; i < 8; i++) {
                    double x = .25 + .5 * (i & 1), y = .25 + .5 * (i >> 1 & 1), z = .25 + .5 * (i >> 2);
                    if (box.contains(x, y, z)) eighths |= eighth(x, y, z);
                }
            return eighths;
        });
    }

    public record Geometry(ResourceLocation sheet, List<ResourceLocation> blocks, boolean translucent, boolean glows) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                               ModelState state, ItemOverrides overrides) {
            return new JoinedLookModel(sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, sheet)),
                    blocks.stream().map(BuiltInRegistries.BLOCK::get).collect(Collectors.toUnmodifiableSet()), translucent, glows);
        }
    }

    public static final IGeometryLoader<Geometry> LOADER = (JsonObject json, JsonDeserializationContext ctx) -> {
        List<ResourceLocation> blocks = new ArrayList<>(List.of(ResourceLocation.parse(json.get("block").getAsString())));
        if (json.has("joins"))
            json.getAsJsonArray("joins").forEach(b -> blocks.add(ResourceLocation.parse(b.getAsString())));
        return new Geometry(ResourceLocation.parse(json.get("sheet").getAsString()), blocks,
                GsonHelper.getAsBoolean(json, "translucent", false), GsonHelper.getAsBoolean(json, "glows", false));
    };
}
