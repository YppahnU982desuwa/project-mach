package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;








public final class ExhaustPlumeRenderer {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/plume.png");

    private static final double LENGTH_STAGE1 = 6.0D;
    private static final double LENGTH_STAGE2 = 9.5D;
    private static final double RADIUS_STAGE1 = 0.30D;
    private static final double RADIUS_STAGE2 = 0.42D;
    private static final double HEIGHT = 0.30D;

    public ExhaustPlumeRenderer() {
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !DabrBoost.isActive()) {
            return;
        }

        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (speed < 0.15D) {
            return;
        }

        int stage = DabrBoost.getStage();
        boolean stage2 = stage >= DabrBoost.STAGE2;
        double length = stage2 ? LENGTH_STAGE2 : LENGTH_STAGE1;
        double radius = stage2 ? RADIUS_STAGE2 : RADIUS_STAGE1;

        
        
        boolean modelSpace = EffectSpace.active(player);
        Vec3 axis = modelSpace ? EffectSpace.axis() : motion.normalize();
        Vec3 up = modelSpace ? EffectSpace.up() : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 origin = modelSpace ? up.scale(HEIGHT)
                : player.getPosition(event.getPartialTick()).add(0.0D, HEIGHT, 0.0D);
        
        Vec3 start = origin.subtract(axis.scale(0.35D));
        EffectProbe.recordLocal("尾焰", start);

        
        Vec3 u = axis.cross(up);
        if (u.length() < 0.1D) {
            u = axis.cross(modelSpace ? EffectSpace.right() : new Vec3(1.0D, 0.0D, 0.0D));
        }
        u = u.normalize();
        Vec3 v = axis.cross(u).normalize();

        PoseStack poseStack = event.getPoseStack();
        EffectSpace.push(poseStack, event, player);
        Matrix4f matrix = EffectSpace.matrix(poseStack);
        Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
        RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

        
        for (int i = 0; i < 3; i++) {
            double angle = Math.PI / 3.0D * i;
            Vec3 lateral = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            emitPlane(consumer, matrix, camera, start, axis, lateral, length, radius);
        }

        mc.renderBuffers().bufferSource().endBatch(renderType);
        EffectSpace.pop(poseStack);
    }

    private static void emitPlane(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                  Vec3 start, Vec3 axis, Vec3 lateral,
                                  double length, double radius) {
        Vec3 end = start.add(axis.scale(length));
        Vec3 s1 = start.add(lateral.scale(radius));
        Vec3 s2 = start.subtract(lateral.scale(radius));

        quad(consumer, matrix, camera,
                s1, s2, end, end,
                0.0F, 1.0F, 0.0F, 1.0F);
    }

    
    private static void quad(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                             Vec3 s1, Vec3 s2, Vec3 e1, Vec3 e2,
                             float u, float v0, float u1, float v1) {
        vertex(consumer, matrix, camera, s1, u, 1.0F - v0);
        vertex(consumer, matrix, camera, s2, u1, 1.0F - v0);
        vertex(consumer, matrix, camera, e2, u1, 1.0F - v1);
        vertex(consumer, matrix, camera, e1, u, 1.0F - v1);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                               Vec3 pos, float u, float v) {
        consumer.vertex(matrix,
                        (float) (pos.x - camera.x),
                        (float) (pos.y - camera.y),
                        (float) (pos.z - camera.z))
                .color(255, 255, 255, 235)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
