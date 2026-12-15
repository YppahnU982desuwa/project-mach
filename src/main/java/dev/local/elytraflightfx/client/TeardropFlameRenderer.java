package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;










public final class TeardropFlameRenderer {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/flame_flipbook60.png");

    private static final int ATLAS_COLS = 10;
    private static final int ATLAS_ROWS = 6;
    private static final int FRAME_COUNT = 60;
    
    private static final int TICKS_PER_FRAME = 1;

    private static final int RING_SEGMENTS = 18;
    private static final int AXIAL_STEPS = 30;
    
    private static final double MAX_RADIUS = 2.6D;
    private static final double LENGTH = 15.0D;
    private static final double NOSE_OFFSET = 1.0D;
    private static final double HEIGHT = 0.35D;
    
    private static final double UV_WRAP = 2.0D;

    private static float fade;
    
    private static Vec3 smoothAxis;
    
    private static final float FADE_IN_STEP = 0.0055F;
    private static final float FADE_OUT_STEP = 0.020F;
    private static final double AXIS_SMOOTHING = 0.09D;

    public TeardropFlameRenderer() {
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }

        boolean wanted = Stage3Sequence.isBurning() && player.getDeltaMovement().length() > 1.0D;
        if (wanted) {
            fade = Math.min(1.0F, fade + FADE_IN_STEP);
        } else {
            fade = Math.max(0.0F, fade - FADE_OUT_STEP);
        }
        if (fade <= 0.01F) {
            return;
        }

        boolean modelSpace = EffectSpace.active(player);
        Vec3 motion = player.getDeltaMovement();
        Vec3 rawAxis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
        
        
        if (modelSpace) {
            smoothAxis = rawAxis;
        } else if (smoothAxis == null) {
            smoothAxis = rawAxis;
        } else {
            smoothAxis = smoothAxis.scale(1.0D - AXIS_SMOOTHING).add(rawAxis.scale(AXIS_SMOOTHING));
            smoothAxis = smoothAxis.length() < 1.0E-4D ? rawAxis : smoothAxis.normalize();
        }
        Vec3 axis = smoothAxis;
        Vec3 origin = modelSpace ? EffectSpace.up().scale(HEIGHT)
                : EffectAnchor.origin(player, event.getPartialTick(), HEIGHT);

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

        double time = mc.level.getGameTime() + event.getPartialTick();
        int frame = (int) ((time / TICKS_PER_FRAME) % FRAME_COUNT);
        int frameCol = frame % ATLAS_COLS;
        int frameRow = frame / ATLAS_COLS;

        double breath = 1.0D + 0.05D * Math.sin(time * 0.07D);
        Vec3 nose = origin.add(axis.scale(-NOSE_OFFSET));
        EffectProbe.recordLocal("泪滴", nose);

        emitShell(consumer, matrix, camera, nose, axis, u, v, fade, breath, frameCol, frameRow);

        mc.renderBuffers().bufferSource().endBatch(renderType);
        EffectSpace.pop(poseStack);
    }

    private static void emitShell(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                  Vec3 nose, Vec3 axis, Vec3 u, Vec3 v,
                                  float fade, double breath, int frameCol, int frameRow) {
        for (int step = 0; step < AXIAL_STEPS; step++) {
            double t0 = (double) step / AXIAL_STEPS;
            double t1 = (double) (step + 1) / AXIAL_STEPS;

            double r0 = profile(t0) * MAX_RADIUS * breath;
            double r1 = profile(t1) * MAX_RADIUS * breath;
            Vec3 c0 = nose.add(axis.scale(LENGTH * t0));
            Vec3 c1 = nose.add(axis.scale(LENGTH * t1));

            int a0 = alphaAt(t0, fade);
            int a1 = alphaAt(t1, fade);
            if (a0 <= 2 && a1 <= 2) {
                continue;
            }

            for (int i = 0; i < RING_SEGMENTS; i++) {
                double ang0 = Math.PI * 2.0D * i / RING_SEGMENTS;
                double ang1 = Math.PI * 2.0D * (i + 1) / RING_SEGMENTS;

                Vec3 d0 = u.scale(Math.cos(ang0)).add(v.scale(Math.sin(ang0)));
                Vec3 d1 = u.scale(Math.cos(ang1)).add(v.scale(Math.sin(ang1)));

                Vec3 p00 = c0.add(d0.scale(r0));
                Vec3 p01 = c0.add(d1.scale(r0));
                Vec3 p10 = c1.add(d0.scale(r1));
                Vec3 p11 = c1.add(d1.scale(r1));

                
                float u0 = atlasU(frameCol, (float) (i / (double) RING_SEGMENTS * UV_WRAP));
                float u1 = atlasU(frameCol, (float) ((i + 1) / (double) RING_SEGMENTS * UV_WRAP));
                float v0 = atlasV(frameRow, (float) t0);
                float v1 = atlasV(frameRow, (float) t1);

                vertex(consumer, matrix, camera, p00, u0, v0, a0);
                vertex(consumer, matrix, camera, p01, u1, v0, a0);
                vertex(consumer, matrix, camera, p11, u1, v1, a1);
                vertex(consumer, matrix, camera, p10, u0, v1, a1);
            }
        }
    }

    
    private static double profile(double t) {
        if (t <= 0.0D || t >= 1.0D) {
            return 0.0D;
        }
        double head = Math.sin(Math.PI * Math.pow(t, 0.72D));
        double tail = Math.pow(1.0D - t, 0.45D);
        return Math.max(0.0D, head * tail);
    }

    private static int alphaAt(double t, float fade) {
        
        double body = Mth.clamp(Math.sin(Math.PI * Math.pow(t, 0.85D)), 0.0D, 1.0D);
        double shape = 0.35D + 0.65D * body;
        return (int) (205.0D * shape * fade);
    }

    private static float atlasU(int frameCol, float wrapped) {
        float local = wrapped - (float) Math.floor(wrapped);
        return (frameCol + Mth.clamp(local, 0.002F, 0.998F)) / ATLAS_COLS;
    }

    private static float atlasV(int frameRow, float v) {
        return (frameRow + Mth.clamp(v, 0.002F, 0.998F)) / ATLAS_ROWS;
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 pos,
                               float u, float v, int alpha) {
        consumer.vertex(matrix,
                        (float) (pos.x - camera.x),
                        (float) (pos.y - camera.y),
                        (float) (pos.z - camera.z))
                .color(255, 255, 255, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
