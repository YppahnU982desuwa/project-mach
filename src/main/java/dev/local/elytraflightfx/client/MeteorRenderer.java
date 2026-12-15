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








public final class MeteorRenderer {

    private static final ResourceLocation HEAD_TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/flame_flipbook60.png");
    private static final ResourceLocation TAIL_TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/meteor_tail.png");

    private static final int ATLAS_COLS = 10;
    private static final int ATLAS_ROWS = 6;
    private static final int FRAME_COUNT = 60;

    
    private static final double HEAD_SIZE = 3.4D;
    
    private static final double TAIL_LENGTH = 26.0D;
    private static final double TAIL_WIDTH_HEAD = 2.8D;
    private static final double TAIL_WIDTH_END = 0.5D;
    private static final double HEIGHT = 0.35D;

    private static float fade;

    public MeteorRenderer() {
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
        fade += ((wanted ? 1.0F : 0.0F) - fade) * 0.0042F;
        if (fade <= 0.01F) {
            return;
        }

        boolean modelSpace = EffectSpace.active(player);
        Vec3 motion = player.getDeltaMovement();
        Vec3 axis = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
        Vec3 origin = modelSpace ? EffectSpace.up().scale(HEIGHT)
                : EffectAnchor.origin(player, event.getPartialTick(), HEIGHT);
        EffectProbe.recordLocal("流星", origin);

        PoseStack poseStack = event.getPoseStack();
        EffectSpace.push(poseStack, event, player);
        Matrix4f matrix = EffectSpace.matrix(poseStack);
        Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);

        
        Vec3 toCamera = (modelSpace ? EffectSpace.cameraInLocal(event, player) : camera).subtract(origin);
        Vec3 widthAxis = axis.cross(toCamera);
        if (widthAxis.length() < 1.0E-4D) {
            widthAxis = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
        }
        widthAxis = widthAxis.normalize();

        double time = mc.level.getGameTime() + event.getPartialTick();
        int frame = (int) (time % FRAME_COUNT);
        int frameCol = frame % ATLAS_COLS;
        int frameRow = frame / ATLAS_COLS;

        
        VertexConsumer tail = mc.renderBuffers().bufferSource().getBuffer(
                RenderType.entityTranslucentEmissive(TAIL_TEXTURE, false));
        emitTail(tail, matrix, camera, origin, axis, widthAxis, time, fade);
        mc.renderBuffers().bufferSource().endBatch(RenderType.entityTranslucentEmissive(TAIL_TEXTURE, false));

        VertexConsumer head = mc.renderBuffers().bufferSource().getBuffer(
                RenderType.entityTranslucentEmissive(HEAD_TEXTURE, false));
        emitHead(head, matrix, camera, origin, axis, widthAxis, frameCol, frameRow, fade);
        mc.renderBuffers().bufferSource().endBatch(RenderType.entityTranslucentEmissive(HEAD_TEXTURE, false));
        EffectSpace.pop(poseStack);
    }

    private static void emitTail(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                 Vec3 origin, Vec3 axis, Vec3 widthAxis, double time, float fade) {
        Vec3 end = origin.subtract(axis.scale(TAIL_LENGTH));
        Vec3 startLeft = origin.subtract(widthAxis.scale(TAIL_WIDTH_HEAD * 0.5D));
        Vec3 startRight = origin.add(widthAxis.scale(TAIL_WIDTH_HEAD * 0.5D));
        Vec3 endLeft = end.subtract(widthAxis.scale(TAIL_WIDTH_END * 0.5D));
        Vec3 endRight = end.add(widthAxis.scale(TAIL_WIDTH_END * 0.5D));

        
        double scroll = time * 0.035D % 1.0D;
        int alpha = (int) (230.0F * fade);
        if (alpha <= 2) {
            return;
        }

        quad(consumer, matrix, camera,
                startLeft, startRight, endRight, endLeft,
                0.0F, 0.0F, 2.0F, 2.0F + (float) scroll, alpha);
    }

    private static void emitHead(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                 Vec3 origin, Vec3 axis, Vec3 widthAxis, int frameCol, int frameRow,
                                 float fade) {
        
        Vec3 up = widthAxis.cross(axis).normalize();

        Vec3 centre = origin.add(axis.scale(0.5D));
        double half = HEAD_SIZE * 0.5D;
        Vec3 left = centre.subtract(widthAxis.scale(half)).subtract(up.scale(half));
        Vec3 right = centre.add(widthAxis.scale(half)).subtract(up.scale(half));
        Vec3 rightUp = centre.add(widthAxis.scale(half)).add(up.scale(half));
        Vec3 leftUp = centre.subtract(widthAxis.scale(half)).add(up.scale(half));

        float u0 = (frameCol + 0.002F) / ATLAS_COLS;
        float u1 = (frameCol + 0.998F) / ATLAS_COLS;
        float v0 = (frameRow + 0.002F) / ATLAS_ROWS;
        float v1 = (frameRow + 0.998F) / ATLAS_ROWS;

        int alpha = (int) (250.0F * fade);
        vertex(consumer, matrix, camera, left, u0, v0, alpha);
        vertex(consumer, matrix, camera, right, u1, v0, alpha);
        vertex(consumer, matrix, camera, rightUp, u1, v1, alpha);
        vertex(consumer, matrix, camera, leftUp, u0, v1, alpha);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                             Vec3 topLeft, Vec3 topRight, Vec3 bottomRight, Vec3 bottomLeft,
                             float u0, float v0, float u1, float v1, int alpha) {
        vertex(consumer, matrix, camera, topLeft, u0, v0, alpha);
        vertex(consumer, matrix, camera, topRight, u1, v0, alpha);
        vertex(consumer, matrix, camera, bottomRight, u1, v1, alpha);
        vertex(consumer, matrix, camera, bottomLeft, u0, v1, alpha);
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
