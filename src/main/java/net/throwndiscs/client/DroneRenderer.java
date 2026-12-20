package net.throwndiscs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.entity.DroneEntity;

/** Рисует дрон: корпус по курсу, наклон по движению, винты вращаются, пока дроном управляют. */
public class DroneRenderer extends EntityRenderer<DroneEntity> {
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ThrownDiscs.MODID, "textures/entity/drone.png");

    private final ModelPart root;
    private final ModelPart[] props = new ModelPart[DroneModel.PROP_COUNT];

    public DroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.root = context.bakeLayer(DroneModel.LAYER);
        for (int i = 0; i < props.length; i++) {
            props[i] = root.getChild("prop_" + i);
        }
        this.shadowRadius = 0.3F;
    }

    @Override
    public void render(DroneEntity drone, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(0.0, 0.17, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, drone.yRotO, drone.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, drone.leanPitchO, drone.leanPitch)));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, drone.leanRollO, drone.leanRoll)));
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F)); // модель задана "вниз головой" (ось Y вниз), как у ванильных мобов
        pose.scale(0.8F, 0.8F, 0.8F);

        float spin = (float) Math.toRadians(Mth.lerp(partialTick, drone.propSpinO, drone.propSpin));
        for (int i = 0; i < props.length; i++) {
            props[i].yRot = (i % 2 == 0) ? spin : -spin; // соседние винты крутятся в разные стороны
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        root.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(drone, entityYaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(DroneEntity drone) {
        return TEXTURE;
    }
}
