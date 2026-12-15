package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.util.Locale;














public final class SceneTint {

    private static final int SIZE = 8;
    
    private static final int UPDATE_EVERY = 4;
    
    private static final float STRENGTH = 0.55F;

    private static final ByteBuffer PIXELS = BufferUtils.createByteBuffer(SIZE * SIZE * 4);

    private static int framebuffer = -1;
    private static int texture = -1;
    private static boolean broken;
    private static int frameCounter;
    private static long lastLogNanos;

    private static float red = 1.0F;
    private static float green = 1.0F;
    private static float blue = 1.0F;

    public static float red() {
        return red;
    }

    public static float green() {
        return green;
    }

    public static float blue() {
        return blue;
    }

    
    public static void update() {
        if (broken) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null || mc.level == null) {
            return;
        }
        if (++frameCounter % UPDATE_EVERY != 0) {
            return;
        }
        try {
            ensureTarget();
            int drawBinding = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int readBinding = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int width = mc.getWindow().getWidth();
            int height = mc.getWindow().getHeight();
            int halfWidth = Math.max(8, width / 5);
            int halfHeight = Math.max(8, height / 5);
            int x0 = Math.max(0, width / 2 - halfWidth);
            int x1 = Math.min(width, width / 2 + halfWidth);
            int y0 = Math.max(0, height / 2 - halfHeight);
            int y1 = Math.min(height, height / 2 + halfHeight);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, drawBinding);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
            if (drawBinding == 0) {
                GL11.glReadBuffer(GL11.GL_BACK);
            } else {
                GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            }
            GL30.glBlitFramebuffer(x0, y0, x1, y1, 0, 0, SIZE, SIZE, GL11.GL_COLOR_BUFFER_BIT,
                    GL11.GL_LINEAR);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            PIXELS.clear();
            GL11.glReadPixels(0, 0, SIZE, SIZE, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, PIXELS);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readBinding);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawBinding);
            if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                broken = true;
                return;
            }
            double sumR = 0.0D;
            double sumG = 0.0D;
            double sumB = 0.0D;
            int count = SIZE * SIZE;
            for (int i = 0; i < count; i++) {
                sumR += (PIXELS.get(i * 4) & 0xFF) / 255.0D;
                sumG += (PIXELS.get(i * 4 + 1) & 0xFF) / 255.0D;
                sumB += (PIXELS.get(i * 4 + 2) & 0xFF) / 255.0D;
            }
            double averageR = sumR / count;
            double averageG = sumG / count;
            double averageB = sumB / count;
            double luminance = 0.2126D * averageR + 0.7152D * averageG + 0.0722D * averageB;
            if (luminance < 0.04D) {
                
                return;
            }
            double hueR = clamp(averageR / luminance, 0.55D, 1.55D);
            double hueG = clamp(averageG / luminance, 0.55D, 1.55D);
            double hueB = clamp(averageB / luminance, 0.55D, 1.55D);
            double targetR = 1.0D + (hueR - 1.0D) * STRENGTH;
            double targetG = 1.0D + (hueG - 1.0D) * STRENGTH;
            double targetB = 1.0D + (hueB - 1.0D) * STRENGTH;
            red += (float) ((targetR - red) * 0.25D);
            green += (float) ((targetG - green) * 0.25D);
            blue += (float) ((targetB - blue) * 0.25D);
            long now = System.nanoTime();
            if (now - lastLogNanos > 5_000_000_000L) {
                lastLogNanos = now;
                MachProbe.event("scene_tint", String.format(Locale.ROOT, "tint=%.2f,%.2f,%.2f scene=%.2f,%.2f,%.2f",
                        red, green, blue, averageR, averageG, averageB));
            }
        } catch (Throwable ignored) {
            broken = true;
        }
    }

    private static double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }

    private static void ensureTarget() {
        if (framebuffer != -1) {
            return;
        }
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, SIZE, SIZE, 0, GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        framebuffer = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                texture, 0);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, 0);
    }

    private SceneTint() {
    }
}
