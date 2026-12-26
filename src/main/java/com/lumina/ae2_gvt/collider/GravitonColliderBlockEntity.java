package com.lumina.ae2_gvt.collider;

import org.jetbrains.annotations.Nullable;

import com.lumina.ae2_gvt.blockentities.BlockEntities;
import com.lumina.ae2_gvt.graviton.GravitonKey;
import com.lumina.ae2_gvt.recipes.ColliderRecipe;
import com.lumina.ae2_gvt.structure.GravityMachineBlockEntity;
import com.lumina.lmb.assembly.AssemblyRecipe;
import com.lumina.lmb.assembly.Work;

import appeng.api.stacks.GenericStack;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The graviton collider's controller. */
public class GravitonColliderBlockEntity extends GravityMachineBlockEntity {
    /** How long the effects take to start up, and to die down. */
    private static final double START_TICKS = 20;

    private int products;
    private double strength, drawnAt;

    public GravitonColliderBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntities.GRAVITON_COLLIDER.get(), pos, state, GravitonCollider.ID, ColliderRecipes.INSTANCE, 1);
    }

    @Override
    public String connectHint() {
        return "gui.ae2_gvt.collider.connect";
    }

    @Override
    protected @Nullable Run runOf(AssemblyRecipe recipe) {
        ColliderRecipe r = ColliderRecipes.of(recipe);
        return r == null ? null : new Run(r.inputs(), r.results(), r.time(), r.energy());
    }

    @Override
    protected void showWorking(ServerLevel level, BlockState state, boolean working) {
        int now = 0;
        for (Work work : works())
            for (GenericStack made : work.outputs())
                now |= made.what() == GravitonKey.GRAVITON ? ColliderBeams.GRAVITON : made.what() == GravitonKey.ANTIGRAVITON ? ColliderBeams.ANTIGRAVITON : 0;
        if (now != 0 && now != products) {
            products = now;
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
        if (state.getValue(GravitonColliderBlock.WORKING) != working)
            level.setBlock(worldPosition, state.setValue(GravitonColliderBlock.WORKING, working), Block.UPDATE_ALL);
    }

    // ── what clients draw ──

    /** The kinds of graviton in what it makes, or made last, as {@link ColliderBeams} has them. */
    public int products() {
        return products;
    }

    /** On the client: how far the effects have started up, 0 to 1, at that game time. */
    public double strength(double now) {
        double passed = Math.max(0, Math.min(START_TICKS, now - drawnAt)) / START_TICKS;
        drawnAt = now;
        strength = Math.max(0, Math.min(1, strength + (getBlockState().getValue(GravitonColliderBlock.WORKING) ? passed : -passed)));
        return strength;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putInt("products", products);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        products = tag.getInt("products");
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return com.lumina.ae2_gvt.client.renderer.GravitonColliderRenderer.renderBox(this);
    }
}
