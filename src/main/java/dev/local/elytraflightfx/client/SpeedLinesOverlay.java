package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;













public class SpeedLinesOverlay {

    
    private static final int COUNT = 110;
    
    private static final float LEN_PCT = 18.0F;
    
    private static final float WIDTH = 1.6F;
    private static final float SPEED = 3.40F;
    
    private static final float HOLE_PCT = 46.0F;
    private static final float JITTER = 0.60F;
    private static final float GLOW = 0.60F;
    private static final float BRIGHT = 1.00F;
    private static final int HERO_EVERY = 7;
    
    private static final float CENTER_Y_PCT = 42.0F;
    
    private static final int RGB = 0xFFF2E2;
    private static final float FADE_IN_SECONDS = 0.6F;
    private static final float FADE_OUT_SECONDS = 0.55F;

    private static final int MAX_LINES = 400;
    
    private static final float[] ANGLES = new float[MAX_LINES];
    private static final float[] OFFSETS = new float[MAX_LINES];
    private static final float[] LENGTHS = new float[MAX_LINES];
    private static final float[] WIDTHS = new float[MAX_LINES];

    static {
        java.util.Random random = new java.util.Random(20261124L);
        for (int i = 0; i < MAX_LINES; i++) {
            ANGLES[i] = (float) (random.nextDouble() * Math.PI * 2.0D);
            OFFSETS[i] = random.nextFloat();
            LENGTHS[i] = 0.55F + random.nextFloat() * 0.9F;
            WIDTHS[i] = 0.6F + random.nextFloat() * 0.8F;
        }
    }

    
    private static double realTime;
    private static long lastFrameNanos;
    
    private static float gain;

    @SubscribeEvent
    public void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.0F : (float) ((now - lastFrameNanos) / 1.0E9D);
        lastFrameNanos = now;
        dt = Math.min(Math.max(dt, 0.0F), 0.1F);
        realTime += dt;

        boolean live = DabrBoost.getStage() == DabrBoost.STAGE3 && Stage3Sequence.isBurning()
                && !CountdownOverlay.impactActive();
        if (live) {
            gain = Math.min(1.0F, gain + dt / FADE_IN_SECONDS);
        } else {
            gain = Math.max(0.0F, gain - dt / FADE_OUT_SECONDS);
        }
        if (gain <= 0.02F) {
            return;
        }
        if (dev.local.elytraflightfx.FxConfig.SPEC.isLoaded()
                && !dev.local.elytraflightfx.FxConfig.ENABLE_SPEED_LINES.get()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }

        double speed = mc.player.getDeltaMovement().length();
        float intensity = Mth.clamp((float) ((speed - 16.0D) / 20.0D), 0.0F, 1.0F);
        
        float level = gain * (0.20F + 0.80F * intensity) * BRIGHT;
        if (level <= 0.015F) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();
        float cx = width / 2.0F;
        float cy = height * (CENTER_Y_PCT / 100.0F);
        float maxR = (float) Math.hypot(width, height) * 0.60F;
        float holeR = Math.min(width, height) * 0.5F * (HOLE_PCT / 100.0F);
        float band = Math.max(1.0F, maxR - holeR);
        float lenBase = height * (LEN_PCT / 100.0F);

        float speedFactor = 1.0F + intensity * 3.6F;
        double time = realTime * SPEED;
        PoseStack pose = graphics.pose();

        for (int i = 0; i < COUNT; i++) {
            
            float raw = (float) ((time * 0.45D * speedFactor + OFFSETS[i]) % 1.0D);
            if (raw < 0.0F) {
                raw += 1.0F;
            }
            float p = raw * raw * 0.55F + raw * 0.45F;
            boolean hero = HERO_EVERY > 0 && (i % HERO_EVERY == 0);
            float r0 = holeR + band * p * 1.02F;
            float len = lenBase * (1.0F - JITTER + JITTER * 2.0F * LENGTHS[i])
                    * (0.30F + 0.85F * p) * (hero ? 1.5F : 1.0F);
            float alpha = level * (0.15F + 0.85F * p) * (1.0F - (float) Math.pow(p, 2.4D))
                    * (hero ? 1.25F : 1.0F) * 0.95F;
            if (alpha <= 0.012F) {
                continue;
            }
            float w = WIDTH * (0.55F + 0.95F * p) * WIDTHS[i] * (hero ? 2.1F : 1.0F);
            float head = r0 + len;

            pose.pushPose();
            pose.translate(cx, cy, 0.0F);
            pose.mulPose(Axis.ZP.rotation(ANGLES[i]));

            
            if (GLOW > 0.01F) {
                fillLine(graphics, r0, head, w * 6.0F, (int) (alpha * 0.16F * GLOW * 255.0F));
                fillLine(graphics, r0, head, w * 2.6F, (int) (alpha * 0.34F * GLOW * 255.0F));
            }
            
            fillGradientLine(graphics, r0, head, w, alpha);
            
            fillLine(graphics, r0 - len * 0.42F, r0 + len * 0.25F, Math.max(0.5F, w * 0.7F),
                    (int) (alpha * 0.20F * 255.0F));

            pose.popPose();
        }
    }

    
    private static void fillLine(GuiGraphics graphics, float from, float to, float thick, int alpha) {
        if (alpha <= 2 || to <= from) {
            return;
        }
        float half = Math.max(0.5F, thick * 0.5F);
        int a = Math.min(255, Math.max(0, alpha));
        graphics.fill((int) from, (int) -half, (int) to, (int) half, (a << 24) | RGB);
    }

    
    private static void fillGradientLine(GuiGraphics graphics, float from, float to, float thick, float alpha) {
        final int segments = 5;
        float span = to - from;
        if (span <= 0.0F) {
            return;
        }
        float half = Math.max(0.5F, thick * 0.5F);
        for (int s = 0; s < segments; s++) {
            float f0 = (float) s / segments;
            float f1 = (float) (s + 1) / segments;
            float mid = (f0 + f1) * 0.5F;
            float shape = gradientAt(mid);
            int a = Math.min(255, Math.max(0, (int) (alpha * shape * 255.0F)));
            if (a <= 2) {
                continue;
            }
            graphics.fill((int) (from + span * f0), (int) -half,
                    (int) (from + span * f1), (int) half, (a << 24) | RGB);
        }
    }

    
    private static float gradientAt(float f) {
        if (f <= 0.0F) {
            return 0.0F;
        }
        if (f < 0.45F) {
            return 0.45F * (f / 0.45F);
        }
        if (f < 0.92F) {
            return 0.45F + (1.05F - 0.45F) * ((f - 0.45F) / 0.47F);
        }
        return 1.05F * (1.0F - (f - 0.92F) / 0.08F);
    }
}
