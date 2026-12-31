package com.lumina.bridge.modern.client;

import com.lumina.bridge.ModId;
import com.lumina.bridge.content.Wear;
import com.lumina.bridge.look.Worn;
import com.lumina.bridge.modern.WornItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector4f;
//? if >=26.1 {
/*import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
*///?} elif >=1.21 {
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
//?} else {
/*import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
*///?}

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Armour of ours on a body: the game's own body, whose parts have our faces. */
public final class WornLook implements IClientItemExtensions {
    private static final int BRIGHT = 0xF000F0;
    private final WornItem item;
    private HumanoidModel<?> made;

    private WornLook(WornItem item) {
        this.item = item;
    }

    public static IClientItemExtensions of(WornItem item) {
        return new WornLook(item);
    }

    private HumanoidModel<?> model() {
        if (made == null)
            made = build();
        return made;
    }

    //? if >=26.1 {
    /*@Override
    public Model<?> getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
        return model();
    }

    @Override
    public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer, Identifier usual) {
        return item.picture();
    }

    private HumanoidModel<?> build() {
        return new HumanoidModel<HumanoidRenderState>(body());
    }
    *///?} else {
    @Override
    public HumanoidModel<?> getHumanoidArmorModel(LivingEntity who, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        return model();
    }

    private HumanoidModel<?> build() {
        return new HumanoidModel<LivingEntity>(body());
    }
    //?}

    // ── the body ──

    private ModelPart body() {
        Map<Worn.Part, List<Worn.Face>> faces = Worn.of("assets/" + ModId.ID + "/worn/" + item.spec.model() + ".txt", item.spec.piece());
        Map<String, ModelPart> parts = new HashMap<>();
        ModelPart hat = new ModelPart(List.of(), Map.of());
        parts.put("head", part(faces, Worn.Part.HEAD, 0, 0, Map.of("hat", hat)));
        parts.put("hat", hat);
        parts.put("body", part(faces, Worn.Part.BODY, 0, 0, Map.of()));
        parts.put("right_arm", part(faces, Worn.Part.RIGHT_ARM, -5, 2, Map.of()));
        parts.put("left_arm", part(faces, Worn.Part.LEFT_ARM, 5, 2, Map.of()));
        parts.put("right_leg", part(faces, Worn.Part.RIGHT_LEG, -1.9f, 12, Map.of()));
        parts.put("left_leg", part(faces, Worn.Part.LEFT_LEG, 1.9f, 12, Map.of()));
        return new ModelPart(List.of(), parts);
    }

    private static ModelPart part(Map<Worn.Part, List<Worn.Face>> faces, Worn.Part of, float x, float y, Map<String, ModelPart> in) {
        List<Worn.Face> own = faces.getOrDefault(of, List.of());
        ModelPart part = new ModelPart(own.isEmpty() ? List.of() : List.of(new Faces(own)), in);
        PartPose at = PartPose.offset(x, y, 0);
        part.setInitialPose(at);
        part.loadPose(at);
        return part;
    }

    private static final class Faces extends ModelPart.Cube {
        private final List<Worn.Face> faces;

        Faces(List<Worn.Face> faces) {
            super(0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0, false, 64, 64, Set.of());
            this.faces = faces;
        }

        //? if >=1.21 {
        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer to, int light, int overlay, int colour) {
            draw(pose, to, light, overlay, 0, 0);
            draw(pose, to, BRIGHT, overlay, 0.5f, Worn.OVER);
        }
        //?} else {
        /*@Override
        public void compile(PoseStack.Pose pose, VertexConsumer to, int light, int overlay, float red, float green, float blue, float alpha) {
            draw(pose, to, light, overlay, 0, 0);
            draw(pose, to, BRIGHT, overlay, 0.5f, Worn.OVER);
        }
        *///?}

        private void draw(PoseStack.Pose pose, VertexConsumer to, int light, int overlay, float u, float over) {
            int picture = Worn.picture();
            Vector4f at = new Vector4f();
            Vector3f normal = new Vector3f();
            for (Worn.Face face : faces) {
                pose.normal().transform(normal.set(face.nx(), face.ny(), face.nz()));
                float[] a = face.at();
                for (int i = 0; i < a.length; i += 5) {
                    pose.pose().transform(at.set((a[i] + face.nx() * over) / 16, (a[i + 1] + face.ny() * over) / 16, (a[i + 2] + face.nz() * over) / 16, 1));
                    //? if >=1.21 {
                    to.addVertex(at.x, at.y, at.z, -1, u + a[i + 3] / 2, Worn.v(a[i + 4], picture), overlay, light, normal.x, normal.y, normal.z);
                    //?} else {
                    /*to.vertex(at.x, at.y, at.z, 1, 1, 1, 1, u + a[i + 3] / 2, Worn.v(a[i + 4], picture), overlay, light, normal.x, normal.y, normal.z);
                    *///?}
                }
            }
        }
    }
}
