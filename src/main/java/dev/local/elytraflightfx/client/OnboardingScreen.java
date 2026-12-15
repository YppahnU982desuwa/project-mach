package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;









public class OnboardingScreen extends Screen {

    private static final ResourceLocation ART_SKIP_ON = new ResourceLocation("projectmach",
            "textures/gui/onboarding/art_skip_on.png");
    private static final ResourceLocation ART_SKIP_OFF = new ResourceLocation("projectmach",
            "textures/gui/onboarding/art_skip_off.png");
    private static final ResourceLocation LOGO = new ResourceLocation("projectmach",
            "textures/gui/onboarding/logo.png");
    private static final int LOGO_W = 1024;
    private static final int LOGO_H = 591;
    
    private static final ResourceLocation NEBULA = new ResourceLocation("projectmach",
            "textures/gui/onboarding/nebula.png");
    private static final int NEBULA_W = 1280;
    private static final int NEBULA_H = 720;

    private static final int INK = 0xFFE8F2FF;
    private static final int DIM = 0xFF8FA6C4;
    private static final int FAINT = 0xFF4E6A8C;
    private static final int LINE = 0xFF2C3F5C;
    private static final int ACCENT = 0xFF38BDF8;
    private static final int GOLD = 0xFFF5B942;
    private static final int OK_GREEN = 0xFF57D6A4;
    private static final int PANEL = 0xF20B1420;
    private static final int PANEL_HOVER = 0xF21A2B40;

    private static final long BOOT_MS = 5200L;
    private static final long BOOM_MS = 1200L;
    private static final long OPEN_MS = 430L;
    private static final long CLOSE_MS = 320L;
    private static final float BOOM_SOUND_AT = 0.58F;

    
    private static final int SW = 960;
    private static final int SH = 540;

    private static final int STAR_COUNT = 190;
    private final double[] starAngle = new double[STAR_COUNT];
    private final double[] starRadius = new double[STAR_COUNT];
    private final double[] starSpeed = new double[STAR_COUNT];

    
    private Boolean skipChoice;
    private long choiceAt = -1L;

    
    private int setupPage;
    private long pageAt = -1L;
    
    private Boolean styleChoice;

    private long bootStart = -1L;
    private long openedAt = -1L;
    private long closingAt = -1L;
    private boolean continueClicked;
    private long boomAt = -1L;
    private boolean boomPlayed;
    private WindLoopSound wind;

    private float uiScale = 1.0F;
    private float originX;
    private float originY;

    private long lastStarUpdate;
    private double starTravel;
    private int lastHover = -1;

    private int cardW;
    private int cardH;
    private int cardY;
    private int gap;
    private final float[] hover = new float[2];

    
    private static final String[] BOOT_LINES = {
            "电传操纵系统 在线",
            "喷气推进单元 校准",
            "区块流送模块 自检",
            "座舱界面 上线",
    };

    public OnboardingScreen() {
        super(Component.literal("Project MACH"));
        Random random = new Random(0x4D414348L);
        for (int i = 0; i < STAR_COUNT; i++) {
            starAngle[i] = random.nextDouble() * Math.PI * 2.0D;
            starRadius[i] = random.nextDouble();
            starSpeed[i] = 0.35D + random.nextDouble() * 0.9D;
        }
    }

    @Override
    protected void init() {
        gap = Math.max(14, SW / 52);
        cardW = Math.min(236, (SW - gap * 3) / 2);
        cardH = Math.min(SH - 230, (int) (cardW * 0.62F) + 128);
        cardY = (int) (SH * 0.50F) - cardH / 2 + 26;
        setupPage = 0;
        pageAt = -1L;
        styleChoice = null;
        lastHover = -1;
    }

    

    private void renderBackdrop(GuiGraphics g, float warp, float darkness) {
        g.fill(0, 0, SW, SH, 0xFF03060B);
        drawNebula(g, darkness);
        long now = Util.getMillis();
        if (lastStarUpdate <= 0L) {
            lastStarUpdate = now;
        }
        double dt = Math.min(0.10D, (now - lastStarUpdate) / 1000.0D);
        lastStarUpdate = now;
        starTravel += dt * (0.05D + 0.22D * warp);
        int cx = SW / 2;
        int cy = SH / 2;
        double maxR = Math.sqrt((double) (cx * cx + cy * cy));
        double warpAbs = Math.min(2.0D, Math.abs(warp));
        double time = now / 1000.0D;
        for (int i = 0; i < STAR_COUNT; i++) {
            double rNorm = (starRadius[i] + starTravel * starSpeed[i]) % 1.0D;
            if (rNorm < 0.0D) {
                rNorm += 1.0D;
            }
            double r = rNorm * maxR;
            double trail = (5.0D + 40.0D * warpAbs) * starSpeed[i];
            double prev = warp >= 0.0F ? Math.max(0.0D, r - trail) : Math.min(maxR, r + trail);
            double x1 = cx + Math.cos(starAngle[i]) * prev;
            double y1 = cy + Math.sin(starAngle[i]) * prev * 0.62D;
            double x2 = cx + Math.cos(starAngle[i]) * r;
            double y2 = cy + Math.sin(starAngle[i]) * r * 0.62D;
            double twinkle = 0.65D + 0.35D * Math.sin(time * 2.1D + i * 1.7D);
            double brightness = 0.35D + 0.65D * Math.min(1.0D, warpAbs);
            int alpha = (int) (235.0D * Math.pow(1.0D - rNorm, 1.35D) * twinkle * brightness * darkness);
            if (alpha < 4) {
                continue;
            }
            int color = (alpha << 24) | ((i % 7 == 0) ? 0x87C8FF : 0xFFFFFF);
            
            
            
            
            int dot = rNorm < 0.30D ? 2 : 1;
            for (int s = 0; s < 3; s++) {
                float k = s / 3.0F;
                int px = (int) (x1 + (x2 - x1) * k);
                int py = (int) (y1 + (y2 - y1) * k);
                int sa = s == 2 ? alpha : Math.max(0, alpha - 100 * (2 - s));
                if (sa < 4) {
                    continue;
                }
                int c = (sa << 24) | (color & 0x00FFFFFF);
                int size = s == 2 ? dot : 1;
                g.fill(px, py, px + size, py + size, c);
            }
        }
        renderGrid(g, warp, (float) warpAbs * darkness * 0.55F + darkness * 0.18F);
        
        g.fillGradient(0, 0, SW, Math.max(60, SH / 4), 0xB4000000, 0x00000000);
        g.fillGradient(0, SH - Math.max(80, SH / 4), SW, SH,
                0x00000000, 0xC0000000);
    }

    
    private void renderGrid(GuiGraphics g, float warp, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        int cx = SW / 2;
        int horizon = (int) (SH * 0.62F);
        int bottom = SH + 40;
        int color = ((int) (alpha * 255.0F) << 24) | 0x12324E;
        for (int i = -9; i <= 9; i++) {
            if (i == 0) {
                continue;
            }
            int xTop = cx + i * 14;
            int xBottom = cx + i * 150;
            int steps = 26;
            for (int s = 0; s < steps; s++) {
                float t0 = s / (float) steps;
                float t1 = (s + 1) / (float) steps;
                int xa = (int) (xTop + (xBottom - xTop) * t0);
                int xb = (int) (xTop + (xBottom - xTop) * t1);
                int ya = (int) (horizon + (bottom - horizon) * t0 * t0);
                int yb = (int) (horizon + (bottom - horizon) * t1 * t1);
                if (Math.abs(xb - xa) <= 1) {
                    g.fill(xb, ya, xb + 1, yb + 1, color);
                }
            }
        }
        
        double phase = (Util.getMillis() / 2600.0D + starTravel * 0.35D) % 1.0D;
        int rows = 16;
        for (int row = 0; row < rows; row++) {
            double t = (row + phase) / rows;
            double depth = t * t;
            int y = (int) (horizon + (bottom - horizon) * depth);
            int a = (int) (alpha * 255.0D * (0.20D + 0.80D * t));
            if (a < 3) {
                continue;
            }
            g.fill(0, y, SW, y + 1, (a << 24) | 0x1B4B72);
        }
        g.fill(0, horizon, SW, horizon + 1, ((int) (alpha * 200.0F) << 24) | 0x2B7CB5);
    }

    
    private void drawNebula(GuiGraphics g, float darkness) {
        long now = Util.getMillis();
        float drift = (float) Math.sin(now / 9000.0D);
        float breathe = 1.03F + 0.02F * (float) Math.sin(now / 5200.0D);
        float fit = Math.max(SW / (float) NEBULA_W, SH / (float) NEBULA_H) * breathe;
        int dw = Math.max(1, (int) (NEBULA_W * fit));
        int dh = Math.max(1, (int) (NEBULA_H * fit));
        int x = (SW - dw) / 2 + (int) (drift * 9.0F);
        int y = (SH - dh) / 2 + (int) (drift * 4.0F);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.88F * darkness);
        g.blit(NEBULA, x, y, 0, 0, dw, dh, dw, dh);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    




    private void drawLogo(GuiGraphics g, float zoom, float alpha, float bobY, float centerY) {
        float a = Math.max(0.0F, Math.min(1.0F, alpha));
        if (a <= 0.01F) {
            return;
        }
        float maxW = Math.min(SW * 0.54F, 430.0F);
        float maxH = SH * 0.34F;
        float fit = Math.min(maxW / (float) LOGO_W, maxH / (float) LOGO_H) * zoom;
        int dw = Math.max(1, (int) (LOGO_W * fit));
        int dh = Math.max(1, (int) (LOGO_H * fit));
        int cx = SW / 2;
        int cy = (int) (centerY + bobY);
        long now = Util.getMillis();
        float breath = (float) Math.sin(now / 620.0D);

        
        drawLogoReticle(g, cx, cy, (int) (dw * 0.62F), (int) (dh * 0.92F), now, a * 0.32F);

        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0.0F);
        RenderSystem.enableBlend();

        
        float glow = 0.5F + 0.5F * (float) Math.sin(now / 1050.0D);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShaderColor(0.50F, 0.82F, 1.15F, a * (0.13F + 0.07F * glow));
        g.blit(LOGO, (int) (-dw * 0.515F), (int) (-dh * 0.515F), 0, 0,
                (int) (dw * 1.03F), (int) (dh * 1.03F), dw, dh);
        RenderSystem.setShaderColor(0.35F, 0.62F, 1.0F, a * (0.07F + 0.04F * glow));
        g.blit(LOGO, (int) (-dw * 0.545F), (int) (-dh * 0.545F), 0, 0,
                (int) (dw * 1.09F), (int) (dh * 1.09F), dw, dh);
        RenderSystem.defaultBlendFunc();

        
        float sheen = 1.0F + 0.13F * (0.5F + 0.5F * (float) Math.sin(now / 780.0D)) + 0.02F * breath;
        RenderSystem.setShaderColor(sheen, sheen, sheen + 0.05F, a);
        g.blit(LOGO, -dw / 2, -dh / 2, 0, 0, dw, dh, dw, dh);

        
        if (a > 0.35F) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(0.35F, 0.85F, 1.30F, a * 0.09F);
            g.blit(LOGO, -dw / 2 - 2, -dh / 2, 0, 0, dw, dh, dw, dh);
            RenderSystem.setShaderColor(1.30F, 0.62F, 0.35F, a * 0.06F);
            g.blit(LOGO, -dw / 2 + 2, -dh / 2, 0, 0, dw, dh, dw, dh);
            RenderSystem.defaultBlendFunc();
        }

        
        long scan = now % 2800L;
        if (scan < 900L && a > 0.5F) {
            float p = scan / 900.0F;
            int ly = (int) (-dh / 2.0F + p * dh);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(0.6F, 0.9F, 1.2F, a * 0.30F * (float) Math.sin(Math.PI * p));
            g.fill(-dw / 2, ly, dw / 2, ly + 2, 0xFFFFFFFF);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
        }

        
        long glitch = now % 5500L;
        if (glitch < 110L && a > 0.4F) {
            int jitter = glitch < 55L ? 3 : -2;
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(0.45F, 0.85F, 1.35F, a * 0.35F);
            g.blit(LOGO, -dw / 2 + jitter, -dh / 2, 0, 0, dw, dh, dw, dh);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        pose.popPose();

        
        for (int i = 0; i < 10; i++) {
            double ang = now / (2400.0D + i * 310.0D) + i * 2.399D;
            double rad = 0.62D + 0.16D * Math.sin(now / (1700.0D + i * 220.0D) + i);
            int sx = cx + (int) (Math.cos(ang) * dw * rad);
            int sy = cy + (int) (Math.sin(ang) * dh * rad * 0.9D);
            float tw = 0.4F + 0.6F * (float) Math.abs(Math.sin(now / 700.0D + i * 1.3D));
            g.fill(sx, sy, sx + 2, sy + 2, withAlpha(i % 3 == 0 ? 0x9BE7FF : 0xFFFFFF, a * tw * 0.55F));
        }
    }

    
    private void drawLogoReticle(GuiGraphics g, int cx, int cy, int rx, int ry, long now, float alpha) {
        int color = withAlpha(ACCENT, alpha);
        int segments = 64;
        double rot = now / 11000.0D * Math.PI * 2.0D;
        for (int i = 0; i < segments; i++) {
            if (((i / 4) & 1) == 0) {
                continue;
            }
            double ang = rot + i * (Math.PI * 2.0D / segments);
            int x = (int) (cx + Math.cos(ang) * rx);
            int y = (int) (cy + Math.sin(ang) * ry);
            g.fill(x, y, x + 2, y + 2, color);
        }
        int bracket = 12;
        int[] xs = {cx - rx, cx + rx};
        int[] ys = {cy - ry, cy + ry};
        for (int bx : xs) {
            for (int by : ys) {
                int dx = bx < cx ? 1 : -1;
                int dy = by < cy ? 1 : -1;
                g.fill(Math.min(bx, bx + dx * bracket), by, Math.max(bx, bx + dx * bracket), by + 1, color);
                g.fill(bx, Math.min(by, by + dy * bracket), bx + 1, Math.max(by, by + dy * bracket), color);
            }
        }
    }

    

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        
        
        
        uiScale = Math.min(this.width / (float) SW, this.height / (float) SH);
        originX = (this.width - SW * uiScale) * 0.5F;
        originY = (this.height - SH * uiScale) * 0.5F;
        g.fill(0, 0, this.width, this.height, 0xFF03060B);
        g.pose().pushPose();
        g.pose().translate(originX, originY, 0.0F);
        g.pose().scale(uiScale, uiScale, 1.0F);
        try {
            renderStage(g, (mouseX - originX) / uiScale, (mouseY - originY) / uiScale, partialTick);
        } finally {
            g.pose().popPose();
        }
    }

    private void renderStage(GuiGraphics g, float mouseX, float mouseY, float partialTick) {
        if (bootStart < 0L) {
            if (this.minecraft.getOverlay() != null) {
                g.fill(0, 0, SW, SH, 0xFF03060B);
                return;
            }
            bootStart = Util.getMillis();
            startWind();
            openedAt = bootStart + BOOT_MS;
        }

        float boot = progress(bootStart, BOOT_MS);
        if (boot < 1.0F) {
            renderBackdrop(g, 0.25F + 1.25F * smooth(boot / 0.28F), 1.0F);
            renderBoot(g, boot);
            return;
        }

        if (!continueClicked) {
            renderBackdrop(g, -0.30F, 0.9F);
            renderReady(g);
            return;
        }

        if (closingAt >= 0L && progress(closingAt, CLOSE_MS) >= 1.0F) {
            finish();
            return;
        }

        float open = easeOut(progress(openedAt, OPEN_MS));
        float close = closingAt < 0L ? 0.0F : easeIn(progress(closingAt, CLOSE_MS));
        float alpha = open * (1.0F - close);

        float warp = -0.35F;
        if (boomAt > 0L) {
            float blend = smooth(Math.min(1.0F, (Util.getMillis() - boomAt) / 700.0F));
            warp = 1.6F + (-0.35F - 1.6F) * blend;
        }
        renderBackdrop(g, warp, 0.85F);
        g.fill(0, 0, SW, SH, 0x66000000);

        if (boomAt > 0L) {
            long elapsed = Util.getMillis() - boomAt;
            if (elapsed < 800L) {
                float p = elapsed / 800.0F;
                int cx = SW / 2;
                int cy = (int) (SH * 0.50F);
                double maxR = Math.sqrt((double) (cx * cx + cy * cy)) * 1.45D;
                for (int ring = 0; ring < 2; ring++) {
                    double rr = maxR * (0.30D + 0.70D * p) * (ring == 0 ? 1.0D : 0.68D);
                    int a = (int) (230.0F * (1.0F - p) * (ring == 0 ? 1.0F : 0.55F));
                    drawRing(g, cx, cy, rr, rr * 0.62D, a, 0xFFFFFF);
                }
                int fa = (int) (200.0F * (1.0F - p));
                g.fill(0, 0, SW, SH, (fa << 24) | 0xFFFFFF);
            }
        }

        
        float headY = SH * 0.115F;
        int centerX = SW / 2;
        textCenteredTracked(g, "首次设置", centerX, headY, 17.0F,
                withAlpha(INK, alpha), 0.10F);
        textCentered(g, "FIRST RUN SETUP", centerX, headY + 15.0F, 7.5F,
                withAlpha(DIM, alpha * 0.85F));
        g.fill(centerX - 74, (int) headY + 23, centerX + 74, (int) headY + 24, withAlpha(LINE, alpha));
        if (setupPage == 0) {
            textCentered(g, "选择区块跳过策略", centerX, headY + 42.0F, 11.0F,
                    withAlpha(INK, alpha * 0.95F));
            textCentered(g, "高速飞行时可以跳过区块加载，换取帧率；关闭则逐块加载真实区块", centerX,
                    headY + 58.0F, 7.0F, withAlpha(DIM, alpha * 0.9F));
        } else {
            textCentered(g, "选择界面风格", centerX, headY + 42.0F, 11.0F, withAlpha(INK, alpha * 0.95F));
            textCentered(g, "控制面板和 HUD 的外观，功能完全一致；之后也能在面板右上角随时切换", centerX,
                    headY + 58.0F, 7.0F, withAlpha(DIM, alpha * 0.9F));
        }

        
        long now = Util.getMillis();
        float openPage = setupPage == 0 ? open : easeOut(progress(pageAt, 320L));
        float cardAlphaBase = 1.0F - close;
        int indexHover = cardAt(mouseX, mouseY);
        for (int i = 0; i < 2; i++) {
            float stagger = smooth((openPage - i * 0.12F) / 0.55F);
            if (stagger <= 0.0F) {
                continue;
            }
            int x = cardX(i);
            int y = cardY + (int) ((1.0F - stagger) * 26.0F) + (int) (close * 18.0F);
            float hovTarget = indexHover == i ? 1.0F : 0.0F;
            hover[i] += (hovTarget - hover[i]) * 0.18F;
            if (setupPage == 0) {
                drawCard(g, i, x, y, alpha * stagger * cardAlphaBase, hover[i], now);
            } else {
                drawStyleCard(g, i, x, y, alpha * stagger * cardAlphaBase, hover[i], now);
            }
        }

        
        float footerY = cardY + cardH + 44.0F;
        String hint = setupPage == 0 ? "点击卡片进入下一步" : "点击卡片完成设置";
        textCentered(g, hint, centerX, footerY, 8.2F, withAlpha(INK, alpha * 0.75F));
        String pageLine = (setupPage + 1) + " / 2" + (setupPage > 0 ? "    ·    ESC 返回上一步" : "");
        textCentered(g, pageLine, centerX, footerY + 14.0F, 6.4F, withAlpha(DIM, alpha * 0.7F));
    }

    

    
    private void drawStyleCard(GuiGraphics g, int index, int x, int y, float alpha, float hoverAmount, long now) {
        boolean selected = styleChoice != null && styleChoice == (index == 1);
        float lift = hoverAmount * 3.0F;
        y -= (int) lift;
        int panelColor = selected ? 0xF212251F : PANEL;
        if (hoverAmount > 0.01F) {
            panelColor = lerpColor(panelColor, PANEL_HOVER, hoverAmount * 0.85F);
        }
        int a = (int) (alpha * 255.0F);
        g.fill(x, y, x + cardW, y + cardH, (a << 24) | (panelColor & 0x00FFFFFF));
        int bracket = selected ? OK_GREEN : (hoverAmount > 0.4F ? ACCENT : LINE);
        int bAlpha = (int) (alpha * (selected ? 240.0F : 150.0F + 105.0F * hoverAmount));
        int bc = (bAlpha << 24) | (bracket & 0x00FFFFFF);
        int bl = 10;
        g.fill(x, y, x + bl, y + 1, bc);
        g.fill(x, y, x + 1, y + bl, bc);
        g.fill(x + cardW - bl, y, x + cardW, y + 1, bc);
        g.fill(x + cardW - 1, y, x + cardW, y + bl, bc);
        g.fill(x, y + cardH - 1, x + bl, y + cardH, bc);
        g.fill(x, y + cardH - bl, x + 1, y + cardH, bc);
        g.fill(x + cardW - bl, y + cardH - 1, x + cardW, y + cardH, bc);
        g.fill(x + cardW - 1, y + cardH - bl, x + cardW, y + cardH, bc);

        int previewH = (int) (cardH * 0.40F);
        drawStylePreview(g, x + 14, y + 14, cardW - 28, previewH, alpha, index == 1);
        int textY = y + 14 + previewH + 16;
        String title = index == 0 ? "现代风格" : "原版风格";
        String subtitle = index == 0 ? "MACH" : "VANILLA";
        textCenteredTracked(g, title, x + cardW / 2, textY, 10.0F,
                withAlpha(selected ? OK_GREEN : INK, alpha), 0.06F);
        textCentered(g, subtitle, x + cardW / 2, textY + 12.0F, 6.0F, withAlpha(DIM, alpha * 0.8F));
        String[] lines = index == 0
                ? new String[]{"白纸面板 · 蓝色强调", "光晕与滑入动画", "控制面板 / HUD 原设计"}
                : new String[]{"深色菜单底 · 灰色浮雕", "原版点阵字体 · 无光晕", "布局紧凑、读数干净"};
        int lineY = textY + 28;
        for (String line : lines) {
            textCentered(g, line, x + cardW / 2, lineY, 6.8F, withAlpha(DIM, alpha * 0.92F));
            lineY += 12;
        }
        if (selected) {
            float check = smooth(Math.min(1.0F, progress(choiceAt, 260L)));
            text(g, "✓", x + cardW - 30 + (1.0F - check) * 4.0F, y + 26.0F,
                    16.0F * (0.7F + 0.3F * check), withAlpha(OK_GREEN, alpha * check));
        }
        if (hoverAmount > 0.6F && !selected) {
            g.renderOutline(x, y, cardW, cardH, withAlpha(ACCENT, alpha * 0.4F));
        }
    }

    
    private void drawStylePreview(GuiGraphics g, int x, int y, int w, int h, float alpha, boolean vanilla) {
        g.fill(x, y, x + w, y + h, ((int) (alpha * 70.0F) << 24) | 0x05080D);
        g.renderOutline(x, y, w, h, withAlpha(LINE, alpha * 0.9F));
        int px = x + (int) (w * 0.16F);
        int py = y + (int) (h * 0.18F);
        int pw = (int) (w * 0.68F);
        int ph = (int) (h * 0.64F);
        if (!vanilla) {
            g.fill(px, py, px + pw, py + ph, ((int) (alpha * 235.0F) << 24) | 0xF7FBFE);
            g.renderOutline(px, py, pw, ph, withAlpha(0x2A6FA8, alpha * 0.55F));
            g.fill(px + 6, py + 6, px + pw - 6, py + 8, withAlpha(0x2A6FA8, alpha * 0.85F));
            g.fill(px + 6, py + 12, px + 6 + (int) (pw * 0.42F), py + 14, withAlpha(0x2A6FA8, alpha * 0.55F));
            g.fill(px + 6, py + 17, px + 6 + (int) (pw * 0.58F), py + 19, withAlpha(0x2A6FA8, alpha * 0.35F));
            g.fill(px + 6, py + 23, px + 6 + (int) (pw * 0.30F), py + 27, withAlpha(0x2A6FA8, alpha * 0.75F));
        } else {
            g.fill(px, py, px + pw, py + ph, ((int) (alpha * 235.0F) << 24) | 0x101010);
            g.renderOutline(px, py, pw, ph, withAlpha(0x9A9A9A, alpha * 0.6F));
            int bh = Math.max(5, ph / 5);
            for (int i = 0; i < 2; i++) {
                int by = py + 6 + i * (bh + 4);
                g.fill(px + 6, by, px + pw - 6, by + bh, withAlpha(0x8B8B8B, alpha));
                g.fill(px + 6, by, px + pw - 6, by + 1, withAlpha(0xC0C0C0, alpha));
                g.fill(px + 6, by + bh - 1, px + pw - 6, by + bh, withAlpha(0x4A4A4A, alpha));
            }
            g.fill(px + 6, py + ph - 9, px + 6 + (int) (pw * 0.5F), py + ph - 7,
                    withAlpha(0x7CFC7C, alpha * 0.85F));
        }
    }

    
    private void renderBoot(GuiGraphics g, float t) {
        int cx = SW / 2;
        float fade = 1.0F - smooth((t - 0.88F) / 0.12F);
        float in = smooth(t / 0.18F);

        
        drawLogo(g, 1.0F + 0.20F * (1.0F - in), in * fade, 2.0F * breathe(), SH * 0.40F);
        textCenteredTracked(g, "马赫计划 · 超音速飞行系统", cx, SH * 0.40F + 96.0F, 9.0F,
                withAlpha(DIM, fade * in), 0.16F);

        
        int logY = (int) (SH * 0.68F);
        int lines = 0;
        for (int i = 0; i < BOOT_LINES.length; i++) {
            float lineIn = smooth((t - 0.16F - i * 0.14F) / 0.10F);
            if (lineIn <= 0.0F) {
                continue;
            }
            lines++;
            String prefix = "> ";
            String s = prefix + BOOT_LINES[i];
            String typed = s.substring(0, Math.max(1, (int) (s.length() * Math.min(1.0F, lineIn * 1.6F))));
            text(g, typed, cx - 150.0F, logY + i * 13.0F, 7.0F,
                    withAlpha(i == BOOT_LINES.length - 1 ? OK_GREEN : DIM, fade * 0.95F));
        }
        if (lines == 0) {
            text(g, "> 初始化", cx - 150.0F, logY, 7.0F, withAlpha(DIM, fade));
        }

        
        float barP = smooth((t - 0.10F) / 0.70F);
        int barY = logY + BOOT_LINES.length * 13 + 14;
        int barW = 300;
        g.fill(cx - barW / 2, barY, cx + barW / 2, barY + 2, withAlpha(LINE, fade * 0.9F));
        int filled = (int) (barW * barP);
        if (filled > 0) {
            g.fill(cx - barW / 2, barY, cx - barW / 2 + filled, barY + 2,
                    withAlpha(ACCENT, fade * 0.95F));
            g.fill(cx - barW / 2 + filled - 2, barY - 2, cx - barW / 2 + filled, barY + 4,
                    withAlpha(INK, fade));
        }
        textCentered(g, (int) (barP * 100.0F) + "%", cx, barY + 16.0F, 6.4F,
                withAlpha(DIM, fade * 0.9F));

        textCentered(g, "点击鼠标跳过", cx, SH - 62.0F, 6.6F,
                withAlpha(DIM, 0.45F + 0.25F * (float) Math.sin(Util.getMillis() / 340.0D)));
    }

    
    private void renderReady(GuiGraphics g) {
        int cx = SW / 2;
        float breath = breathe();
        drawLogo(g, 1.0F + 0.012F * breath, 1.0F, 3.0F * breath, SH * 0.42F);
        textCenteredTracked(g, "马赫计划 · 超音速飞行系统", cx, SH * 0.42F + 96.0F, 9.5F,
                withAlpha(DIM, 0.95F), 0.16F);

        float pulse = 0.5F + 0.5F * (float) Math.sin(Util.getMillis() / 300.0D);
        textCenteredTracked(g, "点击鼠标继续", cx, SH * 0.74F, 10.0F,
                withAlpha(GOLD, 0.55F + 0.45F * pulse), 0.10F);
        g.fill(cx - (int) (40 * (0.4F + 0.6F * pulse)), (int) (SH * 0.74F) + 9,
                cx + (int) (40 * (0.4F + 0.6F * pulse)), (int) (SH * 0.74F) + 10,
                withAlpha(GOLD, 0.25F + 0.25F * pulse));
    }

    
    private static float breathe() {
        return (float) Math.sin(Util.getMillis() / 620.0D);
    }

    private int cardX(int index) {
        int total = cardW * 2 + gap;
        int x0 = SW / 2 - total / 2;
        return x0 + index * (cardW + gap);
    }

    private void drawCard(GuiGraphics g, int index, int x, int y, float alpha, float hoverAmount, long now) {
        boolean selected = pageSelected(index);
        float lift = hoverAmount * 3.0F;
        y -= (int) lift;
        int panelColor = selected ? 0xF212251F : PANEL;
        if (hoverAmount > 0.01F) {
            panelColor = lerpColor(panelColor, PANEL_HOVER, hoverAmount * 0.85F);
        }
        int a = (int) (alpha * 255.0F);
        g.fill(x, y, x + cardW, y + cardH, (a << 24) | (panelColor & 0x00FFFFFF));
        
        int bracket = selected ? OK_GREEN : (hoverAmount > 0.4F ? ACCENT : LINE);
        int bAlpha = (int) (alpha * (selected ? 240.0F : 150.0F + 105.0F * hoverAmount));
        int bc = (bAlpha << 24) | (bracket & 0x00FFFFFF);
        int bl = 10;
        g.fill(x, y, x + bl, y + 1, bc);
        g.fill(x, y, x + 1, y + bl, bc);
        g.fill(x + cardW - bl, y, x + cardW, y + 1, bc);
        g.fill(x + cardW - 1, y, x + cardW, y + bl, bc);
        g.fill(x, y + cardH - 1, x + bl, y + cardH, bc);
        g.fill(x, y + cardH - bl, x + 1, y + cardH, bc);
        g.fill(x + cardW - bl, y + cardH - 1, x + cardW, y + cardH, bc);
        g.fill(x + cardW - 1, y + cardH - bl, x + cardW, y + cardH, bc);

        
        int imageW = cardW - 20;
        int imageH = (int) (imageW * 0.62F);
        int imgX = x + 10;
        int imgY = y + 10;
        g.blit(artFor(index), imgX, imgY, 0, 0, imageW, imageH, imageW, imageH);
        g.fill(imgX, imgY, imgX + imageW, imgY + imageH, (int) (alpha * 90.0F) << 24 | 0x05080D);
        int scanY = imgY + (int) ((now / 26.0D + index * 37.0D) % Math.max(1, imageH));
        g.fill(imgX, scanY, imgX + imageW, scanY + 1, withAlpha(ACCENT, alpha * 0.35F));
        g.renderOutline(imgX, imgY, imageW, imageH, withAlpha(LINE, alpha * 0.9F));

        int textY = imgY + imageH + 16;
        String title = index == 0 ? "启用区块跳过" : "不启用区块跳过";
        String subtitle = index == 0 ? "SKIP CHUNKS" : "STREAM CHUNKS";
        textCenteredTracked(g, title, x + cardW / 2, textY, 11.0F,
                withAlpha(selected ? OK_GREEN : INK, alpha), 0.06F);
        textCentered(g, subtitle, x + cardW / 2, textY + 14.0F, 6.2F,
                withAlpha(DIM, alpha * 0.8F));

        List<String> lines = index == 0
                ? List.of("高速飞行时跳过区块加载", "帧率最高，推荐探索与长途", "需要 Distant Horizons 补画")
                : List.of("逐块加载真实区块", "高速时可能卡顿", "适合已探索区域的低速飞行");
        int lineY = textY + 34;
        for (String line : lines) {
            textCentered(g, line, x + cardW / 2, lineY, 7.0F, withAlpha(DIM, alpha * 0.92F));
            lineY += 12;
        }

        if (selected) {
            float check = smooth(Math.min(1.0F, progress(choiceAt, 260L)));
            int checkSize = 16;
            int checkX = x + cardW - 30;
            int checkY = y + 14;
            text(g, "✓", checkX + (1.0F - check) * 4.0F, checkY + 12.0F,
                    checkSize * (0.7F + 0.3F * check),
                    withAlpha(OK_GREEN, alpha * check));
        }
    }

    private boolean pageSelected(int index) {
        return skipChoice != null && skipChoice == (index == 0);
    }

    private ResourceLocation artFor(int index) {
        return index == 0 ? ART_SKIP_ON : ART_SKIP_OFF;
    }

    

    
    private void text(GuiGraphics g, String value, float x, float baselineY, float size, int color) {
        if (MsdfFont.available() && MsdfFont.supports(value, size)
                && MsdfFont.draw(g, value, x, baselineY, size, color)) {
            return;
        }
        drawVanilla(g, value, x, baselineY - size * 0.82F, size, color, false);
    }

    private void textCentered(GuiGraphics g, String value, float centerX, float baselineY, float size, int color) {
        float width = msdfWidth(value, size, 0.0F);
        text(g, value, centerX - width * 0.5F, baselineY, size, color);
    }

    private void textCenteredTracked(GuiGraphics g, String value, float centerX, float baselineY, float size,
                                     int color, float trackingEm) {
        float width = msdfWidth(value, size, trackingEm);
        float x = centerX - width * 0.5F;
        if (MsdfFont.available() && MsdfFont.supports(value, size)
                && MsdfFont.drawTracked(g, value, x, baselineY, size, color, trackingEm)) {
            return;
        }
        text(g, value, x, baselineY, size, color);
    }

    private static float msdfWidth(String value, float size, float trackingEm) {
        if (MsdfFont.available()) {
            float width = MsdfFont.width(value, size);
            if (trackingEm != 0.0F && value.length() > 1) {
                width += trackingEm * size * (value.length() - 1);
            }
            return width;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.font.width(value) * size / 9.0F;
    }

    private void drawVanilla(GuiGraphics g, String value, float x, float y, float size, int color,
                             boolean centered) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        float scale = size / 9.0F;
        pose.scale(scale, scale, 1.0F);
        int width = this.font.width(value);
        g.drawString(this.font, value, centered ? -width / 2 : 0, 0, color, false);
        pose.popPose();
    }

    

    private boolean bootRunning() {
        return bootStart >= 0L && progress(bootStart, BOOT_MS) < 1.0F;
    }

    private void skipBoot() {
        if (bootRunning()) {
            bootStart = Util.getMillis() - BOOT_MS;
            openedAt = Util.getMillis();
            boomPlayed = true;
            boomAt = -1L;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (bootRunning()) {
            skipBoot();
            return true;
        }
        if (!continueClicked && button == 0) {
            continueClicked = true;
            openedAt = Util.getMillis();
            playClick();
            stopWind();
            boomPlayed = true;
            boomAt = Util.getMillis();
            playBoom();
            return true;
        }
        if (closingAt >= 0L || button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        double stageX = (mouseX - originX) / Math.max(0.001F, uiScale);
        double stageY = (mouseY - originY) / Math.max(0.001F, uiScale);
        int index = cardAt(stageX, stageY);
        if (index < 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (setupPage == 0) {
            
            
            playClick();
            skipChoice = index == 0;
            choiceAt = Util.getMillis();
            
            setupPage = 1;
            pageAt = Util.getMillis();
            hover[0] = 0.0F;
            hover[1] = 0.0F;
            return true;
        }
        if (styleChoice != null) {
            return true;
        }
        playClick();
        styleChoice = index == 1;
        choiceAt = Util.getMillis();
        beginClose();
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        
        
        if (!continueClicked || closingAt >= 0L) {
            lastHover = -1;
            super.mouseMoved(mouseX, mouseY);
            return;
        }
        boolean selectable = setupPage == 0 || styleChoice == null;
        double stageX = (mouseX - originX) / Math.max(0.001F, uiScale);
        double stageY = (mouseY - originY) / Math.max(0.001F, uiScale);
        int index = selectable ? cardAt(stageX, stageY) : -1;
        if (index != lastHover) {
            lastHover = index;
            if (index >= 0) {
                playHover();
            }
        }
        super.mouseMoved(mouseX, mouseY);
    }

    private int cardAt(double mouseX, double mouseY) {
        for (int i = 0; i < 2; i++) {
            int x = cardX(i);
            if (mouseX >= x && mouseX < x + cardW && mouseY >= cardY - 4 && mouseY < cardY + cardH + 4) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (bootRunning()) {
            skipBoot();
            return true;
        }
        if (!continueClicked) {
            if (keyCode == 256 || keyCode == 32 || keyCode == 257) {
                continueClicked = true;
                openedAt = Util.getMillis();
                playClick();
                stopWind();
                boomPlayed = true;
                boomAt = Util.getMillis();
                playBoom();
            }
            return true;
        }
        if (keyCode == 256) { 
            if (closingAt >= 0L) {
                return true;
            }
            if (setupPage > 0) {
                
                setupPage = 0;
                pageAt = Util.getMillis();
                hover[0] = 0.0F;
                hover[1] = 0.0F;
                playClick();
            } else {
                beginClose();
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        beginClose();
    }

    @Override
    public void removed() {
        stopWind();
        super.removed();
    }

    private void beginClose() {
        if (closingAt < 0L) {
            closingAt = Util.getMillis();
        }
    }

    private void finish() {
        stopWind();
        applyChoices();
        OnboardingHandler.markCompleted();
        this.minecraft.setScreen(new TitleScreen());
    }

    private void applyChoices() {
        if (!FxConfig.SPEC.isLoaded()) {
            return;
        }
        if (skipChoice != null) {
            FxConfig.setChunkSkipForAll(skipChoice);
        }
        
        
        if (styleChoice != null) {
            UiSkin.set(styleChoice);
        }
        
        FxConfig.setValue(FxConfig.FLIGHT_CONTROL_MODE, FxConfig.FlightControlMode.REALISTIC);
        FxConfig.saveClient();
    }

    

    private void startWind() {
        if (wind != null) {
            return;
        }
        wind = new WindLoopSound(ElytraFlightFx.WIND_STAGE1.get());
        wind.setTarget(0.20F, 1.0F);
        Minecraft.getInstance().getSoundManager().play(wind);
    }

    private void stopWind() {
        if (wind != null) {
            wind.fadeOut();
            wind = null;
        }
    }

    private void playHover() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.7F, 0.25F));
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.get(), 1.05F, 0.65F));
    }

    private void playBoom() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(ElytraFlightFx.BOOM_STAGE2.get(), 1.0F, 0.48F));
    }

    private static float progress(long start, long durationMs) {
        if (start < 0L) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, (Util.getMillis() - start) / (float) durationMs));
    }

    private static float smooth(float t) {
        float x = Math.max(0.0F, Math.min(1.0F, t));
        return x * x * (3.0F - 2.0F * x);
    }

    private static float easeOut(float t) {
        float x = Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - (1.0F - x) * (1.0F - x);
    }

    private static float easeIn(float t) {
        float x = Math.max(0.0F, Math.min(1.0F, t));
        return x * x;
    }

    private static int withAlpha(int color, float alpha) {
        int a = (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static int lerpColor(int a, int b, float t) {
        float x = Math.max(0.0F, Math.min(1.0F, t));
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int bb = b & 0xFF;
        return (((int) (aa + (ba - aa) * x)) << 24) | (((int) (ar + (br - ar) * x)) << 16)
                | (((int) (ag + (bg - ag) * x)) << 8) | ((int) (ab + (bb - ab) * x));
    }

    private void drawRing(GuiGraphics g, int cx, int cy, double rx, double ry, int alpha, int rgb) {
        if (alpha <= 3) {
            return;
        }
        int steps = 150;
        int color = (alpha << 24) | (rgb & 0x00FFFFFF);
        for (int i = 0; i < steps; i++) {
            double ang = Math.PI * 2.0D * i / steps;
            int x = (int) (cx + Math.cos(ang) * rx);
            int y = (int) (cy + Math.sin(ang) * ry);
            g.fill(x, y, x + 2, y + 2, color);
        }
    }
}
