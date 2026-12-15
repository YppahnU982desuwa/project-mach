package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;













final class PanelDraw {

    
    
    
    
    
    
    static int INK = 0xFF0B1A29;
    static int INK2 = 0xFF3C566B;
    static int MUTED = 0xFF71879A;
    static int FAINT = 0xFF9FB2C1;
    static int BLUE = 0xFF2A6FA8;
    static int BLUE_STRONG = 0xFF1F5C90;
    static int BLUE_BRIGHT = 0xFF4E9BD8;
    static int PALE = 0xFFEDF5FB;
    static int PALE2 = 0xFFF5FAFE;
    static int LINE = 0x1F0B1A29;
    static int LINE_BLUE = 0x422A6FA8;
    
    static int PAPER = 0xFFFFFFFF;
    static int PAPER_BOTTOM = 0xFFF7FBFE;
    static int CARD = 0xFFF7FBFE;
    static int BAR_TRACK = 0xFFE3EDF5;
    static int HEAT = 0xFFD95F30;
    static int HEAT_SOFT = 0xFFF0B36A;
    static int HEAT_TRACK = 0xFFF1E5DA;
    static int OK = 0xFF2E7D62;
    static int WARN = 0xFFB4682B;
    static int BAD = 0xFFB4776F;
    static int RED = 0xFFA33A3A;
    
    static int SURFACE = 0xFFFFFFFF;
    
    static int TRACK_SOFT = 0xFFDDE8F1;

    
    
    
    
    private static final int V_INK = 0xFFE8E8E8;
    private static final int V_INK2 = 0xFFF5F5F5;
    private static final int V_MUTED = 0xFFB0B0B0;
    private static final int V_FAINT = 0xFF8E8E8E;
    private static final int V_BLUE = 0xFF6FBE4A;
    private static final int V_BLUE_STRONG = 0xFF4C9A34;
    private static final int V_BLUE_BRIGHT = 0xFF8FE06A;
    private static final int V_PALE = 0xFF3E3E3E;
    private static final int V_PALE2 = 0xFF2A2A2A;
    private static final int V_LINE = 0x40FFFFFF;
    private static final int V_LINE_BLUE = 0x80FFFFFF;
    private static final int V_PAPER = 0xE0101010;
    private static final int V_PAPER_BOTTOM = 0xE0101010;
    private static final int V_CARD = 0x80000000;
    private static final int V_BAR_TRACK = 0xFF3A3A3A;
    private static final int V_HEAT = 0xFFFF7A45;
    private static final int V_HEAT_SOFT = 0xFFFFB27A;
    private static final int V_HEAT_TRACK = 0xFF4A4A4A;
    private static final int V_OK = 0xFF6FCF6F;
    private static final int V_WARN = 0xFFFFC04A;
    private static final int V_BAD = 0xFFFF6B6B;
    private static final int V_RED = 0xFFFF5555;
    private static final int V_SURFACE = 0xFF8B8B8B;
    private static final int V_TRACK_SOFT = 0xFF4A4A4A;

    
    private static boolean vanilla;

    static final float PANEL_W = 720.0F;
    static final float PANEL_H = 393.0F;
    static final float STAGE_W = 960.0F;
    static final float STAGE_H = 540.0F;

    private static GuiGraphics graphics;
    private static Font font;
    private static float scale = 1.0F;
    private static float originX;
    private static float originY;
    private static float mouseX;
    private static float mouseY;
    private static long timeMillis;
    private static long openedAtMillis;
    private static float alphaMul = 1.0F;
    private static final java.util.ArrayDeque<Float> ALPHA_STACK = new java.util.ArrayDeque<>();
    private static long pageBaseMillis;

    private PanelDraw() {
    }

    static void begin(GuiGraphics guiGraphics, int screenWidth, int screenHeight, double mouseScreenX,
                      double mouseScreenY, long openedAt) {
        graphics = guiGraphics;
        openedAtMillis = openedAt;
        pageBaseMillis = openedAt;
        alphaMul = 1.0F;
        font = Minecraft.getInstance().font;
        vanilla = UiSkin.vanilla();
        applyPalette();
        
        
        
        
        scale = UiScale.panel(screenWidth, screenHeight);
        originX = (screenWidth - PANEL_W * scale) * 0.5F;
        originY = (screenHeight - PANEL_H * scale) * 0.5F;
        mouseX = (float) ((mouseScreenX - originX) / scale);
        mouseY = (float) ((mouseScreenY - originY) / scale);
        timeMillis = System.currentTimeMillis();
        
        
        
        
        
        MsdfFont.setFrameFx(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, (timeMillis % 1_000_000L) / 1000.0F);
        MsdfFont.setHeat(0.0F, 1.0F);
        MsdfFont.setOffline(0.0F);
        HudFx.setOffline(0.0F);
        MsdfFont.setWarp(0.0F);
        MsdfFont.resetWipe();
    }

    static void end() {
        graphics = null;
        font = null;
    }

    
    static boolean vanilla() {
        return vanilla;
    }

    
    private static void applyPalette() {
        if (vanilla) {
            
            
            int text = UiSkin.textRgb() & 0xFFFFFF;
            int accent = UiSkin.mainRgb() & 0xFFFFFF;
            INK = 0xFF000000 | text;
            INK2 = 0xFF000000 | liftRgb(text, 0.10F);
            MUTED = 0xFF000000 | scaleRgb(text, 0.62F);
            FAINT = 0xFF000000 | scaleRgb(text, 0.45F);
            BLUE = 0xFF000000 | accent;
            BLUE_STRONG = 0xFF000000 | scaleRgb(accent, 0.78F);
            BLUE_BRIGHT = 0xFF000000 | liftRgb(accent, 0.22F);
            PALE = V_PALE;
            PALE2 = V_PALE2;
            LINE = V_LINE;
            LINE_BLUE = V_LINE_BLUE;
            PAPER = V_PAPER;
            PAPER_BOTTOM = V_PAPER_BOTTOM;
            CARD = V_CARD;
            BAR_TRACK = V_BAR_TRACK;
            HEAT = V_HEAT;
            HEAT_SOFT = V_HEAT_SOFT;
            HEAT_TRACK = V_HEAT_TRACK;
            OK = V_OK;
            WARN = V_WARN;
            BAD = V_BAD;
            RED = V_RED;
            SURFACE = V_SURFACE;
            TRACK_SOFT = V_TRACK_SOFT;
        } else {
            INK = 0xFF0B1A29;
            INK2 = 0xFF3C566B;
            MUTED = 0xFF71879A;
            FAINT = 0xFF9FB2C1;
            BLUE = 0xFF2A6FA8;
            BLUE_STRONG = 0xFF1F5C90;
            BLUE_BRIGHT = 0xFF4E9BD8;
            PALE = 0xFFEDF5FB;
            PALE2 = 0xFFF5FAFE;
            LINE = 0x1F0B1A29;
            LINE_BLUE = 0x422A6FA8;
            PAPER = 0xFFFFFFFF;
            PAPER_BOTTOM = 0xFFF7FBFE;
            CARD = 0xFFF7FBFE;
            BAR_TRACK = 0xFFE3EDF5;
            HEAT = 0xFFD95F30;
            HEAT_SOFT = 0xFFF0B36A;
            HEAT_TRACK = 0xFFF1E5DA;
            OK = 0xFF2E7D62;
            WARN = 0xFFB4682B;
            BAD = 0xFFB4776F;
            RED = 0xFFA33A3A;
            SURFACE = 0xFFFFFFFF;
            TRACK_SOFT = 0xFFDDE8F1;
        }
    }

    static float scale() {
        return scale;
    }

    
    static float animSeconds() {
        return (System.currentTimeMillis() - openedAtMillis) / 1000.0F;
    }

    
    static float block(float delay, float duration) {
        if (vanilla) {
            
            
            return progressSince(openedAtMillis, delay * 0.25F, duration * 0.40F);
        }
        return progressSince(openedAtMillis, delay, duration);
    }

    
    static void resetPageAnim() {
        pageBaseMillis = System.currentTimeMillis();
    }

    
    static float pageBlock(float delay, float duration) {
        long base = pageBaseMillis == 0L ? openedAtMillis : pageBaseMillis;
        if (vanilla) {
            return progressSince(base, delay * 0.25F, duration * 0.40F);
        }
        return progressSince(base, delay, duration);
    }

    private static float progressSince(long baseMillis, float delay, float duration) {
        float seconds = (System.currentTimeMillis() - baseMillis) / 1000.0F;
        float raw = (seconds - delay) / Math.max(0.001F, duration);
        return easeOut(Math.max(0.0F, Math.min(1.0F, raw)));
    }

    private static float easeOut(float value) {
        float inverse = 1.0F - value;
        return 1.0F - inverse * inverse * inverse;
    }

    
    static void pushPanel(float progress) {
        graphics.pose().pushPose();
        if (!vanilla) {
            graphics.pose().translate(0.0F, sl((1.0F - progress) * 12.0F), 0.0F);
        }
    }

    static void popPanel() {
        graphics.pose().popPose();
    }

    



    static boolean pushBlock(float progress, float slidePx) {
        if (progress <= 0.001F) {
            return false;
        }
        ALPHA_STACK.push(alphaMul);
        alphaMul = alphaMul * progress;
        graphics.pose().pushPose();
        if (!vanilla) {
            graphics.pose().translate(0.0F, sl((1.0F - progress) * slidePx), 0.0F);
        }
        return true;
    }

    static void popBlock() {
        alphaMul = ALPHA_STACK.isEmpty() ? 1.0F : ALPHA_STACK.pop();
        graphics.pose().popPose();
    }

    
    static int tint(int color) {
        if (alphaMul >= 0.999F) {
            return color;
        }
        int alpha = Math.round(((color >>> 24) & 0xFF) * alphaMul);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    
    static int withAlpha(int color, float multiplier) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, multiplier)));
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    static float mouseX() {
        return mouseX;
    }

    static float mouseY() {
        return mouseY;
    }

    static long time() {
        return timeMillis;
    }

    
    static float sx(float logicalX) {
        return originX + logicalX * scale;
    }

    
    static float sy(float logicalY) {
        return originY + logicalY * scale;
    }

    static float sl(float length) {
        return length * scale;
    }

    static boolean inside(float logicalX, float logicalY, float width, float height) {
        return mouseX >= logicalX && mouseX < logicalX + width
                && mouseY >= logicalY && mouseY < logicalY + height;
    }

    
    static float logicalX(double screenX) {
        return (float) ((screenX - originX) / scale);
    }

    static float logicalY(double screenY) {
        return (float) ((screenY - originY) / scale);
    }

    
    static void fill(float x, float y, float width, float height, int color) {
        int x0 = Math.round(sx(x));
        int y0 = Math.round(sy(y));
        int x1 = Math.round(sx(x + width));
        int y1 = Math.round(sy(y + height));
        if (x1 > x0 && y1 > y0) {
            graphics.fill(x0, y0, x1, y1, tint(color));
        }
    }

    
    static void gradientV(float x, float y, float width, float height, int topColor, int bottomColor) {
        if (vanilla) {
            
            fill(x, y, width, height, topColor);
            return;
        }
        int bands = Math.max(6, Math.min(48, Math.round(height)));
        for (int i = 0; i < bands; i++) {
            float t = i / (float) (bands - 1);
            fill(x, y + height * i / bands, width, height / bands + 0.5F, mix(topColor, bottomColor, t));
        }
    }

    static void hline(float x, float y, float width, int color) {
        float thickness = Math.max(1.0F, scale) / scale;
        fill(x, y, width, thickness, color);
    }

    static void vline(float x, float y, float height, int color) {
        float thickness = Math.max(1.0F, scale) / scale;
        fill(x, y, thickness, height, color);
    }

    static void stroke(float x, float y, float width, float height, int color) {
        hline(x, y, width, color);
        float thickness = Math.max(1.0F, scale) / scale;
        hline(x, y + height - thickness, width, color);
        vline(x, y, height, color);
        vline(x + width - thickness, y, height, color);
    }

    
    static void box(float x, float y, float width, float height, float radius, int fillColor, int strokeColor,
                    float strokeWidth) {
        if (vanilla) {
            
            
            if ((fillColor >>> 24) != 0) {
                fill(x, y, width, height, fillColor);
                if (fillColor == CARD) {
                    stroke(x, y, width, height, 0xFF4A4A4A);
                } else {
                    bevel(x, y, width, height);
                }
                
                
                if (strokeColor == BLUE || strokeColor == BLUE_BRIGHT) {
                    stroke(x, y, width, height, 0xFFFFFFFF);
                }
            }
            if ((strokeColor >>> 24) != 0 && (fillColor >>> 24) == 0) {
                stroke(x, y, width, height, strokeColor);
            }
            return;
        }
        if (HudShape.available()) {
            HudShape.roundedBox(graphics, sx(x), sy(y), sl(width), sl(height), sl(radius), tint(fillColor),
                    tint(strokeColor), sl(strokeWidth), 0, 0.0F, 1.0F, 0.0F, 0.0F, 0.02F, 0.0F);
            return;
        }
        if ((fillColor >>> 24) != 0) {
            fill(x, y, width, height, fillColor);
        }
        if ((strokeColor >>> 24) != 0) {
            stroke(x, y, width, height, strokeColor);
        }
    }

    



    static void bevel(float x, float y, float width, float height) {
        float t = Math.max(1.0F, scale) / scale;
        stroke(x, y, width, height, 0xFF000000);
        hline(x + t, y + t, width - 2.0F * t, 0xFFB4B4B4);
        vline(x + t, y + t, height - 2.0F * t, 0xFFB4B4B4);
        hline(x + t, y + height - 2.0F * t, width - 2.0F * t, 0xFF474747);
        vline(x + width - 2.0F * t, y + t, height - 2.0F * t, 0xFF474747);
    }

    
    static void inset(float x, float y, float width, float height) {
        float t = Math.max(1.0F, scale) / scale;
        stroke(x, y, width, height, 0xFF000000);
        hline(x + t, y + t, width - 2.0F * t, 0xFF3A3A3A);
        vline(x + t, y + t, height - 2.0F * t, 0xFF3A3A3A);
        hline(x + t, y + height - 2.0F * t, width - 2.0F * t, 0xFF6E6E6E);
        vline(x + width - 2.0F * t, y + t, height - 2.0F * t, 0xFF6E6E6E);
    }

    
    static void vanillaButton(float x, float y, float width, float height, boolean hover, boolean enabled) {
        fill(x, y, width, height, enabled ? (hover ? 0xFFCFCFCF : SURFACE) : PALE2);
        bevel(x, y, width, height);
        if (hover && enabled) {
            stroke(x, y, width, height, 0xFFFFFFFF);
        }
    }

    
    static void bar(float x, float y, float width, float height, float progress, int trackColor,
                    int startColor, int endColor) {
        fill(x, y, width, height, trackColor);
        float clamped = Math.max(0.0F, Math.min(1.0F, progress));
        if (clamped <= 0.002F) {
            return;
        }
        if (vanilla) {
            
            fill(x, y, width * clamped, height, startColor);
            hline(x, y, width * clamped, mix(startColor, 0xFFFFFFFF, 0.35F));
            return;
        }
        int segments = Math.max(2, Math.round(width * 0.12F));
        for (int i = 0; i < segments; i++) {
            float from = i / (float) segments;
            if (from >= clamped) {
                break;
            }
            float to = Math.min((i + 1) / (float) segments, clamped);
            float t = (from + to) * 0.5F;
            fill(x + width * from, y, width * (to - from) + 0.4F, height, mix(startColor, endColor, t));
        }
    }

    
    static float textWidth(String text, float pixelSize, float trackingEm) {
        if (text == null || text.isEmpty()) {
            return 0.0F;
        }
        if (vanilla) {
            
            return font.width(text) * pixelSize / 8.0F;
        }
        float size = pixelSize * scale;
        if (MsdfFont.available()) {
            return (MsdfFont.width(text, size) + trackingEm * size * text.length()) / scale;
        }
        float total = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            total += (font.width(String.valueOf(text.charAt(i))) + trackingEm * pixelSize) * scale;
        }
        return total / scale;
    }

    static void text(String text, float x, float baselineY, float pixelSize, int color, float trackingEm) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (vanilla) {
            float glyphScale = pixelSize / 8.0F;
            float top = baselineY - pixelSize * 0.82F;
            graphics.pose().pushPose();
            graphics.pose().translate(sx(x), sy(top), 0.0F);
            graphics.pose().scale(glyphScale * scale, glyphScale * scale, 1.0F);
            graphics.drawString(font, text, 0, 0, tint(color), true);
            graphics.pose().popPose();
            return;
        }
        float size = pixelSize * scale;
        int tinted = tint(color);
        if (MsdfFont.available()) {
            MsdfFont.drawTracked(graphics, text, sx(x), sy(baselineY), size, tinted, trackingEm);
        } else {
            graphics.pose().pushPose();
            graphics.pose().translate(sx(x), sy(baselineY) - pixelSize * scale * 0.76F, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, text, 0, 0, tinted, false);
            graphics.pose().popPose();
        }
    }

    static void textRight(String text, float rightX, float baselineY, float pixelSize, int color, float trackingEm) {
        text(text, rightX - textWidth(text, pixelSize, trackingEm), baselineY, pixelSize, color, trackingEm);
    }

    static void textCenter(String text, float centerX, float baselineY, float pixelSize, int color, float trackingEm) {
        text(text, centerX - textWidth(text, pixelSize, trackingEm) * 0.5F, baselineY, pixelSize, color, trackingEm);
    }

    
    static float centeredBaseline(float top, float height, float pixelSize) {
        return top + height * 0.5F + pixelSize * 0.35F;
    }

    
    static final ResourceLocation LOGO = new ResourceLocation("projectmach", "textures/gui/panel_logo.png");
    static final ResourceLocation WATERMARK = new ResourceLocation("projectmach", "textures/gui/panel_watermark.png");
    static final ResourceLocation SHADOW = new ResourceLocation("projectmach", "textures/gui/panel_shadow.png");
    static final int LOGO_TEX_W = 512;
    static final int LOGO_TEX_H = 256;
    static final float LOGO_W = 69.3F;
    static final float LOGO_H = 40.0F;
    static final int LOGO_PX_W = 277;
    static final int LOGO_PX_H = 160;
    static final int WATERMARK_TEX_W = 2048;
    static final int WATERMARK_TEX_H = 1024;
    static final int WATERMARK_PX_W = 1440;
    static final int WATERMARK_PX_H = 786;
    static final int SHADOW_TEX_W = 1024;
    static final int SHADOW_TEX_H = 1024;
    static final int SHADOW_PX_W = 800;
    static final int SHADOW_PX_H = 473;

    private static final java.util.Set<ResourceLocation> SMOOTH = new java.util.HashSet<>();

    
    private static void ensureSmooth(ResourceLocation texture) {
        if (SMOOTH.add(texture)) {
            Minecraft.getInstance().getTextureManager().getTexture(texture).setFilter(true, true);
        }
    }

    static void blit(ResourceLocation texture, float x, float y, float width, float height, int pixelsWide,
                     int pixelsHigh, int textureWidth, int textureHeight) {
        ensureSmooth(texture);
        
        
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.pose().pushPose();
        graphics.pose().translate(sx(x), sy(y), 0.0F);
        graphics.pose().scale(sl(width) / pixelsWide, sl(height) / pixelsHigh, 1.0F);
        if (alphaMul < 0.999F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alphaMul);
        }
        graphics.blit(texture, 0, 0, 0.0F, 0.0F, pixelsWide, pixelsHigh, textureWidth, textureHeight);
        if (alphaMul < 0.999F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        graphics.pose().popPose();
    }

    
    static void panelShadow() {
        if (vanilla) {
            return;
        }
        blit(SHADOW, -40.0F, -40.0F, PANEL_W + 80.0F, PANEL_H + 80.0F, SHADOW_PX_W, SHADOW_PX_H,
                SHADOW_TEX_W, SHADOW_TEX_H);
    }

    
    static void logo() {
        if (vanilla) {
            return;
        }
        blit(LOGO, 12.0F, 3.0F, LOGO_W, LOGO_H, LOGO_PX_W, LOGO_PX_H, LOGO_TEX_W, LOGO_TEX_H);
    }

    
    static void watermark() {
        if (vanilla) {
            return;
        }
        blit(WATERMARK, 0.0F, 0.0F, PANEL_W, PANEL_H, WATERMARK_PX_W, WATERMARK_PX_H, WATERMARK_TEX_W,
                WATERMARK_TEX_H);
    }

    static int mix(int from, int to, float t) {
        float clamped = Math.max(0.0F, Math.min(1.0F, t));
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * clamped);
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * clamped);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * clamped);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * clamped);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    
    private static int scaleRgb(int rgb, float k) {
        int r = Math.round(((rgb >> 16) & 0xFF) * k);
        int g = Math.round(((rgb >> 8) & 0xFF) * k);
        int b = Math.round((rgb & 0xFF) * k);
        return (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    
    private static int liftRgb(int rgb, float amount) {
        float k = Math.max(0.0F, Math.min(1.0F, amount));
        int r = Math.round(((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * k);
        int g = Math.round(((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * k);
        int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * k);
        return (r << 16) | (g << 8) | b;
    }
}
