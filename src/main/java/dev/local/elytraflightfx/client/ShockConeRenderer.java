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











public final class ShockConeRenderer {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/shock_cone.png");

    private static final int RING_SEGMENTS = 16;
    
    private static final double APEX_RADIUS = 1.0D;
    private static final double BACK_RADIUS = 7.0D;
    private static final double LENGTH = 40.0D;
    
    private static final double TIP_OFFSET = 0.2D;
    
    private static final double[][] DIAMONDS = {{7.0D, 2.6D}, {17.0D, 3.6D}, {28.0D, 4.6D}};

    public ShockConeRenderer() {
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        if (!EffectOffsets.visible("airflow")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean edit = EffectEditMode.isActive() && EffectEditMode.isEditing("airflow")
                && EffectEditMode.previewActive();
        if (player == null || mc.level == null || (!edit && !Stage3Sequence.isBurning())) {
            return;
        }

        Vec3 motion = player.getDeltaMovement();
        double speed = motion.length();
        if (!edit && speed < 1.0D) {
            return;
        }

        double sizeScale = EffectOffsets.scale("airflow");
        boolean modelSpace = EffectSpace.active(player);
        Vec3 axis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
        Vec3 origin = modelSpace ? EffectSpace.up().scale(0.35D)
                : EffectAnchor.origin(player, event.getPartialTick(), 0.35D);
        EffectProbe.recordLocal("激波锥", origin);

        
        Vec3 u = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
        if (u.length() < 0.1D) {
            u = axis.cross(modelSpace ? EffectSpace.right() : EffectAnchor.right(player));
        }
        u = u.normalize();
        Vec3 v = axis.cross(u).normalize();

        PoseStack poseStack = event.getPoseStack();
        EffectSpace.push(poseStack, event, player);
        Matrix4f matrix = EffectSpace.matrix(poseStack);
        Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);
        RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

        
        float ease = edit
                ? (0.25F + 0.75F * (float) (0.5D + 0.5D * Math.sin(EffectEditMode.previewPhase("airflow")
                        * Math.PI * 2.0D)))
                : Math.min(1.0F, Math.max(0.0F, Stage3Sequence.burnTicks() / 20.0F));
        int alpha = (int) (52.0F * ease);
        if (alpha > 2) {
            Vec3 tip = origin.add(axis.scale(TIP_OFFSET * sizeScale));
            emitCone(consumer, matrix, camera, tip, axis, u, v, alpha, sizeScale);
        }

        for (int i = 0; i < DIAMONDS.length; i++) {
            double distance = DIAMONDS[i][0] * sizeScale;
            double radius = DIAMONDS[i][1] * sizeScale;
            int ringAlpha = (int) (alpha * (0.85D - i * 0.18D));
            if (ringAlpha <= 2) {
                continue;
            }
            Vec3 centre = origin.add(axis.scale(distance));
            emitRing(consumer, matrix, camera, centre, u, v, radius, ringAlpha);
        }

        mc.renderBuffers().bufferSource().endBatch(renderType);
        EffectSpace.pop(poseStack);
    }

    
    private static void emitCone(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                 Vec3 tip, Vec3 axis, Vec3 u, Vec3 v, int alpha, double sizeScale) {
        Vec3 backCentre = tip.add(axis.scale(LENGTH * sizeScale));

        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a0 = Math.PI * 2.0D * i / RING_SEGMENTS;
            double a1 = Math.PI * 2.0D * (i + 1) / RING_SEGMENTS;

            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));

            Vec3 tip0 = tip.add(d0.scale(APEX_RADIUS * sizeScale));
            Vec3 tip1 = tip.add(d1.scale(APEX_RADIUS * sizeScale));
            Vec3 back0 = backCentre.add(d0.scale(BACK_RADIUS * sizeScale));
            Vec3 back1 = backCentre.add(d1.scale(BACK_RADIUS * sizeScale));

            
            vertex(consumer, matrix, camera, tip0, 0.0F, 0.0F, alpha);
            vertex(consumer, matrix, camera, tip1, 1.0F, 0.0F, alpha);
            vertex(consumer, matrix, camera, back1, 1.0F, 1.0F, alpha);
            vertex(consumer, matrix, camera, back0, 0.0F, 1.0F, alpha);
        }
    }

    
    private static void emitRing(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                 Vec3 centre, Vec3 u, Vec3 v, double radius, int alpha) {
        double inner = radius * 0.72D;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a0 = Math.PI * 2.0D * i / RING_SEGMENTS;
            double a1 = Math.PI * 2.0D * (i + 1) / RING_SEGMENTS;

            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));

            Vec3 in0 = centre.add(d0.scale(inner));
            Vec3 in1 = centre.add(d1.scale(inner));
            Vec3 out0 = centre.add(d0.scale(radius));
            Vec3 out1 = centre.add(d1.scale(radius));

            vertex(consumer, matrix, camera, in0, 0.5F, 0.0F, alpha);
            vertex(consumer, matrix, camera, in1, 0.5F, 0.0F, alpha);
            vertex(consumer, matrix, camera, out1, 1.0F, 1.0F, alpha);
            vertex(consumer, matrix, camera, out0, 0.0F, 1.0F, alpha);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                               Vec3 pos, float u, float v, int alpha) {
        consumer.vertex(matrix,
                        (float) (pos.x - camera.x),
                        (float) (pos.y - camera.y),
                        (float) (pos.z - camera.z))
                .color(255, 246, 236, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
