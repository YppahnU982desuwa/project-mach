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
import org.joml.Vector3f;

import java.util.Random;









public final class FlameCloudRenderer {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(dev.local.elytraflightfx.ElytraFlightFx.MODID, "textures/effect/flame_flipbook60.png");

    private static final int ATLAS_COLS = 10;
    private static final int ATLAS_ROWS = 6;
    private static final int FRAME_COUNT = 60;

    private static final int SPRITE_COUNT = 44;
    
    private static final double LENGTH = 14.0D;
    private static final double MAX_RADIUS = 2.4D;
    private static final double NOSE_OFFSET = 0.9D;
    private static final double HEIGHT = 0.35D;
    private static final double NOSE_BLUNT = 0.35D;

    private static final float FADE_IN_STEP = 0.0055F;
    private static final float FADE_OUT_STEP = 0.020F;
    private static final double AXIS_SMOOTHING = 0.09D;

    private static float fade;
    private static Vec3 smoothAxis;

    
    private static final double[] AXIAL = new double[SPRITE_COUNT];
    private static final double[] ANGLE = new double[SPRITE_COUNT];
    private static final double[] RADIAL = new double[SPRITE_COUNT];
    private static final double[] SIZE = new double[SPRITE_COUNT];
    private static final double[] PHASE = new double[SPRITE_COUNT];
    private static final double[] SPIN = new double[SPRITE_COUNT];

    static {
        Random random = new Random(20261125L);
        for (int i = 0; i < SPRITE_COUNT; i++) {
            
            AXIAL[i] = Math.pow(random.nextDouble(), 1.35D);
            ANGLE[i] = random.nextDouble() * Math.PI * 2.0D;
            RADIAL[i] = Math.sqrt(random.nextDouble());
            SIZE[i] = 1.3D + random.nextDouble() * 2.3D;
            PHASE[i] = random.nextDouble() * Math.PI * 2.0D;
            SPIN[i] = (random.nextDouble() - 0.5D) * 0.9D;
        }
    }

    public FlameCloudRenderer() {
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
        Vec3 nose = origin.add(axis.scale(-NOSE_OFFSET));
        EffectProbe.recordLocal("火焰云", nose);

        Vec3 side = axis.cross(modelSpace ? EffectSpace.up() : EffectAnchor.up(player));
        if (side.length() < 0.1D) {
            side = axis.cross(modelSpace ? EffectSpace.right() : EffectAnchor.right(player));
        }
        side = side.normalize();
        Vec3 upLocal = axis.cross(side).normalize();

        PoseStack poseStack = event.getPoseStack();
        EffectSpace.push(poseStack, event, player);
        Matrix4f matrix = EffectSpace.matrix(poseStack);
        Vec3 camera = EffectSpace.cameraOffset(modelSpace, event);

        
        
        Vector3f cameraRight = event.getCamera().rotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f cameraUp = event.getCamera().rotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vec3 right = new Vec3(cameraRight.x, cameraRight.y, cameraRight.z).normalize();
        Vec3 up = new Vec3(cameraUp.x, cameraUp.y, cameraUp.z).normalize();
        if (modelSpace) {
            right = EffectSpace.worldToLocal(right);
            up = EffectSpace.worldToLocal(up);
        }
        RenderType renderType = RenderType.entityTranslucentEmissive(TEXTURE, false);
        VertexConsumer consumer = mc.renderBuffers().bufferSource().getBuffer(renderType);

        double time = mc.level.getGameTime() + event.getPartialTick();

        for (int i = 0; i < SPRITE_COUNT; i++) {
            double t = AXIAL[i];
            double radius = profile(t) * MAX_RADIUS * RADIAL[i];
            double phase = ANGLE[i] + time * 0.004D * SPIN[i] * 10.0D;

            Vec3 centre = nose.add(axis.scale(LENGTH * t))
                    .add(side.scale(Math.cos(phase) * radius))
                    .add(upLocal.scale(Math.sin(phase) * radius));

            
            double flicker = 0.62D + 0.38D * Math.sin(time * 0.11D + PHASE[i]);
            double bodyFade = Math.pow(1.0D - t, 1.1D);
            int alpha = (int) (118.0D * flicker * bodyFade * fade);
            if (alpha <= 3) {
                continue;
            }

            int frame = (int) ((time * 0.7D + PHASE[i] * 9.0D) % FRAME_COUNT);
            int frameCol = frame % ATLAS_COLS;
            int frameRow = frame / ATLAS_COLS;

            double half = SIZE[i] * 0.5D * (0.85D + 0.3D * flicker);
            emitSprite(consumer, matrix, camera, centre, right, up, half, frameCol, frameRow, alpha);
        }

        mc.renderBuffers().bufferSource().endBatch(renderType);
        EffectSpace.pop(poseStack);
    }

    
    private static double profile(double t) {
        if (t <= 0.0D) {
            return NOSE_BLUNT;
        }
        if (t >= 1.0D) {
            return 0.0D;
        }
        double head = NOSE_BLUNT + (1.0D - NOSE_BLUNT) * Math.sin(Math.PI * Math.pow(t, 0.55D));
        double tail = Math.pow(1.0D - t, 0.42D);
        return Math.max(0.0D, head * tail);
    }

    private static void emitSprite(VertexConsumer consumer, Matrix4f matrix, Vec3 camera,
                                   Vec3 centre, Vec3 right, Vec3 up, double half,
                                   int frameCol, int frameRow, int alpha) {
        Vec3 left = centre.subtract(right.scale(half)).subtract(up.scale(half));
        Vec3 rightP = centre.add(right.scale(half)).subtract(up.scale(half));
        Vec3 rightUp = centre.add(right.scale(half)).add(up.scale(half));
        Vec3 leftUp = centre.subtract(right.scale(half)).add(up.scale(half));

        float u0 = (frameCol + 0.004F) / ATLAS_COLS;
        float u1 = (frameCol + 0.996F) / ATLAS_COLS;
        float v0 = (frameRow + 0.004F) / ATLAS_ROWS;
        float v1 = (frameRow + 0.996F) / ATLAS_ROWS;

        vertex(consumer, matrix, camera, left, u0, v0, alpha);
        vertex(consumer, matrix, camera, rightP, u1, v0, alpha);
        vertex(consumer, matrix, camera, rightUp, u1, v1, alpha);
        vertex(consumer, matrix, camera, leftUp, u0, v1, alpha);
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
