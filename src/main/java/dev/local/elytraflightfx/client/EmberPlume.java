package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;









public final class EmberPlume {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/ember.png");
    private static final List<Ember> EMBERS = new ArrayList<>();
    private static final int MAX_EMBERS = 2600;

    public EmberPlume() {
    }

    static final class Ember {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        float size;
        float red;
        float green;
        float blue;
        int life;
        int maxLife;
    }

    public static int count() {
        return EMBERS.size();
    }

    public static void spawn(double x, double y, double z,
                             double vx, double vy, double vz,
                             float size, float red, float green, float blue, int life) {
        if (EMBERS.size() >= MAX_EMBERS) {
            return;
        }
        Ember ember = new Ember();
        ember.x = x;
        ember.y = y;
        ember.z = z;
        ember.vx = vx;
        ember.vy = vy;
        ember.vz = vz;
        ember.size = size;
        ember.red = red;
        ember.green = green;
        ember.blue = blue;
        ember.life = life;
        ember.maxLife = life;
        EMBERS.add(ember);
    }

    public static void clear() {
        EMBERS.clear();
    }

    
    public static void tick() {
        if (EMBERS.isEmpty()) {
            return;
        }
        Iterator<Ember> it = EMBERS.iterator();
        while (it.hasNext()) {
            Ember e = it.next();
            e.x += e.vx;
            e.y += e.vy;
            e.z += e.vz;
            e.vx *= 0.985D;
            e.vy *= 0.985D;
            e.vz *= 0.985D;
            if (--e.life <= 0) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || EMBERS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        
        
        
        RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

        for (Ember e : EMBERS) {
            float fade = (float) e.life / (float) e.maxLife;
            float size = e.size * (0.55F + 0.45F * fade);
            int alpha = (int) (255.0F * Math.min(1.0F, fade * 1.6F));

            poseStack.pushPose();
            poseStack.translate(e.x - camera.x, e.y - camera.y, e.z - camera.z);
            poseStack.mulPose(event.getCamera().rotation());
            Matrix4f matrix = poseStack.last().pose();
            emit(consumer, matrix, size, alpha);
            poseStack.popPose();
        }

        mc.renderBuffers().bufferSource().endBatch(renderType);
    }

    
    private static void emit(VertexConsumer consumer, Matrix4f matrix, float size, int alpha) {
        consumer.vertex(matrix, -size, -size, 0.0F).color(255, 255, 255, alpha).uv(0.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, size, -size, 0.0F).color(255, 255, 255, alpha).uv(1.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, size, size, 0.0F).color(255, 255, 255, alpha).uv(1.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, -size, size, 0.0F).color(255, 255, 255, alpha).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
    }

    private static void emit(VertexConsumer consumer, Matrix4f matrix, float size, Ember e, int alpha) {
        int r = (int) (e.red * 255.0F);
        int g = (int) (e.green * 255.0F);
        int b = (int) (e.blue * 255.0F);
        
        
        consumer.vertex(matrix, -size, -size, 0.0F).color(r, g, b, alpha).uv(0.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, size, -size, 0.0F).color(r, g, b, alpha).uv(1.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, size, size, 0.0F).color(r, g, b, alpha).uv(1.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
        consumer.vertex(matrix, -size, size, 0.0F).color(r, g, b, alpha).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F).endVertex();
    }
}
