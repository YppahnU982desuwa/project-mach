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








public final class MachConeBillboard {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/vapor_cone.png");

    
    private static final float RISE = 0.14F;
    private static final float FALL = 0.055F;

    
    private static final double LENGTH = 9.0D;
    private static final double WIDTH = 3.4D;
    private static final double HEIGHT = 0.35D;
    private static final double ALPHA = 0.42D;

    private static float presence;

    public MachConeBillboard() {
    }

    
    public static void trigger() {
        presence = Math.max(presence, 0.35F);
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        if (!EffectOffsets.visible("vapour")) {
            return;
        }
        double sizeScale = EffectOffsets.scale("vapour");
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || (mc.screen != null && !EffectEditMode.isActive())) {
            return;
        }

        boolean edit = EffectEditMode.isActive() && EffectEditMode.isEditing("vapour")
                && EffectEditMode.previewActive();
        if (edit) {
            
            presence = (float) (0.5D - 0.5D * Math.cos(EffectEditMode.previewPhase("vapour")
                    * Math.PI * 2.0D));
        } else {
            boolean wanted = Stage3Sequence.isBurning();
            
            if (wanted) {
                presence = Math.min(1.0F, presence + RISE);
            } else {
                presence = Math.max(0.0F, presence - FALL);
            }
        }
        if (presence <= 0.01F) {
            return;
        }

        boolean modelSpace = EffectSpace.active(player);
        Vec3 motion = player.getDeltaMovement();
        if (!edit && motion.length() < 1.0D) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        EffectSpace.push(poseStack, event, player);
        Matrix4f matrix = EffectSpace.matrix(poseStack);
        Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);

        
        
        Vector3f forward = new Vector3f(event.getCamera().rotation().transform(new Vector3f(0.0F, 0.0F, -1.0F)));
        Vector3f camRight = new Vector3f(event.getCamera().rotation().transform(new Vector3f(1.0F, 0.0F, 0.0F)));
        Vector3f camUp = new Vector3f(event.getCamera().rotation().transform(new Vector3f(0.0F, 1.0F, 0.0F)));

        Vec3 fwd = new Vec3(forward.x, forward.y, forward.z).normalize();
        Vec3 right = new Vec3(camRight.x, camRight.y, camRight.z).normalize();
        Vec3 up = new Vec3(camUp.x, camUp.y, camUp.z).normalize();
        if (modelSpace) {
            right = EffectSpace.worldToLocal(right);
            up = EffectSpace.worldToLocal(up);
        }

        Vec3 travel = modelSpace ? EffectSpace.axis() : EffectAnchor.axis(player, motion);
        double sx = travel.dot(right);
        double sy = travel.dot(up);
        
        double angle = Math.atan2(sy, sx);

        Vec3 rotatedRight = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
        Vec3 rotatedUp = right.scale(-Math.sin(angle)).add(up.scale(Math.cos(angle)));

        
        
        Vec3 centre = modelSpace ? EffectSpace.up().scale(HEIGHT * sizeScale)
                : EffectAnchor.origin(player, (float) event.getPartialTick(), HEIGHT * sizeScale);
        EffectProbe.recordLocal("马赫锥", centre);

        RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

        int alpha = (int) (255.0F * ALPHA * presence * ALPHA * 1.6F);
        alpha = Math.min(255, alpha);
        if (alpha > 2) {
            emitQuad(consumer, matrix, camera, centre, rotatedRight, rotatedUp, alpha, sizeScale);
        }
        mc.renderBuffers().bufferSource().endBatch(renderType);
        EffectSpace.pop(poseStack);
    }

    private static void emitQuad(VertexConsumer consumer, Matrix4f matrix, Vec3 camera, Vec3 centre,
                                 Vec3 right, Vec3 up, int alpha, double sizeScale) {
        
        double halfLength = LENGTH * sizeScale * 0.5D;
        double halfWidth = WIDTH * sizeScale * 0.5D;

        Vec3 left = centre.subtract(right.scale(halfLength)).subtract(up.scale(halfWidth));
        Vec3 rightP = centre.add(right.scale(halfLength)).subtract(up.scale(halfWidth));
        Vec3 rightUp = centre.add(right.scale(halfLength)).add(up.scale(halfWidth));
        Vec3 leftUp = centre.subtract(right.scale(halfLength)).add(up.scale(halfWidth));

        vertex(consumer, matrix, camera, left, 0.0F, 1.0F, alpha);
        vertex(consumer, matrix, camera, rightP, 1.0F, 1.0F, alpha);
        vertex(consumer, matrix, camera, rightUp, 1.0F, 0.0F, alpha);
        vertex(consumer, matrix, camera, leftUp, 0.0F, 0.0F, alpha);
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
